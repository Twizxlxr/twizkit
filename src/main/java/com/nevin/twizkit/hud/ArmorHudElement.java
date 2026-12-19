package com.nevin.twizkit.hud;

import com.nevin.twizkit.TwizKit;
import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.config.ModConfig;
import com.nevin.twizkit.config.ModConfig.Anchor;
import com.nevin.twizkit.config.ModConfig.Orientation;
import com.nevin.twizkit.config.ModConfig.Side;
import com.nevin.twizkit.feature.DurabilityWatch;
import com.nevin.twizkit.mixin.HudInvoker;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * Your armor pieces in a small hotbar-style strip. Placed by its anchor setting (next to the
 * hotbar by default), or anywhere once dragged in the layout editor.
 */
public final class ArmorHudElement extends HudElement {
	public static final ArmorHudElement INSTANCE = new ArmorHudElement();

	public static final int STEP = 20;
	public static final int SIZE = 22;
	private static final int HOTBAR_GAP = 98;
	private static final int OFFHAND_GAP = 29;
	private static final int ATTACK_INDICATOR_GAP = 23;
	public static final int WARNING_SIZE = 8;

	private static final Identifier HOTBAR = Identifier.withDefaultNamespace("hud/hotbar");
	private static final Identifier SLOT = Identifier.withDefaultNamespace("hud/hotbar_offhand_left");
	public static final Identifier WARNING = Identifier.fromNamespaceAndPath(TwizKit.ID, "hud/warning");
	private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private static final Identifier[] EMPTY_ICONS = {
			Identifier.withDefaultNamespace("container/slot/helmet"),
			Identifier.withDefaultNamespace("container/slot/chestplate"),
			Identifier.withDefaultNamespace("container/slot/leggings"),
			Identifier.withDefaultNamespace("container/slot/boots")};

	private ArmorHudElement() {
		super("armor", "Armor HUD");
	}

	private static ModConfig.ArmorHud cfg() {
		return ConfigManager.get().armorHud;
	}

	private static Player player(Minecraft mc) {
		return mc.getCameraEntity() instanceof Player p ? p : null;
	}

	/** A shown piece and which armor slot it belongs to (for its empty-slot icon). */
	private record Piece(ItemStack stack, int slot) {
	}

	private static List<Piece> pieces(Minecraft mc, boolean preview) {
		ModConfig.ArmorHud c = cfg();
		Player player = player(mc);
		List<Piece> all = new ArrayList<>();
		for (int i = 0; i < SLOTS.length; i++) {
			all.add(new Piece(player == null ? ItemStack.EMPTY : player.getItemBySlot(SLOTS[i]), i));
		}
		List<Piece> shown = switch (c.shown) {
			case ALWAYS -> all;
			case IF_ANY -> all.stream().allMatch(p -> p.stack.isEmpty()) ? List.of() : all;
			case NOT_EMPTY -> all.stream().filter(p -> !p.stack.isEmpty()).toList();
			case DAMAGED -> all.stream().filter(p -> DurabilityWatch.isLow(p.stack, c.warnBelowDurability, c.warnBelowPercent)).toList();
		};
		if (shown.isEmpty() && preview && mc.level == null) {
			// No world loaded: items cannot be created yet, so show four empty slots.
			shown = List.of(new Piece(ItemStack.EMPTY, 0), new Piece(ItemStack.EMPTY, 1), new Piece(ItemStack.EMPTY, 2), new Piece(ItemStack.EMPTY, 3));
		} else if (shown.isEmpty() && preview) {
			shown = List.of(new Piece(new ItemStack(Items.DIAMOND_HELMET), 0), new Piece(new ItemStack(Items.DIAMOND_CHESTPLATE), 1),
					new Piece(new ItemStack(Items.DIAMOND_LEGGINGS), 2), new Piece(new ItemStack(Items.DIAMOND_BOOTS), 3));
		}
		if (c.reversed) {
			shown = new ArrayList<>(shown).reversed();
		}
		return shown;
	}

	@Override
	public boolean enabled(ModConfig config) {
		return config.armorHud.enabled;
	}

	@Override
	public boolean visible(Minecraft mc, boolean preview) {
		return !pieces(mc, preview).isEmpty();
	}

	private static int length(int count) {
		return SIZE + (count - 1) * STEP;
	}

	@Override
	public int width(Minecraft mc, boolean preview) {
		int n = pieces(mc, preview).size();
		return cfg().orientation == Orientation.VERTICAL ? SIZE : length(n);
	}

	@Override
	public int height(Minecraft mc, boolean preview) {
		int n = pieces(mc, preview).size();
		return cfg().orientation == Orientation.VERTICAL ? length(n) : SIZE;
	}

