package com.nevin.twizkit.feature;

import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.config.ModConfig;
import com.nevin.twizkit.mixin.FoodDataAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ARGB;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;

import java.util.ArrayList;
import java.util.List;

/**
 * Food HUD, working the way AppleSkin does: saturation in quarter steps on the hunger bar, a
 * flashing preview of what held food restores (hunger, saturation and health), and an exhaustion
 * bar. Overlays are drawn at the exact spots vanilla drew each icon this frame, so they shake
 * together with the vanilla icons.
 */
public final class FoodInfo {
	public static final Identifier FOOD_FULL = Identifier.withDefaultNamespace("hud/food_full");
	public static final Identifier FOOD_HALF = Identifier.withDefaultNamespace("hud/food_half");
	private static final Identifier FOOD_EMPTY = Identifier.withDefaultNamespace("hud/food_empty");
	private static final Identifier FOOD_FULL_HUNGER = Identifier.withDefaultNamespace("hud/food_full_hunger");
	private static final Identifier FOOD_HALF_HUNGER = Identifier.withDefaultNamespace("hud/food_half_hunger");
	private static final Identifier FOOD_EMPTY_HUNGER = Identifier.withDefaultNamespace("hud/food_empty_hunger");
	private static final Identifier HEART_CONTAINER = Identifier.withDefaultNamespace("hud/heart/container");
	private static final Identifier HEART_FULL = Identifier.withDefaultNamespace("hud/heart/full");
	private static final Identifier HEART_HALF = Identifier.withDefaultNamespace("hud/heart/half");
	private static final Identifier HEART_CONTAINER_HC = Identifier.withDefaultNamespace("hud/heart/container_hardcore");
	private static final Identifier HEART_FULL_HC = Identifier.withDefaultNamespace("hud/heart/hardcore_full");
	private static final Identifier HEART_HALF_HC = Identifier.withDefaultNamespace("hud/heart/hardcore_half");
	public static final float MAX_EXHAUSTION = 4.0F;
	private static final float REGEN_EXHAUSTION = 6.0F;

	/** Where vanilla drew each hunger icon this frame (index 0 = rightmost). */
	private static final int[] FOOD_X = new int[10];
	private static final int[] FOOD_Y = new int[10];
	private static final boolean[] FOOD_SEEN = new boolean[10];
	private static int foodRight;

	/** Where vanilla drew each heart container this frame, in the order it drew them (last heart first). */
	private static final List<int[]> HEARTS = new ArrayList<>();

	private static float unclampedFlash;
	private static float flash;
	private static int flashDir = 1;

	private FoodInfo() {
	}

	private static ModConfig.Food cfg() {
		return ConfigManager.get().food;
	}

	/** Held food: the stack and its food values. Main hand first, then offhand. */
	public record Held(ItemStack stack, FoodProperties food) {
	}

	public static Held heldFood(Player player) {
		ItemStack stack = player.getMainHandItem();
		FoodProperties food = stack.get(DataComponents.FOOD);
		if (food == null && cfg().offhandFoodPreview) {
			stack = player.getOffhandItem();
			food = stack.get(DataComponents.FOOD);
		}
		if (food == null || !player.canEat(food.canAlwaysEat())) {
			return null;
		}
		return new Held(stack, food);
	}

	/** Exhaustion is not sent by servers, so it is only known in singleplayer. */
	public static Float exhaustion(Minecraft mc) {
		if (!mc.hasSingleplayerServer() || mc.player == null || mc.getSingleplayerServer() == null) {
			return null;
		}
		ServerPlayer serverPlayer = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
		return serverPlayer == null || !com.nevin.twizkit.hooks.Hooks.isOk("FoodDataAccessor") ? null : ((FoodDataAccessor) serverPlayer.getFoodData()).twizkit$exhaustion();
	}

	/** AppleSkin's flash: brightness steps by 1/8 each tick between -0.5 and 1.5, shown clamped to 0..1. */
	public static void tick(Minecraft mc) {
		if (mc.player == null || heldFood(mc.player) == null) {
			unclampedFlash = 0;
			flash = 0;
			flashDir = 1;
			return;
		}
		unclampedFlash += flashDir * 0.125F;
		if (unclampedFlash >= 1.5F) {
			flashDir = -1;
		} else if (unclampedFlash <= -0.5F) {
			flashDir = 1;
		}
		flash = Math.clamp(unclampedFlash, 0.0F, 1.0F) * Math.clamp(cfg().flashOpacityPercent / 100.0F, 0.0F, 1.0F);
	}

