package org.vmstudio.essentials.core.client.extensions;

import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import org.vmstudio.essentials.core.client.gui.ContainerSlot;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public interface AbstractContainerScreenExtension {

    // Defaults used to not override
    // already implemented methods via mixin
    // for VrInvScreen

    default void visorEssentials$preInit(){

    }

    default void visorEssentials$fillVRSlots(@NotNull List<ContainerSlot> slots){

    }

    default boolean visorEssentials$supportsVRContainer(){
        return false;
    }

    default void visorEssentials$setVRContainer(boolean flag){

    }

    default boolean visorEssentials$isVRContainer(){
        return false;
    }

    /**
     * The texture this screen paints its panel with while it is shown in a VR container overlay,
     * or null when the screen has none.
     * <p>
     * PORT-26.1: only the two {@code ItemCombinerScreen} screens need this. Every other screen
     * blits its background from its own {@code extractBackground}, so its mixin can redirect that
     * blit directly and keep the texture in a private field. The anvil and the smithing table
     * inherit the blit from {@code ItemCombinerScreen} instead, and 26.1 made that inherited
     * method also carry {@code Screen.extractBackground} - the blur/darken backdrop - which used
     * to sit outside {@code renderBg} in the separate {@code AbstractContainerScreen.renderBackground}.
     * Redirecting the whole inherited call the way 1.21.11 did would now silently drop that
     * backdrop, so the redirect moved down onto the blit inside {@code ItemCombinerScreen} and
     * asks the concrete screen which texture to use through this hook.
     */
    @Nullable
    default Identifier visorEssentials$getVRBackgroundTexture(){
        return null;
    }



    @NotNull
    default List<ContainerSlot> visorEssentials$getVRSlots(){
        return List.of();
    }

    /**
     * VR placement of a single vanilla slot, or null when the screen has no VR
     * layout or the slot is not part of it.
     */
    @Nullable
    default ContainerSlot visorEssentials$getVRSlot(@NotNull Slot slot){
        return null;
    }



    default int visorEssentials$getEdgeX(){
        return -1;
    }
    default void visorEssentials$setEdgeX(int value){

    }

    default int visorEssentials$getEdgeY(){
        return -1;
    }
    default void visorEssentials$setEdgeY(int value){

    }

    default int visorEssentials$getEdgeWidth(){
        return -1;
    }
    default void visorEssentials$setEdgeWidth(int value){

    }

    default int visorEssentials$getEdgeHeight(){
        return -1;
    }
    default void visorEssentials$setEdgeHeight(int value){

    }
}