	@Override
	public ModConfig.HudPos defaultPos() {
		return new ModConfig.HudPos(0, 1, -(HOTBAR_GAP + 41), 0);
	}

	@Override
	public void onDragged() {
		cfg().anchor = Anchor.CUSTOM;
		ConfigManager.save();
	}

	@Override
	public void onReset() {
		if (cfg().anchor == Anchor.CUSTOM) {
			cfg().anchor = Anchor.HOTBAR;
			ConfigManager.save();
		}
	}

	/** Placement from the anchor settings; null for the dragged position. */
	@Override
	public int[] customPlace(Minecraft mc, int w, int h, int screenW, int screenH) {
		ModConfig.ArmorHud c = cfg();
		if (c.anchor == Anchor.CUSTOM) {
			return null;
		}
		boolean left = c.side == Side.LEFT;
		int x;
		if (c.anchor == Anchor.HOTBAR) {
			int extra = hotbarExtraGap(mc, c);
			x = left ? screenW / 2 - HOTBAR_GAP - extra - w - c.offsetX : screenW / 2 + HOTBAR_GAP + extra + c.offsetX;
		} else if (c.anchor == Anchor.TOP_CENTER) {
			x = (screenW - w) / 2 + c.offsetX;
		} else {
			x = left ? c.offsetX : screenW - w - c.offsetX;
		}
		int y = switch (c.anchor) {
			case TOP, TOP_CENTER -> c.offsetY;
			case CENTER -> (screenH - h) / 2 + c.offsetY;
			default -> screenH - h - c.offsetY;
		};
		return new int[]{x, y};
	}

	/** Room left for the offhand slot or the attack indicator on the armor HUD's side of the hotbar. */
	private static int hotbarExtraGap(Minecraft mc, ModConfig.ArmorHud c) {
		Player player = player(mc);
		HumanoidArm sideArm = c.side == Side.LEFT ? HumanoidArm.LEFT : HumanoidArm.RIGHT;
		boolean mainArmSide = player == null || player.getMainArm() == sideArm;
		return switch (c.offhandSlot) {
			case ALWAYS_IGNORE -> 0;
			case ALWAYS_LEAVE_SPACE -> mainArmSide ? ATTACK_INDICATOR_GAP : OFFHAND_GAP;
			case ADHERE -> {
				if (player == null) {
					yield 0;
				}
				if (mainArmSide) {
					yield mc.options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR && player.getAttackStrengthScale(0) < 1
							? ATTACK_INDICATOR_GAP : 0;
				}
				yield player.getOffhandItem().isEmpty() ? 0 : OFFHAND_GAP;
			}
		};
	}