	private static int white(float alpha) {
		return ARGB.white(Math.clamp(alpha, 0.0F, 1.0F));
	}

	// ---------------------------------------------------------------- recording vanilla's icon spots

	public static void beginFood(int xRight) {
		foodRight = xRight;
		java.util.Arrays.fill(FOOD_SEEN, false);
	}

	public static void recordFoodIcon(int x, int y) {
		int i = (foodRight - 9 - x) / 8;
		if (i >= 0 && i < 10) {
			FOOD_X[i] = x;
			FOOD_Y[i] = y;
			FOOD_SEEN[i] = true;
		}
	}

	private static int foodX(int i) {
		return FOOD_SEEN[i] ? FOOD_X[i] : foodRight - i * 8 - 9;
	}

	private static int foodY(int i, int fallback) {
		return FOOD_SEEN[i] ? FOOD_Y[i] : fallback;
	}

	public static void beginHearts() {
		HEARTS.clear();
	}

	public static void recordHeartContainer(int x, int y) {
		HEARTS.add(new int[]{x, y});
	}

	/** Spot of heart container number i (0 = first heart), or null when vanilla did not draw it. */
	private static int[] heart(int i) {
		int index = HEARTS.size() - 1 - i;
		return index >= 0 && index < HEARTS.size() ? HEARTS.get(index) : null;
	}

	// ---------------------------------------------------------------- hunger bar

	public static void drawExhaustion(GuiGraphicsExtractor g, Minecraft mc, int yLineBase, int xRight) {
		if (!cfg().exhaustionUnderlay) {
			return;
		}
		Float exhaustion = exhaustion(mc);
		if (exhaustion == null) {
			return;
		}
		int width = (int) (Math.clamp(exhaustion / MAX_EXHAUSTION, 0.0F, 1.0F) * 81);
		if (width > 0 && !SaturationIcons.drawPackExhaustion(g, xRight, yLineBase, width)) {
			g.fill(xRight - width, yLineBase, xRight, yLineBase + 9, 0x60FFFFFF);
		}
	}

	public static void drawFoodOverlays(GuiGraphicsExtractor g, Player player, int yLineBase) {
		ModConfig.Food c = cfg();
		FoodData data = player.getFoodData();
		if (c.saturationOverlay) {
			drawSaturation(g, 0, data.getSaturationLevel(), yLineBase, 0xFFFFFFFF);
		}
		Held held = heldFood(player);
		if (held == null || !c.heldFoodPreview) {
			return;
		}
		int food = data.getFoodLevel();
		int nutrition = held.food().nutrition();
		boolean rotten = held.stack().is(net.minecraft.world.item.Items.ROTTEN_FLESH);
		if (nutrition > 0) {
			int newFood = Math.clamp(food + nutrition, 0, 20);
			int start = Math.max(0, food / 2);
			int end = (int) Math.ceil(newFood / 2.0F);
			for (int i = start; i < end && i < 10; i++) {
				int x = foodX(i);
				int y = foodY(i, yLineBase);
				g.blitSprite(GuiPipeline.TEXTURED, rotten ? FOOD_EMPTY_HUNGER : FOOD_EMPTY, x, y, 9, 9, white(flash * 0.25F));
				boolean half = i * 2 + 1 == newFood;
				Identifier icon = rotten ? (half ? FOOD_HALF_HUNGER : FOOD_FULL_HUNGER) : (half ? FOOD_HALF : FOOD_FULL);
				g.blitSprite(GuiPipeline.TEXTURED, icon, x, y, 9, 9, white(flash));
			}
		}
		if (c.saturationOverlay) {
			int newFood = food + nutrition;
			float newSaturation = data.getSaturationLevel() + held.food().saturation();
			float gained = newSaturation > newFood ? newFood - data.getSaturationLevel() : held.food().saturation();
			if (gained != 0) {
				drawSaturation(g, gained, data.getSaturationLevel(), yLineBase, white(flash));
			}
		}
	}

	/** AppleSkin's saturation icons: each covers 2 points and shows a quarter, half, three quarters or all. */
	private static void drawSaturation(GuiGraphicsExtractor g, float gained, float saturation, int yLineBase, int color) {
		if (saturation + gained < 0) {
			return;
		}
		float total = Math.clamp(saturation + gained, 0.0F, 20.0F);
		int start = gained != 0 ? (int) Math.max(saturation / 2.0F, 0) : 0;
		int end = (int) Math.ceil(total / 2.0F);
		for (int i = start; i < end && i < 10; i++) {
			float inIcon = total / 2.0F - i;
			float part = inIcon >= 1 ? 1.0F : inIcon > 0.5F ? 0.75F : inIcon > 0.25F ? 0.5F : 0.25F;
			SaturationIcons.draw(g, foodX(i), foodY(i, yLineBase), part, color);
		}
	}

