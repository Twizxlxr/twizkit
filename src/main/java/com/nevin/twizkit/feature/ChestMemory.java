package com.nevin.twizkit.feature;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.nevin.twizkit.TwizKit;
import com.nevin.twizkit.config.ConfigManager;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import org.jspecify.annotations.Nullable;

/**
 * "Where did I put it?" Remembers what was in each chest, barrel, shulker box and ender chest you open,
 * per server or world, and finds items again. Only uses what you've seen yourself.
 */
public final class ChestMemory {
	public static class StoredItem {
		public String id;
		public int count;
		public @Nullable String name;
		/** Inside a shulker box in this container. */
		public boolean nested;
	}

	public static class Stored {
		public String dimension;
		public int x;
		public int y;
		public int z;
		public String block;
		public List<StoredItem> items = new ArrayList<>();
		public long seen;
	}

	/** One container that holds the searched item. */
	public record Location(Stored container, int count, double distance) {
	}

	/** One kind of item found, with every container holding it, nearest first. */
	public record Result(String id, String name, int total, List<Location> locations) {
	}

	public record Highlight(String dimension, BlockPos pos, String label, long until) {
	}

	private static final String ENDER = "ender";
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve(TwizKit.ID + "-chests.json");
	private static Map<String, Map<String, Stored>> data;
	private static @Nullable BlockPos lastUsed;
	private static long lastUsedAt;
	private static @Nullable BlockPos openPos;
	private static int ticks;
	public static @Nullable Highlight highlight;

	private ChestMemory() {
	}

	private static boolean enabled() {
		return ConfigManager.get().helpers.chestMemory;
	}

	private static Map<String, Map<String, Stored>> data() {
		if (data == null) {
			data = new LinkedHashMap<>();
			if (Files.isRegularFile(FILE)) {
				try (Reader reader = Files.newBufferedReader(FILE, StandardCharsets.UTF_8)) {
					Map<String, Map<String, Stored>> loaded = GSON.fromJson(reader, new TypeToken<Map<String, Map<String, Stored>>>() {
					}.getType());
					if (loaded != null) {
						data.putAll(loaded);
					}
				} catch (Exception e) {
					TwizKit.LOGGER.warn("Could not read {}", FILE, e);
				}
			}
		}
		return data;
	}

	private static void save() {
		try (Writer writer = Files.newBufferedWriter(FILE, StandardCharsets.UTF_8)) {
			GSON.toJson(data(), writer);
		} catch (Exception e) {
			TwizKit.LOGGER.warn("Could not save {}", FILE, e);
		}
	}

	private static Map<String, Stored> here() {
		return data().computeIfAbsent(SlotLock.context(), k -> new LinkedHashMap<>());
	}

	private static String key(String dimension, BlockPos pos) {
		return dimension + "|" + pos.getX() + "|" + pos.getY() + "|" + pos.getZ();
	}

	// ---- recording ----

	/** You right-clicked a block (it may open a container). */
	public static void onUseBlock(BlockPos pos) {
		lastUsed = pos.immutable();
		lastUsedAt = System.currentTimeMillis();
	}

	/** A container screen opened: if it came from the block just clicked, remember that block. */
	public static void onScreenOpened() {
		openPos = lastUsed != null && System.currentTimeMillis() - lastUsedAt < 3000 ? lastUsed : null;
	}

