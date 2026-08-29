package org.vmstudio.essentials.core.client.gui;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.util.Util;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Double-click detection for a screen shown inside a VR overlay.
 * <p>
 * Up to 1.21.4 {@code AbstractContainerScreen} timed double clicks itself, from its own
 * {@code lastClickTime}/{@code lastClickButton} fields, so any caller that simply forwarded clicks
 * got "double-click a slot to gather the stack" for free. 1.21.11 moved that decision out to the
 * caller: the screen is handed an {@code isDoubleClick} flag and only checks that the slot matches
 * ({@code this.doubleclick = this.lastClickSlot == slot && isDoubleClick}). Vanilla computes the
 * flag in {@code MouseHandler}; Visor's VR cursor has no double-click detection and passes a
 * constant {@code false}, so the gather-stack click stopped working in every VR overlay.
 * <p>
 * This reproduces {@code MouseHandler}'s rule for the overlays this addon owns: same screen, same
 * button, inside {@code DOUBLE_CLICK_THRESHOLD_MS} - and, like vanilla, the click is only recorded
 * as the new reference point when the screen actually consumed it.
 */
public final class VRDoubleClick {

    /** {@code MouseHandler.DOUBLE_CLICK_THRESHOLD_MS} */
    private static final long THRESHOLD_MS = 250L;

    private long lastClickTime;
    private int lastClickButton = -1;
    private Screen lastClickScreen;

    /** The overlay's own {@code mouseClicked}, to be called with the corrected flag. */
    @FunctionalInterface
    public interface Dispatch {
        boolean mouseClicked(@NotNull MouseButtonEvent event, boolean doubleClick);
    }

    /**
     * Forwards the click with {@code doubleClick} filled in whenever the caller could not
     * determine it, and remembers the click if it was consumed.
     *
     * @param screen      the screen the overlay is currently showing, or null
     * @param doubleClick what the caller claimed - honoured as-is when already true
     * @return whatever the delegate returned
     */
    public boolean dispatch(@Nullable Screen screen,
                            @NotNull MouseButtonEvent event,
                            boolean doubleClick,
                            @NotNull Dispatch delegate) {
        long now = Util.getMillis();
        boolean isDoubleClick = doubleClick
                || (lastClickScreen == screen
                && lastClickButton == event.button()
                && now - lastClickTime < THRESHOLD_MS);

        boolean consumed = delegate.mouseClicked(event, isDoubleClick);
        if (consumed) {
            lastClickTime = now;
            lastClickButton = event.button();
            lastClickScreen = screen;
        }
        return consumed;
    }
}
