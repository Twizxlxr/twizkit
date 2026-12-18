package com.nevin.twizkit.feature;

import com.nevin.twizkit.TwizKit;
import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.mixin.SlotWrapperAccessor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Slot lock: a locked inventory slot's item cannot be dropped, thrown, picked up, shift-clicked,
 * swapped or dragged. Locks are per slot (hotbar, main inventory, armor, offhand) and saved
 * separately for each server or singleplayer world.
 */
public final class SlotLock {
	public static final Identifier ICON = Identifier.fromNamespaceAndPath(TwizKit.ID, "hud/lock");
	public static final int OFFHAND = 40;
	private static long lastMessage;

	private SlotLock() {
	}

	public static boolean enabled() {
		return ConfigManager.get().slotLock.enabled;
	}

	/** Which server or world the locks belong to. */
	public static String context() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.getCurrentServer() != null) {
			return "server:" + mc.getCurrentServer().ip.toLowerCase(java.util.Locale.ROOT);
		}
		if (mc.getSingleplayerServer() != null) {
			return "world:" + mc.getSingleplayerServer().getWorldData().getLevelName();
		}
		return "other";
	}

	private static List<Integer> locks() {
		return ConfigManager.get().slotLocks.getOrDefault(context(), List.of());
	}

	public static boolean isLocked(int inventorySlot) {
		return enabled() && locks().contains(inventorySlot);
	}

	/** The slot number in your own inventory, or -1 for any other slot (chests, crafting, ...). */
	public static int inventoryIndex(Slot slot) {
		if (slot instanceof SlotWrapperAccessor wrapper) {
			slot = wrapper.twizkit$target();
		}
		LocalPlayer player = Minecraft.getInstance().player;
		if (slot == null || player == null || !(slot.container instanceof Inventory inventory) || inventory.player != player) {
			return -1;
		}
		return slot.getContainerSlot();
	}

	public static boolean isLocked(Slot slot) {
		int index = inventoryIndex(slot);
		return index >= 0 && isLocked(index);
	}

	public static void toggle(Slot slot) {
		int index = inventoryIndex(slot);
		if (index < 0 || !enabled()) {
			return;
		}
		var all = ConfigManager.get().slotLocks;
		List<Integer> list = new ArrayList<>(all.getOrDefault(context(), List.of()));
		boolean nowLocked = !list.remove((Integer) index);
		if (nowLocked) {
			list.add(index);
		}
		if (list.isEmpty()) {
			all.remove(context());
		} else {
			all.put(context(), list);
		}
		ConfigManager.save();
		message(Component.literal(nowLocked ? "Slot locked" : "Slot unlocked").withStyle(nowLocked ? ChatFormatting.GOLD : ChatFormatting.GRAY), true);
	}

	public static void clearHere() {
		ConfigManager.get().slotLocks.remove(context());
		ConfigManager.save();
	}

	/** Whether an inventory action would move or drop a locked item. */
	public static boolean blocks(Slot slot, int button, ContainerInput input, AbstractContainerMenu menu) {
		if (!enabled()) {
			return false;
		}
		boolean blocked = false;
		if (slot != null && isLocked(slot)) {
			blocked = true;
		} else if (input == ContainerInput.SWAP && (button >= 0 && button < 9 || button == OFFHAND) && isLocked(button)) {
			// number key or F while hovering another slot: would move the locked hotbar/offhand item
			blocked = true;
		} else if (input == ContainerInput.PICKUP_ALL && !menu.getCarried().isEmpty()) {
			// double-click collects matching items from every slot, locked ones included
			ItemStack carried = menu.getCarried();
			for (Slot s : menu.slots) {
				if (s.hasItem() && isLocked(s) && ItemStack.isSameItemSameComponents(s.getItem(), carried)) {
					blocked = true;
					break;
				}
			}
		}
		if (blocked) {
			message(Component.literal("That slot is locked").withStyle(ChatFormatting.RED), false);
		}
		return blocked;
	}

	private static void message(Component text, boolean always) {
		long now = System.currentTimeMillis();
		if (always || now - lastMessage > 1000) {
			lastMessage = now;
			Minecraft.getInstance().gui.hud.setOverlayMessage(text, false);
		}
	}

	/** Dropping the held hotbar item in the world (Q). */
	public static boolean blocksDrop(LocalPlayer player) {
		return isLocked(player.getInventory().getSelectedSlot());
	}

	/** Swapping hands (F) in the world. */
	public static boolean blocksHandSwap(LocalPlayer player) {
		return isLocked(player.getInventory().getSelectedSlot()) || isLocked(OFFHAND);
	}

	public static void blockedMessage() {
		message(Component.literal("That slot is locked").withStyle(ChatFormatting.RED), false);
	}

	// ---------------------------------------------------------------- icons

	public static void drawIcon(GuiGraphicsExtractor g, int slotX, int slotY) {
		if (ConfigManager.get().slotLock.showIcon) {
			g.blitSprite(GuiPipeline.TEXTURED, ICON, slotX - 1, slotY - 1, 7, 8);
		}
	}

	public static void renderHotbar(GuiGraphicsExtractor g, Minecraft mc) {
		LocalPlayer player = mc.player;
		if (player == null || !enabled() || !ConfigManager.get().slotLock.showIcon) {
			return;
		}
		int center = g.guiWidth() / 2;
		int y = g.guiHeight() - 19;
		for (int i = 0; i < 9; i++) {
			if (isLocked(i)) {
				drawIcon(g, center - 90 + i * 20 + 2, y);
			}
		}
		if (isLocked(OFFHAND) && !player.getOffhandItem().isEmpty()) {
			int x = player.getMainArm().getOpposite() == HumanoidArm.LEFT ? center - 91 - 26 : center + 91 + 10;
			drawIcon(g, x, y);
		}
	}
}
