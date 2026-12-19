package com.nevin.twizkit.feature;

import java.util.List;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.jspecify.annotations.Nullable;

/** Extra methods TwizKit adds to the chat box (see ChatComponentMixin). */
public interface ChatAccess {
	List<GuiMessage> twizkit$messages();

	/** Rebuild the visible lines, for example after the search text changed. */
	void twizkit$refresh();

	/** The message drawn at this spot on the screen, or null. */
	@Nullable GuiMessage twizkit$messageAt(double mouseX, double mouseY);

	/** How many lines are visible with the current search. */
	int twizkit$visibleLines();
}
