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
		int border = Math.clamp(cfg().border, 0, 4);
		// the round border is part of the picture, in texture pixels
		Minimap.updateTexture(mc, px, pz, yaw, rotate, round, border * (float) Minimap.SIZE / S);
		if (!round) {
			// soft shadow and a frame as thick as set
			g.fill(1, 1, S + 2 + border, S + 2 + border, 0x50000000);
			if (border > 0) {
				g.fill(-border, -border, S + border, S + border, 0xFF0E0F12);
			}
		}
		g.blit(GuiPipeline.TEXTURED, Minimap.TEXTURE, 0, 0, 0, 0, S, S, Minimap.SIZE, Minimap.SIZE, Minimap.SIZE, Minimap.SIZE, Minimap.dayNightTint(mc));

		float toGui = S / (float) Minimap.SIZE;
		float radius = S / 2F;
		float c = S / 2F;
		String dimension = Waypoints.currentDimension(mc);

		// where you've walked
		for (double[] p : com.nevin.twizkit.feature.Trail.here(mc)) {
			if (Double.isNaN(p[0])) {
				continue;
			}
			float[] o = Minimap.toMap(px, pz, p[0], p[1], yaw, rotate);
			float tx = o[0] * toGui, ty = o[1] * toGui;
			if (round ? tx * tx + ty * ty > (radius - 3) * (radius - 3) : Math.abs(tx) > radius - 2 || Math.abs(ty) > radius - 2) {
				continue;
			}
			int dx = Math.round(c + tx), dy = Math.round(c + ty);
			g.fill(dx, dy, dx + 1, dy + 1, 0xC0FFE27A);
		}

		// waypoints, your death spots and a Find Item chest, kept on the rim when they're off the map
		for (Waypoints.Waypoint w : Waypoints.here()) {
			if (w.visible && w.dimension.equals(dimension)) {
				dot(g, Minimap.toMap(px, pz, w.x + 0.5, w.z + 0.5, yaw, rotate), toGui, c, radius, round, w.color);
			}
		}
		if (com.nevin.twizkit.feature.PortalMemory.enabled()) {
			for (var portal : com.nevin.twizkit.feature.PortalMemory.here()) {
				if (portal.dimension.equals(dimension)) {
					dot(g, Minimap.toMap(px, pz, portal.x + 0.5, portal.z + 0.5, yaw, rotate), toGui, c, radius, round, 0xFF8A3DE0);
				}
			}
		}
		var chest = ChestMemory.highlight;
		if (chest != null && chest.dimension().equals(dimension)) {
			dot(g, Minimap.toMap(px, pz, chest.pos().getX() + 0.5, chest.pos().getZ() + 0.5, yaw, rotate), toGui, c, radius, round, 0xFFFFB020);
		}

		// other players near you, as their faces (only ones the server already sends you)
		if (cfg().players) {
			int face = Math.clamp(cfg().playerIconSize, 4, 16);
			for (var other : mc.level.players()) {
				if (other == mc.player || other.isInvisibleTo(mc.player)) {
					continue;
				}
				float[] o = Minimap.toMap(px, pz, other.getX(), other.getZ(), yaw, rotate);
				float tx = o[0] * toGui, ty = o[1] * toGui;
				float limit = radius - face / 2F - 2;
				if (round ? tx * tx + ty * ty > limit * limit : Math.abs(tx) > limit || Math.abs(ty) > limit) {
					continue;
				}
				int fx = Math.round(c + tx - face / 2F), fy = Math.round(c + ty - face / 2F);
				g.fill(fx - 1, fy - 1, fx + face + 1, fy + face + 1, 0xFF000000);
				net.minecraft.client.gui.components.PlayerFaceExtractor.extractRenderState(g, other.getSkin(), fx, fy, face);
			}
		}

		// north, east, south and west around the edge
		String[] letters = {"N", "E", "S", "W"};
		double[][] directions = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
		// small and see-through, so they don't cover the map; north a soft red
		float letterScale = 0.6F;
		for (int i = 0; i < 4; i++) {
			float[] m = Minimap.toMap(0, 0, directions[i][0], directions[i][1], yaw, rotate);
			double length = Math.hypot(m[0], m[1]);
			float inset = 4 + Math.clamp(cfg().border, 0, 4);
			float lx = (float) (c + m[0] / length * (radius - inset));
			float ly = (float) (c + m[1] / length * (radius - inset));
			if (!round) {
				lx = Math.clamp(lx, inset, S - inset);
				ly = Math.clamp(ly, inset, S - inset);
			}
			int color = i == 0 ? 0xE0FF7A7A : 0xB0E8EAF0;
			g.pose().pushMatrix();
			g.pose().translate(lx, ly);
			g.pose().scale(letterScale, letterScale);
			g.text(mc.font, letters[i], -mc.font.width(letters[i]) / 2, -4, color, true);
			g.pose().popMatrix();
		}

		// you: an arrow pointing the way you face (always up when the map turns with you)
		PlayerArrow.draw(g, c, c, rotate ? 0 : yaw + 180, PlayerArrow.minimapSize());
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
