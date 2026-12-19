package com.nevin.twizkit.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.config.ModConfig;
import com.nevin.twizkit.feature.ChatAccess;
import com.nevin.twizkit.feature.ChatTweaks;
import com.nevin.twizkit.gui.TextFormatterScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Chat screen: Find and Aa buttons, the search box (Ctrl+F) and right-click to copy a message. */
@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin extends Screen {
	@Unique
	private static final int BUTTON_H = 12;
	@Unique
	private EditBox twizkit$search;
	@Unique
	private boolean twizkit$searchOpen;
	@Unique
	private String twizkit$note = "";
	@Unique
	private long twizkit$noteAt;

	protected ChatScreenMixin(Component title) {
		super(title);
	}

	@Unique
	private static ModConfig.ChatSettings twizkit$config() {
		return ConfigManager.get().chat;
	}

	@Unique
	private int twizkit$buttonsY() {
		return this.height - 28;
	}

	/** Left edge of the Find button and of the Aa button (or -1 when hidden). */
	@Unique
	private int[] twizkit$buttonX() {
		int x = this.width - 2;
		int aa = -1;
		int find = -1;
		if (twizkit$config().formatterButton) {
			x -= 20;
			aa = x;
			x -= 3;
		}
		if (twizkit$config().search) {
			x -= 28;
			find = x;
		}
		return new int[] {find, aa};
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void twizkit$addSearch(CallbackInfo ci) {
		// bottom left, just above the input: clear of the hotbar at any window size
		this.twizkit$search = new EditBox(this.font, 6, this.twizkit$buttonsY() + 1, 140, 10, Component.literal("Search chat"));
		this.twizkit$search.setMaxLength(60);
		this.twizkit$search.setHint(Component.literal("Search chat...").withColor(0xFF777777));
		this.twizkit$search.setValue(ChatTweaks.query());
		this.twizkit$search.setResponder(ChatTweaks::setQuery);
		this.twizkit$search.setVisible(this.twizkit$searchOpen);
		this.addRenderableWidget(this.twizkit$search);
	}

	@Unique
	private void twizkit$toggleSearch() {
		this.twizkit$searchOpen = !this.twizkit$searchOpen;
		this.twizkit$search.setVisible(this.twizkit$searchOpen);
		if (this.twizkit$searchOpen) {
			this.setFocused(this.twizkit$search);
		} else {
			this.twizkit$search.setValue("");
			ChatTweaks.setQuery("");
			this.setFocused(((ChatScreenAccessor) this).twizkit$input());
		}
	}

	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void twizkit$drawButtons(GuiGraphicsExtractor g, CallbackInfo ci) {
		int[] buttons = this.twizkit$buttonX();
		int y = this.twizkit$buttonsY();
		int mx = g.mouseX();
		int my = g.mouseY();
		if (buttons[0] >= 0) {
			this.twizkit$button(g, buttons[0], y, 28, "Find", this.twizkit$searchOpen, mx, my);
			if (this.twizkit$searchOpen) {
				g.fill(this.twizkit$search.getX() - 3, y, this.twizkit$search.getX() + this.twizkit$search.getWidth() + 2, y + BUTTON_H, 0xC0101216);
				if (!ChatTweaks.query().isEmpty() && this.minecraft.gui.hud.getChat() instanceof ChatAccess chat) {
					String found = chat.twizkit$visibleLines() == 0 ? "No results" : "";
					if (!found.isEmpty()) {
						g.text(this.font, Component.literal(found), this.twizkit$search.getX() + this.twizkit$search.getWidth() + 6, y + 2, 0xFFFF7777);
					}
				}
			}
		}
		if (buttons[1] >= 0) {
			this.twizkit$button(g, buttons[1], y, 20, "Aa", false, mx, my);
			if (mx >= buttons[1] && mx < buttons[1] + 20 && my >= y && my < y + BUTTON_H) {
				g.setTooltipForNextFrame(Component.literal("Text formatter: colours, gradients and symbols"), mx, my);
			}
		}
		if (!this.twizkit$note.isEmpty() && System.currentTimeMillis() - this.twizkit$noteAt < 1500) {
			g.text(this.font, Component.literal(this.twizkit$note), this.twizkit$searchOpen ? 160 : 4, y + 2, 0xFF7FD8A8);
		}
	}

	@Unique
	private void twizkit$button(GuiGraphicsExtractor g, int x, int y, int w, String label, boolean on, int mx, int my) {
		boolean hover = mx >= x && mx < x + w && my >= y && my < y + BUTTON_H;
		g.fill(x, y, x + w, y + BUTTON_H, on ? 0xE03D5A80 : hover ? 0xE02A2E37 : 0xC0101216);
		g.centeredText(this.font, Component.literal(label), x + w / 2, y + 2, 0xFFE0E3EA);
	}

	@Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
	private void twizkit$clicks(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
		double mx = event.x();
		double my = event.y();
		int[] buttons = this.twizkit$buttonX();
		int y = this.twizkit$buttonsY();
		if (event.isLeftMouse() && my >= y && my < y + BUTTON_H) {
			if (buttons[0] >= 0 && mx >= buttons[0] && mx < buttons[0] + 28) {
				this.twizkit$click();
				this.twizkit$toggleSearch();
				cir.setReturnValue(true);
				return;
			}
			if (buttons[1] >= 0 && mx >= buttons[1] && mx < buttons[1] + 20) {
				this.twizkit$click();
				this.minecraft.gui.setScreen(new TextFormatterScreen((Screen) (Object) this));
				cir.setReturnValue(true);
				return;
			}
		}
		if (event.isRightMouse() && twizkit$config().copyOnRightClick && this.minecraft.gui.hud.getChat() instanceof ChatAccess chat) {
			GuiMessage message = chat.twizkit$messageAt(mx, my);
			if (message != null) {
				this.minecraft.keyboardHandler.setClipboard(ChatTweaks.original(message).getString());
				this.twizkit$note = "Message copied";
				this.twizkit$noteAt = System.currentTimeMillis();
				this.twizkit$click();
				cir.setReturnValue(true);
			}
		}
	}

	@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
	private void twizkit$keys(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
		if (twizkit$config().search && event.key() == InputConstants.KEY_F && event.hasControlDown()) {
			this.twizkit$toggleSearch();
			cir.setReturnValue(true);
			return;
		}
		if (this.twizkit$searchOpen && this.getFocused() == this.twizkit$search) {
			if (event.key() == InputConstants.KEY_ESCAPE) {
				this.twizkit$toggleSearch();
			} else if (event.key() != InputConstants.KEY_RETURN && event.key() != InputConstants.KEY_NUMPADENTER) {
				this.twizkit$search.keyPressed(event);
			}
			cir.setReturnValue(true);
		}
	}

	/** Searching ends when chat closes. */
	@Inject(method = "removed", at = @At("HEAD"))
	private void twizkit$endSearch(CallbackInfo ci) {
		if (!(this.minecraft.gui.screen() instanceof TextFormatterScreen)) {
			ChatTweaks.setQuery("");
			this.twizkit$searchOpen = false;
		}
	}

	@Unique
	private void twizkit$click() {
		this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
	}

	/** For the test run. */
	@Unique
	public void twizkit$openSearch(String text) {
		if (!this.twizkit$searchOpen) {
			this.twizkit$toggleSearch();
		}
		this.twizkit$search.setValue(text);
	}
}
