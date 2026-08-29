package org.vmstudio.essentials.core.mixin.client.gui.containers;

import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import net.minecraft.client.gui.screens.recipebook.GhostSlots;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.vmstudio.essentials.core.client.gui.ContainerSlot;
import org.vmstudio.essentials.core.client.gui.VRSlotRenderContext;

import java.util.function.BiConsumer;

/**
 * Since 1.21.2 the recipe book keeps its ghost recipe as a map of menu slots and draws it from
 * {@code Slot#x}/{@code Slot#y}, which are final. The hint would therefore land on the vanilla
 * slot grid instead of the VR one.
 * <p>
 * The drawing itself happens inside a lambda, which cannot be targeted portably across loaders,
 * so the slot handed to that lambda is swapped instead: the map walk is wrapped and every slot
 * is replaced by its VR stand-in. The map keys are untouched, so the ghost tooltip lookup in
 * {@code extractTooltip} still finds the hovered slot.
 */
@Mixin(GhostSlots.class)
public abstract class GhostSlotsMixin {

    @Redirect(
            // PORT-26.1: GhostSlots.render -> extractRenderState; the map walk is unchanged.
            method = "extractRenderState",
            at = @At(value = "INVOKE",
                    target = "Lit/unimi/dsi/fastutil/objects/Reference2ObjectMap;forEach(Ljava/util/function/BiConsumer;)V")
    )
    private void visorEssentials$ghostOnVRSlots(Reference2ObjectMap<Slot, Object> ingredients,
                                                BiConsumer<Slot, Object> action) {
        ingredients.forEach(
                (slot, ghost) -> action.accept(visorEssentials$vrSlot(slot), ghost)
        );
    }

    @Unique
    private static Slot visorEssentials$vrSlot(Slot slot) {
        ContainerSlot vrSlot = VRSlotRenderContext.vrSlot(slot);
        return vrSlot == null ? slot : vrSlot.vrSlot();
    }
}
