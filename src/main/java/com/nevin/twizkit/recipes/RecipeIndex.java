package com.nevin.twizkit.recipes;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.nevin.twizkit.TwizKit;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.packs.VanillaPackResources;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.crafting.BrewingRecipe;
import net.minecraft.world.item.crafting.PotionIngredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.level.Level;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Vanilla recipes only, read from the recipe files bundled inside the game itself (servers no
 * longer send players the full recipe list). Loaded once per world, indexed by result item.
 */
public final class RecipeIndex {
	/** One way to make something. Either a recipe-book display, or a brewing recipe. */
	public record Entry(String type, RecipeDisplay display, Brewing brewing, List<ItemStack> results) {
	}

	/** A brewing stand recipe: base potion(s) + reagent -> result. */
	public record Brewing(List<ItemStack> input, List<ItemStack> reagent, ItemStack output) {
	}

	private static final Map<Item, List<Entry>> BY_ITEM = new HashMap<>();
	private static Level loadedFor;
	private static int count;

	private RecipeIndex() {
	}

	public static ContextMap context(Minecraft mc) {
		return SlotDisplayContext.fromLevel(mc.level);
	}

	/** Loads the recipes the first time they are needed in this world. */
	public static void ensureLoaded(Minecraft mc) {
		if (mc.level == null || loadedFor == mc.level) {
			return;
		}
		loadedFor = mc.level;
		BY_ITEM.clear();
		count = 0;
		long start = System.nanoTime();
		int failed = 0;
		RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, mc.level.registryAccess());
		ContextMap context = context(mc);
		List<Recipe<?>> recipes = new ArrayList<>();
		try {
			VanillaPackResources pack = ServerPacksSource.createVanillaPackSource();
			List<String> problems = new ArrayList<>();
			// The recipe files are data-pack files (not resource-pack files), so list that side of the pack.
			pack.fullResources().listResources(net.minecraft.server.packs.PackType.SERVER_DATA, "minecraft", "recipe", (id, resource) -> {
				if (!id.getPath().endsWith(".json")) {
					return;
				}
				try (InputStream in = resource.get()) {
					JsonElement json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8));
					Recipe.DIRECT_CODEC.parse(ops, json).result().ifPresentOrElse(recipes::add, () -> problems.add(id.toString()));
				} catch (Exception e) {
					problems.add(id.toString());
				}
			});
			failed = problems.size();
		} catch (Exception e) {
			TwizKit.LOGGER.error("Could not read the built-in recipes", e);
		}
		for (Recipe<?> recipe : recipes) {
			try {
				add(recipe, context);
			} catch (RuntimeException e) {
				failed++;
			}
		}
		TwizKit.LOGGER.info("Recipe viewer: {} vanilla recipes for {} items ({} skipped) in {} ms",
				count, BY_ITEM.size(), failed, (System.nanoTime() - start) / 1_000_000);
	}

	private static void add(Recipe<?> recipe, ContextMap context) {
		if (recipe instanceof BrewingRecipe brewing) {
			ItemStack output = brewing.getOutput().create();
			Brewing b = new Brewing(stacks(brewing.getInput()), stacks(brewing.getReagent()), output);
			put(new Entry("Brewing Stand", null, b, List.of(output)));
			return;
		}
		String type = typeName(recipe.getType());
		for (RecipeDisplay display : recipe.display()) {
			List<ItemStack> results = display.result().resolveForStacks(context);
			if (!results.isEmpty()) {
				put(new Entry(type, display, null, results));
			}
		}
	}

	private static void put(Entry entry) {
		count++;
		LinkedHashMap<Item, Boolean> items = new LinkedHashMap<>();
		for (ItemStack stack : entry.results()) {
			items.put(stack.getItem(), true);
		}
		for (Item item : items.keySet()) {
			BY_ITEM.computeIfAbsent(item, k -> new ArrayList<>()).add(entry);
		}
	}

	/** Every stack a brewing input or reagent accepts (each potion as its own stack). */
	@SuppressWarnings("deprecation") // items() is the only way to list every item an ingredient accepts
	private static List<ItemStack> stacks(PotionIngredient ingredient) {
		List<ItemStack> out = new ArrayList<>();
		ingredient.ingredient().items().forEach(item -> {
			if (ingredient.potions().isPresent() && ingredient.potions().get().potions().isPresent()) {
				for (Holder<Potion> potion : ingredient.potions().get().potions().get()) {
					out.add(PotionContents.createItemStack(item.value(), potion));
				}
			} else {
				out.add(new ItemStack(item));
			}
		});
		return out;
	}

	private static String typeName(RecipeType<?> type) {
		if (type == RecipeType.CRAFTING) {
			return "Crafting Table";
		} else if (type == RecipeType.SMELTING) {
			return "Furnace";
		} else if (type == RecipeType.BLASTING) {
			return "Blast Furnace";
		} else if (type == RecipeType.SMOKING) {
			return "Smoker";
		} else if (type == RecipeType.CAMPFIRE_COOKING) {
			return "Campfire";
		} else if (type == RecipeType.STONECUTTING) {
			return "Stonecutter";
		} else if (type == RecipeType.SMITHING) {
			return "Smithing Table";
		}
		return "Recipe";
	}

	/**
	 * Ways to make this stack. Potions, tipped arrows and the like are matched exactly
	 * (Swiftness shows Swiftness recipes, not every potion).
	 */
	public static List<Entry> recipesFor(ItemStack stack) {
		List<Entry> all = BY_ITEM.getOrDefault(stack.getItem(), List.of());
		if (!stack.has(DataComponents.POTION_CONTENTS)) {
			return all;
		}
		List<Entry> exact = all.stream()
				.filter(e -> e.results().stream().anyMatch(r -> ItemStack.isSameItemSameComponents(r, stack)))
				.toList();
		return exact.isEmpty() ? all : exact;
	}

	public static boolean hasRecipe(ItemStack stack) {
		return !recipesFor(stack).isEmpty();
	}
}
