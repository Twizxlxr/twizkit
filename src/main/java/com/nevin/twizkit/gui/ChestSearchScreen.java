package com.nevin.twizkit.gui;

import com.nevin.twizkit.feature.ChestMemory;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** "Where did I put it?" Search the chests you've opened; click a chest to mark it in the world. */
public class ChestSearchScreen extends Screen {
	private static final int W = 300;
	private static final int ROW = 12;
	private static final int HEADER = 20;
	private final @Nullable Screen parent;
	private EditBox box;
	private List<ChestMemory.Result> results = List.of();
	private int scroll;
	private int left;
	private int top;

	private record Line(ChestMemory.@Nullable Result result, ChestMemory.@Nullable Location location) {
	}

	private final List<Line> lines = new ArrayList<>();

	public ChestSearchScreen(@Nullable Screen parent) {
		super(Component.literal("Find Item"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		left = (width - W) / 2;
		top = 20;
		String old = box != null ? box.getValue() : "";
		box = new EditBox(font, left + 8, top + 18, W - 16, 16, Component.literal("Search"));
		box.setHint(Component.literal("What are you looking for?").withColor(0xFF777777));
		box.setValue(old);
		box.setResponder(this::update);
		addRenderableWidget(box);
		setInitialFocus(box);
		update(old);
	}

	private void update(String query) {
		results = ChestMemory.search(query);
		scroll = 0;
		lines.clear();
		for (ChestMemory.Result result : results) {
			lines.add(new Line(result, null));
			int shown = 0;
			for (ChestMemory.Location location : result.locations()) {
				if (shown++ == 5) {
					break;
				}
				lines.add(new Line(result, location));
			}
		}
	}

	private int listTop() {
		return top + 42;
	}

	private int visibleLines() {
		return Math.max(1, (height - listTop() - 24) / ROW);
	}

	private static String direction(double dx, double dz) {
		String[] names = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
		double angle = Math.toDegrees(Math.atan2(-dx, dz));
		return names[Math.floorMod((int) Math.round(angle / 45), 8)];
	}

	private String where(ChestMemory.Location location) {
		ChestMemory.Stored s = location.container();
		String block = ChestMemory.itemName(s.block);
		if (ChestMemory.isEnderChest(s)) {
			return "Ender Chest";
		}
		if (location.distance() == Double.MAX_VALUE) {
			return block + " in " + com.nevin.twizkit.feature.Waypoints.dimensionName(s.dimension) + " at " + s.x + " " + s.y + " " + s.z;
		}
		String way = direction(s.x - minecraft.player.getX(), s.z - minecraft.player.getZ());
		return String.format(Locale.ROOT, "%s, %dm %s (%d %d %d)", block, Math.round(location.distance()), way, s.x, s.y, s.z);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		int mx = g.mouseX();
		int my = g.mouseY();
		g.fill(left, top, left + W, height - 10, 0xF0121419);
		g.fill(left, top, left + W, top + 1, 0xFF3D5A80);
		g.centeredText(font, title, width / 2, top + 6, 0xFFE0E3EA);
		int y = listTop();
		if (box.getValue().isBlank()) {
			g.centeredText(font, Component.literal(ChestMemory.countHere() + " containers remembered here"), width / 2, y + 4, 0xFF8A909C);
			g.centeredText(font, Component.literal("Open chests, barrels and shulker boxes to add them."), width / 2, y + 18, 0xFF8A909C);
		} else if (lines.isEmpty()) {
			g.centeredText(font, Component.literal("Not in any container you've opened here"), width / 2, y + 4, 0xFFFF7777);
		}
		for (int i = scroll; i < Math.min(lines.size(), scroll + visibleLines()); i++) {
			Line line = lines.get(i);
			if (line.location() == null) {
				ChestMemory.Result result = line.result();
				ItemStack icon = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(result.id())));
				g.pose().pushMatrix();
				g.pose().translate(left + 8, y - 2);
				g.pose().scale(0.75F, 0.75F);
				g.item(icon, 0, 0);
				g.pose().popMatrix();
				g.text(font, Component.literal(result.name() + "  \u00d7" + result.total()), left + 24, y + 2, 0xFFFFFFFF);
			} else {
				boolean hover = mx >= left + 4 && mx < left + W - 4 && my >= y && my < y + ROW;
				if (hover) {
					g.fill(left + 4, y, left + W - 4, y + ROW, 0xFF2A2E37);
				}
				String text = "\u00d7" + line.location().count() + "  " + where(line.location());
				g.text(font, Component.literal(text), left + 24, y + 2, hover ? 0xFFFFFFFF : 0xFFB8BDC7);
			}
			y += ROW;
		}
		g.centeredText(font, Component.literal("Click a chest to mark it in the world"), width / 2, height - 22, 0xFF5A5F6A);
		super.extractRenderState(g);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		if (minecraft.level == null) {
			super.extractBackground(g);
		} else {
			extractBlurredBackground(g);
		}
		g.fill(0, 0, width, height, 0x90101216);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.isLeftMouse() && event.x() >= left + 4 && event.x() < left + W - 4) {
			int index = scroll + (int) ((event.y() - listTop()) / ROW);
			if (event.y() >= listTop() && index >= scroll && index < lines.size()) {
				Line line = lines.get(index);
				if (line.location() != null && !ChestMemory.isEnderChest(line.location().container())) {
					minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
					ChestMemory.show(line.location().container(), line.result().name());
					onClose();
					return true;
				}
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
		scroll = Math.clamp(scroll - (int) Math.signum(scrollY) * 3, 0, Math.max(0, lines.size() - visibleLines()));
		return true;
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** For the test run. */
	public void setQuery(String text) {
		box.setValue(text);
	}
}