	/** Whether durability text and warnings go above the strip (they go below when it sits at the top). */
	private static boolean extrasAbove() {
		Anchor a = cfg().anchor;
		return a != Anchor.TOP && a != Anchor.TOP_CENTER;
	}

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, boolean preview) {
		ModConfig.ArmorHud c = cfg();
		List<Piece> pieces = pieces(mc, preview);
		if (pieces.isEmpty()) {
			return;
		}
		int length = length(pieces.size());
		boolean vertical = c.orientation == Orientation.VERTICAL;

		g.pose().pushMatrix();
		if (vertical) {
			g.pose().rotate(Mth.HALF_PI);
			g.pose().translate(0, -SIZE);
		}
		drawFrame(g, c.style, pieces.size(), length);
		g.pose().popMatrix();

		Player player = player(mc);
		Font font = mc.font;
		if (!com.nevin.twizkit.hooks.Hooks.isOk("HudInvoker")) {
			return;
		}
		HudInvoker hud = (HudInvoker) mc.gui.hud;
		for (int i = 0; i < pieces.size(); i++) {
			Piece piece = pieces.get(i);
			ItemStack stack = piece.stack;
			int x = vertical ? 0 : STEP * i;
			int y = vertical ? STEP * i : 0;
			if (stack.isEmpty()) {
				if (c.showIcons || (preview && mc.level == null)) {
					g.blitSprite(GuiPipeline.TEXTURED, EMPTY_ICONS[piece.slot], x + 3, y + 3, 16, 16);
				}
			} else if (player != null) {
				hud.twizkit$extractSlot(g, x + 3, y + 3, player, stack, i + 1);
			} else {
				g.item(stack, x + 3, y + 3);
			}

			int extraY = y;
			if (!vertical && extrasAbove()) {
				extraY = y;
			} else if (!vertical) {
				extraY = y + SIZE;
			}
			if (!stack.isEmpty() && stack.isDamageableItem() && c.durabilityDisplay != ModConfig.DurabilityDisplay.BAR
					&& c.durabilityDisplay != ModConfig.DurabilityDisplay.NONE) {
				String text = durabilityText(stack, c.durabilityDisplay);
				if (!vertical) {
					int ty = extrasAbove() ? extraY - font.lineHeight : extraY;
					g.centeredText(font, text, x + SIZE / 2, ty, ARGB.opaque(stack.getBarColor()));
					extraY = extrasAbove() ? ty : ty + font.lineHeight;
				} else {
					int tx = c.side == Side.LEFT ? SIZE + 1 : -font.width(text) - 1;
					g.text(font, text, tx, y + (SIZE - font.lineHeight) / 2 + 1, ARGB.opaque(stack.getBarColor()));
				}
			}
			if (c.showWarning && DurabilityWatch.isLow(stack, c.warnBelowDurability, c.warnBelowPercent)) {
				int bob = DurabilityWatch.bob(c.warningBob, i);
				if (!vertical) {
					int wy = extrasAbove() ? extraY - WARNING_SIZE - 2 : extraY + 2;
					g.blitSprite(GuiPipeline.TEXTURED, WARNING, x + (SIZE - WARNING_SIZE) / 2, wy + bob, WARNING_SIZE, WARNING_SIZE);
				} else {
					int wx = c.side == Side.LEFT ? SIZE + 2 : -WARNING_SIZE - 2;
					g.blitSprite(GuiPipeline.TEXTURED, WARNING, wx + bob, y + (SIZE - WARNING_SIZE) / 2, WARNING_SIZE, WARNING_SIZE);
				}
			}
		}
	}

	private static void drawFrame(GuiGraphicsExtractor g, ModConfig.HudStyle style, int count, int length) {
		int white = 0xFFFFFFFF;
		switch (style) {
			case HOTBAR -> {
				g.blitSprite(GuiPipeline.TEXTURED, HOTBAR, 182, 22, 0, 0, 0, 0, length - 3, SIZE, white);
				g.blitSprite(GuiPipeline.TEXTURED, HOTBAR, 182, 22, 182 - 3, 0, length - 3, 0, 3, SIZE, white);
			}
			case ROUNDED_CORNERS -> {
				if (count > 1) {
					g.blitSprite(GuiPipeline.TEXTURED, SLOT, 29, 24, 0, 1, 0, 0, 3, SIZE, white);
					g.blitSprite(GuiPipeline.TEXTURED, HOTBAR, 182, 22, 3, 0, 3, 0, length - 6, SIZE, white);
					g.blitSprite(GuiPipeline.TEXTURED, SLOT, 29, 24, SIZE - 3, 1, length - 3, 0, 3, SIZE, white);
				} else {
					g.blitSprite(GuiPipeline.TEXTURED, SLOT, 29, 24, 0, 1, 0, 0, SIZE, SIZE, white);
				}
			}
			case ROUNDED -> {
				if (count > 1) {
					int border = (SIZE - STEP) / 2;
					g.blitSprite(GuiPipeline.TEXTURED, SLOT, 29, 24, 0, 1, 0, 0, SIZE - border, SIZE, white);
					for (int i = 1; i < count - 1; i++) {
						g.blitSprite(GuiPipeline.TEXTURED, SLOT, 29, 24, border, 1, border + i * STEP, 0, STEP, SIZE, white);
					}
					g.blitSprite(GuiPipeline.TEXTURED, SLOT, 29, 24, 1, 1, length - STEP - border, 0, SIZE - border, SIZE, white);
				} else {
					g.blitSprite(GuiPipeline.TEXTURED, SLOT, 29, 24, 0, 1, 0, 0, SIZE, SIZE, white);
				}
			}
			case NONE -> {
			}
		}
	}

	public static String durabilityText(ItemStack stack, ModConfig.DurabilityDisplay display) {
		int left = stack.getMaxDamage() - stack.getDamageValue();
		return switch (display) {
			case PERCENT -> (int) Math.floor(100.0 * left / stack.getMaxDamage()) + "%";
			default -> Integer.toString(left);
		};
	}

	/** The rectangle the strip covers on screen, including its warnings, or null when hidden. */
	public static int[] effectiveBounds(Minecraft mc, int screenW, int screenH) {
		if (!cfg().enabled) {
			return null;
		}
		int[] b = HudElements.bounds(INSTANCE, mc, screenW, screenH, false);
		if (b == null) {
			return null;
		}
		ModConfig.ArmorHud c = cfg();
		if (c.orientation == Orientation.HORIZONTAL) {
			int extra = 0;
			if (c.showWarning) {
				extra += WARNING_SIZE + 2 + c.warningBob / 2;
			}
			if (c.durabilityDisplay == ModConfig.DurabilityDisplay.NUMBER || c.durabilityDisplay == ModConfig.DurabilityDisplay.PERCENT) {
				extra += mc.font.lineHeight;
			}
			b[3] += extra;
			if (extrasAbove()) {
				b[1] -= extra;
			}
		}
		return b;
	}
}
