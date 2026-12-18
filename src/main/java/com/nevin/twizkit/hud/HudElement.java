package com.nevin.twizkit.hud;

import com.nevin.twizkit.config.ModConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** A piece of the HUD that can be dragged to a new spot in the layout editor. */
public abstract class HudElement {
	public final String id;
	public final String label;

	protected HudElement(String id, String label) {
		this.id = id;
		this.label = label;
	}

	public abstract boolean enabled(ModConfig config);

	/** Whether it has something to show right now. Preview mode always shows sample content. */
	public abstract boolean visible(Minecraft mc, boolean preview);

	/** Unscaled size in GUI pixels. */
	public abstract int width(Minecraft mc, boolean preview);

	public abstract int height(Minecraft mc, boolean preview);

	/** Draws at 0,0; the caller has already moved and scaled the drawing. */
	public abstract void render(GuiGraphicsExtractor g, Minecraft mc, boolean preview);

	public abstract ModConfig.HudPos defaultPos();

	/** An element with its own placement rules returns its top-left here; null means use the dragged position. */
	public int[] customPlace(Minecraft mc, int w, int h, int screenW, int screenH) {
		return null;
	}

	/** Called after the element was dragged to a new spot. */
	public void onDragged() {
	}

	/** Called when the element is put back to its default spot. */
	public void onReset() {
	}

	public float scale(ModConfig config) {
		return 1.0F;
	}
}
