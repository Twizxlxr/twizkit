package com.nevin.twizkit.hud;

import com.nevin.twizkit.config.ModConfig;
import com.nevin.twizkit.feature.ChestMemory;
import com.nevin.twizkit.feature.Minimap;
import com.nevin.twizkit.feature.Waypoints;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;

/** The minimap on the HUD: top right by default, movable in the HUD editor. */
public class MinimapElement extends HudElement {
	public static final MinimapElement INSTANCE = new MinimapElement();
	/** Size on screen, in GUI pixels (set in HUD settings). */
	private static int size() {
		return Math.clamp(cfg().size, 64, 192);
	}

	private MinimapElement() {
		super("minimap", "Minimap");
	}

	private static ModConfig.MinimapSettings cfg() {
		return com.nevin.twizkit.config.ConfigManager.get().minimap;
	}

	@Override
	public boolean enabled(ModConfig config) {
		return config.minimap.enabled;
	}

	@Override
	public boolean visible(Minecraft mc, boolean preview) {
		return preview || (mc.player != null && mc.level != null);
	}

	@Override
	public int width(Minecraft mc, boolean preview) {
		return size();
	}

	@Override
	public int height(Minecraft mc, boolean preview) {
		return size();
	}

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, boolean preview) {
		int S = size();
		boolean round = cfg().shape == ModConfig.MapShape.ROUND;
		boolean rotate = cfg().rotate;
		if (mc.player == null || mc.level == null) {
			g.fill(0, 0, S, S, 0xC0101216);
			g.centeredText(mc.font, Component.literal("Minimap"), S / 2, S / 2 - 4, 0xFFB8BDC7);
			return;
		}
		if (!Minimap.hasSurface(mc.level)) {
			g.fill(0, 0, S, S, 0xC0101216);
			g.centeredText(mc.font, Component.literal("No map here"), S / 2, S / 2 - 4, 0xFF8A909C);
			return;
		}
		double px = mc.player.getX();
		double pz = mc.player.getZ();
		float yaw = mc.player.getYRot();
		Minimap.updateTexture(mc, px, pz, yaw, rotate, round);
		if (!round) {
			// soft shadow and a thin frame
			g.fill(1, 1, S + 3, S + 3, 0x50000000);
			g.fill(-1, -1, S + 1, S + 1, 0xFF0E0F12);
		}
		g.blit(GuiPipeline.TEXTURED, Minimap.TEXTURE, 0, 0, 0, 0, S, S, Minimap.SIZE, Minimap.SIZE, Minimap.SIZE, Minimap.SIZE, 0xFFFFFFFF);

		float toGui = S / (float) Minimap.SIZE;
		float radius = S / 2F;
		float c = S / 2F;
		String dimension = Waypoints.currentDimension(mc);

		// waypoints, your death spots and a Find Item chest, kept on the rim when they're off the map
		for (Waypoints.Waypoint w : Waypoints.here()) {
			if (w.visible && w.dimension.equals(dimension)) {
				dot(g, Minimap.toMap(px, pz, w.x + 0.5, w.z + 0.5, yaw, rotate), toGui, c, radius, round, w.color);
			}
		}
		var chest = ChestMemory.highlight;
		if (chest != null && chest.dimension().equals(dimension)) {
			dot(g, Minimap.toMap(px, pz, chest.pos().getX() + 0.5, chest.pos().getZ() + 0.5, yaw, rotate), toGui, c, radius, round, 0xFFFFB020);
		}

		// north, east, south and west around the edge
		String[] letters = {"N", "E", "S", "W"};
		double[][] directions = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
		for (int i = 0; i < 4; i++) {
			float[] m = Minimap.toMap(0, 0, directions[i][0], directions[i][1], yaw, rotate);
			double length = Math.hypot(m[0], m[1]);
			float lx = (float) (c + m[0] / length * (radius - 6));
			float ly = (float) (c + m[1] / length * (radius - 6));
			if (!round) {
				lx = Math.clamp(lx, 5, S - 5);
				ly = Math.clamp(ly, 5, S - 5);
			}
			int color = i == 0 ? 0xFFFF6060 : 0xFFE0E3EA;
			g.centeredText(mc.font, Component.literal(letters[i]), Math.round(lx), Math.round(ly) - 4, color);
		}

		// you: an arrow pointing the way you face (always up when the map turns with you)
		g.pose().pushMatrix();
		g.pose().translate(c, c);
		g.pose().rotate(rotate ? 0 : (float) Math.toRadians(yaw + 180));
		for (int row = 0; row < 6; row++) {
			int half = row / 2;
			g.fill(-half - 1, -3 + row - 1, half + 2, -3 + row + 1, 0xFF000000);
		}
		for (int row = 0; row < 5; row++) {
			int half = row / 2;
			g.fill(-half, -3 + row, half + 1, -3 + row + 1, 0xFFFFFFFF);
		}
		g.pose().popMatrix();
	}

	private static void dot(GuiGraphicsExtractor g, float[] offset, float toGui, float c, float radius, boolean round, int color) {
		float x = offset[0] * toGui;
		float y = offset[1] * toGui;
		float limit = radius - 4;
		boolean outside;
		if (round) {
			double distance = Math.hypot(x, y);
			outside = distance > limit;
			if (outside) {
				x = (float) (x / distance * limit);
				y = (float) (y / distance * limit);
			}
		} else {
			outside = Math.abs(x) > limit || Math.abs(y) > limit;
			x = Math.clamp(x, -limit, limit);
			y = Math.clamp(y, -limit, limit);
		}
		int size = outside ? 1 : 2;
		int dx = Math.round(c + x);
		int dy = Math.round(c + y);
		g.fill(dx - size - 1, dy - size - 1, dx + size + 1, dy + size + 1, 0xFF000000);
		g.fill(dx - size, dy - size, dx + size, dy + size, color);
	}

	@Override
	public ModConfig.HudPos defaultPos() {
		return new ModConfig.HudPos(1, -1, 4, 4);
	}
}
