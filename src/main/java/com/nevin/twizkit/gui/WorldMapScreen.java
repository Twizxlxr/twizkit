package com.nevin.twizkit.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.nevin.twizkit.Keybinds;
import com.nevin.twizkit.feature.ChestMemory;
import com.nevin.twizkit.feature.MapStore;
import com.nevin.twizkit.feature.Minimap;
import com.nevin.twizkit.feature.Waypoints;
import com.nevin.twizkit.feature.XaeroImport;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.Nullable;

/** Full-screen map of everywhere you've explored: drag to move, scroll to zoom, right-click for a waypoint. */
public class WorldMapScreen extends Screen {
	private static final float[] ZOOMS = {0.0625F, 0.125F, 0.25F, 0.5F, 1F, 2F, 4F, 8F};
	private static int zoom = 4;
	private final @Nullable Screen parent;
	private double centerX;
	private double centerZ;
	private boolean dragged;

	public WorldMapScreen(@Nullable Screen parent) {
		super(Component.literal("World Map"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		if (minecraft.player != null && centerX == 0 && centerZ == 0) {
			centerX = minecraft.player.getX();
			centerZ = minecraft.player.getZ();
		}
	}

	private float scale() {
		return ZOOMS[zoom];
	}

	private double worldX(double screenX) {
		return centerX + (screenX - width / 2.0) / scale();
	}

	private double worldZ(double screenY) {
		return centerZ + (screenY - height / 2.0) / scale();
	}

	private int screenX(double worldX) {
		return (int) Math.round((worldX - centerX) * scale() + width / 2.0);
	}

	private int screenY(double worldZ) {
		return (int) Math.round((worldZ - centerZ) * scale() + height / 2.0);
	}

	private record Button(int x, int y, int w, String label, Runnable action) {
		boolean hit(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + 14;
		}
	}

	private java.util.List<Button> buttons() {
		java.util.List<Button> list = new java.util.ArrayList<>();
		int x = width - 6;
		String[] labels = XaeroImport.available() ? new String[] {"Close", "Centre", XaeroImport.recolour() ? "Redo Xaero Import" : "Import Xaero Map"} : new String[] {"Close", "Centre"};
		for (String label : labels) {
			int w = font.width(label) + 10;
			x -= w;
			Runnable action = switch (label) {
				case "Close" -> this::onClose;
				case "Centre" -> () -> {
					centerX = minecraft.player.getX();
					centerZ = minecraft.player.getZ();
				};
				default -> XaeroImport::start;
			};
			list.add(new Button(x, 5, w, label, action));
			x -= 4;
		}
		return list;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		int mx = g.mouseX();
		int my = g.mouseY();
		g.fill(0, 0, width, height, 0xFF0E0F12);
		if (minecraft.level == null || minecraft.player == null) {
			return;
		}
		if (!Minimap.hasSurface(minecraft.level)) {
			g.centeredText(font, Component.literal("No map here: this dimension has a roof"), width / 2, height / 2, 0xFF8A909C);
		} else {
			drawRegions(g);
			drawMarkers(g, mx, my);
		}

		// top bar
		g.fill(0, 0, width, 24, 0xC0101216);
		String where = Waypoints.dimensionName(Waypoints.currentDimension(minecraft));
		g.text(font, Component.literal("World Map  \u00b7  " + where), 8, 8, 0xFFE0E3EA);
		for (Button b : buttons()) {
			boolean hover = b.hit(mx, my);
			g.fill(b.x(), b.y(), b.x() + b.w(), b.y() + 14, hover ? 0xFF4A6C99 : 0xFF3D5A80);
			g.centeredText(font, Component.literal(b.label()), b.x() + b.w() / 2, b.y() + 3, 0xFFFFFFFF);
		}
		String status = XaeroImport.status();
		if (!status.isEmpty()) {
			g.text(font, Component.literal(status), 8 + font.width("World Map  \u00b7  " + where) + 14, 8, 0xFFF2B872);
		}

		// bottom bar
		g.fill(0, height - 18, width, height, 0xC0101216);
		float s = scale();
		String zoomText = s >= 1 ? Math.round(s) + "x" : "1:" + Math.round(1 / s);
		String cursor = String.format(Locale.ROOT, "X %d   Z %d      Zoom %s", (int) Math.floor(worldX(mx)), (int) Math.floor(worldZ(my)), zoomText);
		// the biome under the mouse
		String biome = my > 24 && my < height - 18
				? com.nevin.twizkit.feature.BiomeMap.nameAt(minecraft, (int) Math.floor(worldX(mx)), (int) Math.floor(worldZ(my))) : null;
		if (biome != null) {
			cursor += "      " + biome;
		}
		String other = com.nevin.twizkit.feature.PortalMemory.otherSide(Waypoints.currentDimension(minecraft), worldX(mx), worldZ(my));
		if (other != null) {
			cursor += "      \u2192 " + other;
		}
		g.text(font, Component.literal(cursor), 8, height - 13, 0xFFE0E3EA);
		String help = "Drag to move \u00b7 Scroll to zoom \u00b7 Right-click: new waypoint";
		if (font.width(cursor) + font.width(help) + 24 > width) {
			help = "Right-click: new waypoint";
		}
		if (font.width(cursor) + font.width(help) + 24 <= width) {
			g.text(font, Component.literal(help), width - 8 - font.width(help), height - 13, 0xFF8A909C);
		}
		super.extractRenderState(g);
	}

	private void drawRegions(GuiGraphicsExtractor g) {
		MapStore.beginFrame();
		int r0x = Math.floorDiv((int) Math.floor(worldX(0)), MapStore.REGION);
		int r1x = Math.floorDiv((int) Math.floor(worldX(width)), MapStore.REGION);
		int r0z = Math.floorDiv((int) Math.floor(worldZ(0)), MapStore.REGION);
		int r1z = Math.floorDiv((int) Math.floor(worldZ(height)), MapStore.REGION);
		for (int rx = r0x; rx <= r1x; rx++) {
			for (int rz = r0z; rz <= r1z; rz++) {
				int tint = com.nevin.twizkit.feature.Minimap.dayNightTint(minecraft);
				// zoomed out: the small copies keep memory low however far you zoom
				boolean small = scale() <= 0.25F;
				MapStore.Region region = small ? MapStore.regionForLod(rx, rz) : MapStore.region(rx, rz);
				Identifier texture = small ? MapStore.lodTexture(minecraft, region) : MapStore.texture(minecraft, region);
				int size = small ? MapStore.LOD : MapStore.REGION;
				int x0 = screenX(rx * (double) MapStore.REGION);
				int z0 = screenY(rz * (double) MapStore.REGION);
				int x1 = screenX((rx + 1) * (double) MapStore.REGION);
				int z1 = screenY((rz + 1) * (double) MapStore.REGION);
				if (texture == null) {
					// still loading: a faint tile so the map doesn't look broken
					g.fill(x0 + 1, z0 + 1, x1 - 1, z1 - 1, 0xFF15171C);
					continue;
				}
				g.blit(GuiPipeline.TEXTURED, texture, x0, z0, 0, 0, x1 - x0, z1 - z0, size, size, size, size, tint);
			}
		}
	}

	private com.nevin.twizkit.feature.PortalMemory.@Nullable Portal hoveredPortal;

	/** Where you've walked this session: a faint dotted line. */
	private void drawTrail(GuiGraphicsExtractor g) {
		double[] prev = null;
		int size = scale() >= 2 ? 2 : 1;
		for (double[] p : com.nevin.twizkit.feature.Trail.here(minecraft)) {
			if (Double.isNaN(p[0])) {
				prev = null;
				continue;
			}
			double x1 = screenX(p[0]), y1 = screenY(p[1]);
			if (prev == null) {
				prev = new double[] {x1, y1};
			}
			// dots along the step, one every couple of pixels
			double len = Math.hypot(x1 - prev[0], y1 - prev[1]);
			int n = Math.max(1, (int) (len / 2));
			for (int i = 1; i <= n; i++) {
				int x = (int) Math.round(prev[0] + (x1 - prev[0]) * i / n);
				int y = (int) Math.round(prev[1] + (y1 - prev[1]) * i / n);
				if (x >= 0 && y >= 0 && x < width && y < height) {
					g.fill(x, y, x + size, y + size, 0xC0FFE27A);
				}
			}
			prev[0] = x1;
			prev[1] = y1;
		}
	}

	private void drawMarkers(GuiGraphicsExtractor g, int mx, int my) {
		hoveredPortal = null;
		drawTrail(g);
		String dimension = Waypoints.currentDimension(minecraft);
		String hoverName = null;
		int hx = 0;
		int hy = 0;
		for (Waypoints.Waypoint w : Waypoints.here()) {
			if (!w.visible || !w.dimension.equals(dimension)) {
				continue;
			}
			int x = screenX(w.x + 0.5);
			int y = screenY(w.z + 0.5);
			g.fill(x - 5, y - 5, x + 5, y + 5, 0xFF000000);
			g.fill(x - 4, y - 4, x + 4, y + 4, w.color);
			String symbol = w.symbolOrInitial();
			g.centeredText(font, Component.literal(symbol), x, y - 3, brightness(w.color) > 0.6 ? 0xFF000000 : 0xFFFFFFFF);
			if (Math.abs(mx - x) <= 5 && Math.abs(my - y) <= 5) {
				hoverName = w.displayName() + "  (" + w.x + " " + w.y + " " + w.z + ")";
				hx = x;
				hy = y;
			}
		}
		// Nether portals you've used, with where they lead
		if (com.nevin.twizkit.feature.PortalMemory.enabled()) {
			for (var portal : com.nevin.twizkit.feature.PortalMemory.here()) {
				if (!portal.dimension.equals(dimension)) {
					continue;
				}
				int x = screenX(portal.x + 0.5);
				int y = screenY(portal.z + 0.5);
				g.fill(x - 4, y - 6, x + 4, y + 6, 0xFF14081F);
				g.fill(x - 3, y - 5, x + 3, y + 5, 0xFF8A3DE0);
				g.fill(x - 1, y - 3, x + 1, y + 3, 0xFFD9A8FF);
				if (Math.abs(mx - x) <= 5 && Math.abs(my - y) <= 7) {
					hoverName = portal.label() + "   (right-click: forget)";
					hx = x;
					hy = y;
					hoveredPortal = portal;
				}
			}
		}
		var chest = ChestMemory.highlight;
		if (chest != null && chest.dimension().equals(dimension)) {
			int x = screenX(chest.pos().getX() + 0.5);
			int y = screenY(chest.pos().getZ() + 0.5);
			g.fill(x - 4, y - 4, x + 4, y + 4, 0xFF000000);
			g.fill(x - 3, y - 3, x + 3, y + 3, 0xFFFFB020);
		}
		// other players near you, as their faces
		if (com.nevin.twizkit.config.ConfigManager.get().minimap.players && minecraft.level != null) {
			for (var other : minecraft.level.players()) {
				if (other == minecraft.player || other.isInvisibleTo(minecraft.player)) {
					continue;
				}
				int x = screenX(other.getX());
				int y = screenY(other.getZ());
				g.fill(x - 5, y - 5, x + 5, y + 5, 0xFF000000);
				net.minecraft.client.gui.components.PlayerFaceExtractor.extractRenderState(g, other.getSkin(), x - 4, y - 4, 8);
				if (Math.abs(mx - x) <= 5 && Math.abs(my - y) <= 5) {
					hoverName = other.getName().getString() + "  (" + (int) other.distanceTo(minecraft.player) + "m)" + in(other);
					hx = x;
					hy = y;
				}
			}
		}
		// you
		int px = screenX(minecraft.player.getX());
		int py = screenY(minecraft.player.getZ());
		com.nevin.twizkit.hud.PlayerArrow.draw(g, px, py, minecraft.player.getYRot() + 180, com.nevin.twizkit.hud.PlayerArrow.minimapSize() + 3);
		if (hoverName == null && Math.abs(mx - px) <= 6 && Math.abs(my - py) <= 6) {
			hoverName = "You" + in(minecraft.player);
			hx = px;
			hy = py;
		}
		if (hoverName != null) {
			int w = font.width(hoverName) + 8;
			// to the left of the marker when it wouldn't fit on the right
			int left = hx + 8 + w > width - 4 ? hx - 8 - w : hx + 8;
			g.fill(left, hy - 6, left + w, hy + 7, 0xE0101216);
			g.text(font, Component.literal(hoverName), left + 4, hy - 3, 0xFFFFFFFF);
		}
	}

	/** " · Biome" for where someone is, or nothing when it isn't known. */
	private static String in(net.minecraft.world.entity.Entity entity) {
		String biome = com.nevin.twizkit.feature.BiomeMap.nameAt(entity);
		return biome == null ? "" : "  \u00b7  " + biome;
	}

	private static float brightness(int argb) {
		return (0.299F * ((argb >> 16) & 255) + 0.587F * ((argb >> 8) & 255) + 0.114F * (argb & 255)) / 255.0F;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		dragged = false;
		if (event.isLeftMouse()) {
			for (Button b : buttons()) {
				if (b.hit(event.x(), event.y())) {
					minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
					b.action().run();
					return true;
				}
			}
		}
		if (event.isRightMouse() && event.y() > 24 && event.y() < height - 18 && minecraft.player != null) {
			if (hoveredPortal != null) {
				com.nevin.twizkit.feature.PortalMemory.forget(hoveredPortal);
				hoveredPortal = null;
				return true;
			}
			Waypoints.Waypoint w = Waypoints.create(minecraft);
			w.x = (int) Math.floor(worldX(event.x()));
			w.z = (int) Math.floor(worldZ(event.y()));
			minecraft.gui.setScreen(new WaypointEditScreen(this, w, true));
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (event.isLeftMouse()) {
			dragged = true;
			centerX -= dx / scale();
			centerZ -= dy / scale();
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
		// zoom around the cursor
		double wx = worldX(mx);
		double wz = worldZ(my);
		zoom = Math.clamp(zoom + (scrollY > 0 ? 1 : -1), 0, ZOOMS.length - 1);
		centerX = wx - (mx - width / 2.0) / scale();
		centerZ = wz - (my - height / 2.0) / scale();
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (Keybinds.WORLD_MAP.matches(event)) {
			onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
