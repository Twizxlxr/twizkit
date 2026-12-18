package com.nevin.twizkit.feature;

import com.nevin.twizkit.Keybinds;
import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.config.ModConfig;
import com.nevin.twizkit.hud.ArmorHudElement;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Durability: the "about to break" check, the one-time warning sound, the red warning icons
 * on the hotbar, and stopping diamond/netherite tools from being used when nearly broken.
 */
public final class DurabilityWatch {
	private static final Set<String> GUARDED_KINDS = Set.of("sword", "pickaxe", "axe", "shovel", "hoe", "spear");
	private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private static final int OFFHAND_SLOT = 40;

	/** Last seen stack per watched slot, to notice when one drops below the warning line. */
	private static final Map<String, ItemStack> LAST = new HashMap<>();
	private static long lastMessage;

	private DurabilityWatch() {
	}

	public static boolean isLow(ItemStack stack, int belowDurability, int belowPercent) {
		if (stack.isEmpty() || !stack.isDamageableItem()) {
			return false;
		}
		int left = stack.getMaxDamage() - stack.getDamageValue();
		return left <= belowDurability || left * 100.0 / stack.getMaxDamage() <= belowPercent;
	}

	/** Small up-and-down jitter for warning icons, changing every game tick. */
	public static int bob(int intensity, int index) {
		if (intensity <= 0) {
			return 0;
		}
		long tick = System.currentTimeMillis() / 50;
		return new Random(tick * 31 + index).nextInt(intensity) - (intensity + 1) / 2;
	}

	// ---------------------------------------------------------------- sounds

	public static void tick(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (player == null) {
			LAST.clear();
			return;
		}
		ModConfig config = ConfigManager.get();
		boolean sound = false;
		for (EquipmentSlot slot : ARMOR) {
			ItemStack now = player.getItemBySlot(slot);
			if (crossedIntoWarning("armor." + slot.getName(), now, config.armorHud.warnBelowDurability, config.armorHud.warnBelowPercent)) {
				sound |= config.armorHud.enabled && config.armorHud.breakSound;
			}
		}
		ModConfig.Durability d = config.durability;
		for (int i = 0; i < 9; i++) {
			if (crossedIntoWarning("hotbar." + i, player.getInventory().getItem(i), d.warnBelowDurability, d.warnBelowPercent)) {
				sound |= d.warningEnabled && d.warningSound;
			}
		}
		if (crossedIntoWarning("offhand", player.getInventory().getItem(OFFHAND_SLOT), d.warnBelowDurability, d.warnBelowPercent)) {
			sound |= d.warningEnabled && d.warningSound;
		}
		if (sound) {
			mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ITEM_BREAK, 1.7F, 0.6F));
		}
	}

	/** True when the same item in a slot just lost durability and is now at or below the warning line. */
	private static boolean crossedIntoWarning(String key, ItemStack now, int belowDurability, int belowPercent) {
		ItemStack before = LAST.put(key, now.copy());
		return before != null && ItemStack.isSameItem(before, now)
				&& now.getDamageValue() > before.getDamageValue()
				&& isLow(now, belowDurability, belowPercent);
	}

	// ---------------------------------------------------------------- hotbar icons

	public static void renderHotbarWarnings(GuiGraphicsExtractor g, Minecraft mc) {
		ModConfig.Durability d = ConfigManager.get().durability;
		LocalPlayer player = mc.player;
		if (!d.warningEnabled || player == null) {
			return;
		}
		int center = g.guiWidth() / 2;
		int y = g.guiHeight() - 22 - ArmorHudElement.WARNING_SIZE - 2;
		for (int i = 0; i < 9; i++) {
			if (isLow(player.getInventory().getItem(i), d.warnBelowDurability, d.warnBelowPercent)) {
				icon(g, center - 91 + i * 20 + 7, y + bob(d.warningBob, i));
			}
		}
		if (isLow(player.getOffhandItem(), d.warnBelowDurability, d.warnBelowPercent)) {
			int x = player.getMainArm().getOpposite() == HumanoidArm.LEFT ? center - 91 - 22 : center + 91 + 14;
			icon(g, x, y - 1 + bob(d.warningBob, 9));
		}
	}

	private static void icon(GuiGraphicsExtractor g, int x, int y) {
		g.blitSprite(GuiPipeline.TEXTURED, ArmorHudElement.WARNING, x, y, ArmorHudElement.WARNING_SIZE, ArmorHudElement.WARNING_SIZE);
	}

	// ---------------------------------------------------------------- stop

	/** Diamond or netherite sword, pickaxe, axe, shovel, hoe or spear. */
	public static boolean isGuarded(ItemStack stack) {
		return !stack.isEmpty() && isGuarded(stack.getItem());
	}

	public static boolean isGuarded(net.minecraft.world.item.Item item) {
		Identifier id = BuiltInRegistries.ITEM.getKey(item);
		if (!"minecraft".equals(id.getNamespace())) {
			return false;
		}
		String path = id.getPath();
		String kind;
		if (path.startsWith("diamond_")) {
			kind = path.substring("diamond_".length());
		} else if (path.startsWith("netherite_")) {
			kind = path.substring("netherite_".length());
		} else {
			return false;
		}
		return GUARDED_KINDS.contains(kind);
	}

	/** Should using the item in this hand be stopped right now? Shows a message when it is. */
	public static boolean blocks(Player player, InteractionHand hand) {
		ModConfig.Durability d = ConfigManager.get().durability;
		if (!d.stopEnabled || player == null || player.isCreative() || player.isSpectator()) {
			return false;
		}
		ItemStack stack = player.getItemInHand(hand);
		if (!isGuarded(stack) || !stack.isDamageableItem()) {
			return false;
		}
		int left = stack.getMaxDamage() - stack.getDamageValue();
		if (left > d.stopAtDurability) {
			return false;
		}
		if (d.allowOverride && Keybinds.DURABILITY_OVERRIDE.isDown()) {
			return false;
		}
		long now = System.currentTimeMillis();
		if (now - lastMessage > 1500) {
			lastMessage = now;
			Component message = Component.empty()
					.append(stack.getHoverName().copy().withStyle(ChatFormatting.RED))
					.append(Component.literal(" is nearly broken (" + left + " left)").withStyle(ChatFormatting.RED));
			if (d.allowOverride) {
				message = message.copy().append(Component.literal(" - hold ").withStyle(ChatFormatting.GRAY))
						.append(Keybinds.DURABILITY_OVERRIDE.getTranslatedKeyMessage().copy().withStyle(ChatFormatting.YELLOW))
						.append(Component.literal(" to use anyway").withStyle(ChatFormatting.GRAY));
			}
			Minecraft.getInstance().gui.hud.setOverlayMessage(message, false);
		}
		return true;
	}
}
