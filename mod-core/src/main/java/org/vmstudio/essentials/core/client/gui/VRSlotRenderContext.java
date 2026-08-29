package org.vmstudio.essentials.core.client.gui;

import net.minecraft.world.inventory.Slot;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.vmstudio.essentials.core.client.extensions.AbstractContainerScreenExtension;

/**
 * Tracks which container screen is painting right now, so that code drawing on behalf of that
 * screen from <i>outside</i> of it can still be told about the VR slot layout.
 * <p>
 * Since 1.21.2 the recipe book keeps its ghost recipe as a map of vanilla {@link Slot}s
 * ({@code GhostSlots}) and reads {@code Slot#x}/{@code Slot#y} when it draws, instead of being
 * handed explicit coordinates like it was before. Those fields are final, so the ghost overlay is
 * moved onto the VR layout the same way every other slot is - by redirecting the field reads - and
 * this holder is what tells that redirect which screen the ghost belongs to.
 * <p>
 * GUI rendering is single threaded and the window is opened for the duration of a single
 * {@code AbstractContainerScreen#render} call, so a plain static field is enough.
 */
public final class VRSlotRenderContext {

    private static AbstractContainerScreenExtension rendering;

    private VRSlotRenderContext() {}

    public static void begin(@Nullable AbstractContainerScreenExtension screen) {
        rendering = screen;
    }

    public static void end() {
        rendering = null;
    }

    /**
     * @return VR placement of the given slot on the screen currently being rendered,
     *         or null when there is none
     */
    public static @Nullable ContainerSlot vrSlot(@NotNull Slot slot) {
        AbstractContainerScreenExtension screen = rendering;
        return screen == null ? null : screen.visorEssentials$getVRSlot(slot);
    }
}