	/** A container screen closed: store what it held. */
	public static void onScreenClosed(AbstractContainerMenu menu) {
		BlockPos pos = openPos;
		openPos = null;
		Minecraft mc = Minecraft.getInstance();
		if (!enabled() || pos == null || mc.level == null) {
			return;
		}
		BlockEntity entity = mc.level.getBlockEntity(pos);
		String dimension = Waypoints.currentDimension(mc);
		String key;
		if (entity instanceof EnderChestBlockEntity) {
			key = ENDER; // the same for every ender chest
		} else if (entity instanceof RandomizableContainerBlockEntity) {
			pos = mainHalf(mc.level.getBlockState(pos), pos);
			key = key(dimension, pos);
		} else {
			return;
		}
		Stored stored = new Stored();
		stored.dimension = dimension;
		stored.x = pos.getX();
		stored.y = pos.getY();
		stored.z = pos.getZ();
		stored.block = BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(pos).getBlock()).toString();
		stored.seen = System.currentTimeMillis();
		for (Slot slot : menu.slots) {
			if (slot.container instanceof Inventory || !slot.hasItem()) {
				continue;
			}
			add(stored, slot.getItem(), false);
			ItemContainerContents inside = slot.getItem().get(DataComponents.CONTAINER);
			if (inside != null) {
				inside.nonEmptyItemCopyStream().forEach(stack -> add(stored, stack, true));
			}
		}
		here().put(key, stored);
		save();
	}

	private static void add(Stored stored, ItemStack stack, boolean nested) {
		StoredItem item = new StoredItem();
		item.id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
		item.count = stack.getCount();
		item.nested = nested;
		if (stack.has(DataComponents.CUSTOM_NAME)) {
			item.name = stack.getHoverName().getString();
		}
		stored.items.add(item);
	}

	/** Both halves of a double chest are stored as one, under the half with the lower coordinates. */
	private static BlockPos mainHalf(BlockState state, BlockPos pos) {
		if (state.hasProperty(ChestBlock.TYPE) && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
			BlockPos other = pos.relative(ChestBlock.getConnectedDirection(state));
			if (other.getX() < pos.getX() || other.getZ() < pos.getZ()) {
				return other;
			}
		}
		return pos;
	}

	// ---- keeping it true ----

	/** Every two seconds: forget containers near you that are gone. */
	public static void tick(Minecraft mc) {
		if (mc.level == null || mc.player == null || ++ticks % 40 != 0 || !enabled()) {
			if (highlight != null && (System.currentTimeMillis() > highlight.until()
					|| (mc.player != null && mc.player.blockPosition().distSqr(highlight.pos()) < 9))) {
				highlight = null;
			}
			return;
		}
		String dimension = Waypoints.currentDimension(mc);
		boolean changed = here().entrySet().removeIf(entry -> {
			Stored s = entry.getValue();
			if (entry.getKey().equals(ENDER) || !s.dimension.equals(dimension)) {
				return false;
			}
			BlockPos pos = new BlockPos(s.x, s.y, s.z);
			if (pos.distSqr(mc.player.blockPosition()) > 48 * 48 || !mc.level.isLoaded(pos)) {
				return false;
			}
			return !(mc.level.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity);
		});
		if (changed) {
			save();
		}
	}

	public static void forgetHere() {
		here().clear();
		save();
	}

	public static int countHere() {
		return here().size();
	}

	// ---- searching ----

	public static String itemName(String id) {
		var item = BuiltInRegistries.ITEM.getValue(Identifier.parse(id));
		return item.getDefaultInstance().getHoverName().getString();
	}

	public static List<Result> search(String query) {
		Minecraft mc = Minecraft.getInstance();
		String q = query.trim().toLowerCase(Locale.ROOT);
		if (q.isEmpty() || mc.player == null) {
			return List.of();
		}
		String dimension = Waypoints.currentDimension(mc);
		Map<String, Map<Stored, Integer>> found = new LinkedHashMap<>();
		Map<String, String> names = new LinkedHashMap<>();
		for (Stored stored : here().values()) {
			for (StoredItem item : stored.items) {
				String name = item.name != null ? item.name : itemName(item.id);
				if (!name.toLowerCase(Locale.ROOT).contains(q) && !item.id.contains(q)) {
					continue;
				}
				String group = item.id + (item.name != null ? "|" + item.name : "");
				names.put(group, name);
				found.computeIfAbsent(group, k -> new LinkedHashMap<>()).merge(stored, item.count, Integer::sum);
			}
		}
		List<Result> results = new ArrayList<>();
		for (var entry : found.entrySet()) {
			List<Location> locations = new ArrayList<>();
			int total = 0;
			for (var held : entry.getValue().entrySet()) {
				Stored s = held.getKey();
				double distance = s.dimension.equals(dimension) && !isEnderChest(s)
						? Math.sqrt(mc.player.blockPosition().distSqr(new BlockPos(s.x, s.y, s.z))) : Double.MAX_VALUE;
				locations.add(new Location(s, held.getValue(), distance));
				total += held.getValue();
			}
			locations.sort(Comparator.comparingDouble(Location::distance));
			results.add(new Result(entry.getKey().split("\\|")[0], names.get(entry.getKey()), total, locations));
		}
		results.sort(Comparator.comparingInt(Result::total).reversed());
		return results;
	}

	/** Show a marker on a container for a minute, or until you reach it. */
	public static void show(Stored container, String label) {
		highlight = new Highlight(container.dimension, new BlockPos(container.x, container.y, container.z), label,
				System.currentTimeMillis() + 60_000);
	}

	public static boolean isEnderChest(Stored stored) {
		return stored.block.endsWith("ender_chest");
	}
}