	// ---------------------------------------------------------------- hearts

	public static void drawHealthPreview(GuiGraphicsExtractor g, Player player) {
		if (!cfg().healthPreview) {
			return;
		}
		Held held = heldFood(player);
		if (held == null || !showsEstimatedHealth(player)) {
			return;
		}
		float health = player.getHealth();
		float modified = Math.min(health + estimatedHealthIncrement(player, held), player.getMaxHealth());
		if (modified <= health) {
			return;
		}
		boolean hardcore = player.level().getLevelData().isHardcore();
		int fixedModified = (int) Math.ceil(modified);
		int start = (int) Math.max(0, Math.ceil(health) / 2.0F);
		int end = (int) Math.max(0, Math.ceil(modified / 2.0F));
		for (int i = start; i < end; i++) {
			int[] spot = heart(i);
			if (spot == null) {
				continue;
			}
			g.blitSprite(GuiPipeline.TEXTURED, hardcore ? HEART_CONTAINER_HC : HEART_CONTAINER, spot[0], spot[1], 9, 9, white(flash * 0.25F));
			boolean half = i * 2 + 1 == fixedModified;
			Identifier icon = hardcore ? (half ? HEART_HALF_HC : HEART_FULL_HC) : (half ? HEART_HALF : HEART_FULL);
			g.blitSprite(GuiPipeline.TEXTURED, icon, spot[0], spot[1], 9, 9, white(flash));
		}
	}

	/** Same rules as AppleSkin: not when health is already changing for other reasons. */
	private static boolean showsEstimatedHealth(Player player) {
		return player.level().getDifficulty() != Difficulty.PEACEFUL
				&& player.getFoodData().getFoodLevel() < 18
				&& !player.hasEffect(MobEffects.POISON)
				&& !player.hasEffect(MobEffects.WITHER)
				&& !player.hasEffect(MobEffects.REGENERATION);
	}

	/** AppleSkin's estimate: natural regeneration from the new hunger and saturation, plus any Regeneration the food gives. */
	public static float estimatedHealthIncrement(Player player, Held held) {
		if (!(player.getHealth() > 0.0F && player.getHealth() < player.getMaxHealth())) {
			return 0;
		}
		FoodData data = player.getFoodData();
		int foodLevel = Math.min(data.getFoodLevel() + held.food().nutrition(), 20);
		float increment = 0;
		if (foodLevel >= 18) {
			float saturation = Math.min(data.getSaturationLevel() + held.food().saturation(), (float) foodLevel);
			Float exhaustion = exhaustion(Minecraft.getInstance());
			increment = regenIncrement(foodLevel, saturation, exhaustion == null ? 0.0F : exhaustion);
		}
		Consumable consumable = held.stack().get(DataComponents.CONSUMABLE);
		if (consumable != null) {
			for (var effect : consumable.onConsumeEffects()) {
				if (effect instanceof ApplyStatusEffectsConsumeEffect apply) {
					for (var instance : apply.effects()) {
						if (instance.getEffect() == MobEffects.REGENERATION) {
							increment += (float) Math.floor(instance.getDuration() / (double) Math.max(50 >> instance.getAmplifier(), 1));
							break;
						}
					}
				}
			}
		}
		return increment;
	}

	private static float regenIncrement(int foodLevel, float saturation, float exhaustion) {
		float health = 0;
		if (!Float.isFinite(exhaustion) || !Float.isFinite(saturation)) {
			return 0;
		}
		while (foodLevel >= 18) {
			while (exhaustion > MAX_EXHAUSTION) {
				exhaustion -= MAX_EXHAUSTION;
				if (saturation > 0) {
					saturation = Math.max(saturation - 1, 0);
				} else {
					foodLevel -= 1;
				}
			}
			if (foodLevel >= 20 && Float.compare(saturation, Float.MIN_NORMAL) > 0) {
				float limited = Math.min(saturation, REGEN_EXHAUSTION);
				float untilAboveMax = Math.nextUp(MAX_EXHAUSTION) - exhaustion;
				int iterations = Math.max(1, (int) Math.ceil(untilAboveMax / limited));
				health += (limited / REGEN_EXHAUSTION) * iterations;
				exhaustion += limited * iterations;
			} else if (foodLevel >= 18) {
				health += 1;
				exhaustion += REGEN_EXHAUSTION;
			}
		}
		return health;
	}
}
