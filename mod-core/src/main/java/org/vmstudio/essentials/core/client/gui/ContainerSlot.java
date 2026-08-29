package org.vmstudio.essentials.core.client.gui;

import net.minecraft.world.inventory.Slot;
import org.jetbrains.annotations.NotNull;

/**
 * A menu slot together with the place it is drawn at inside a VR container screen.
 */
public final class ContainerSlot {

    private final Slot parent;
    private final int vrPosX;
    private final int vrPosY;

    private Slot vrSlot;

    public ContainerSlot(@NotNull Slot parent, int vrPosX, int vrPosY) {
        this.parent = parent;
        this.vrPosX = vrPosX;
        this.vrPosY = vrPosY;
    }

    public @NotNull Slot parent() {
        return parent;
    }

    public int vrPosX() {
        return vrPosX;
    }

    public int vrPosY() {
        return vrPosY;
    }

    /**
     * The slot as seen by code that reads {@code Slot#x}/{@code Slot#y} directly and cannot be
     * redirected - since 1.21.2 those fields are final, so a stand-in slot sitting at the VR
     * position is handed out instead. Returns the parent itself when the VR layout leaves the
     * slot where vanilla put it.
     */
    public @NotNull Slot vrSlot() {
        if (vrPosX == parent.x && vrPosY == parent.y) {
            return parent;
        }
        if (vrSlot == null) {
            vrSlot = new Slot(parent.container, parent.getContainerSlot(), vrPosX, vrPosY);
        }
        return vrSlot;
    }
}
