package com.nevin.twizkit.gui.options;

/** A row that runs an action when clicked, such as opening the controls screen. */
public class ButtonOption extends Option<Void> {
	public final String buttonText;
	public final Runnable action;

	public ButtonOption(String name, String description, String buttonText, Runnable action) {
		super(name, description, c -> null, (c, v) -> {
		});
		this.buttonText = buttonText;
		this.action = action;
	}

	@Override
	public String valueText(com.nevin.twizkit.config.ModConfig c) {
		return buttonText;
	}
}
