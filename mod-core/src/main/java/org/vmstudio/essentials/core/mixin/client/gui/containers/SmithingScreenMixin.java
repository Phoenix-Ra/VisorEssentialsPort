package org.vmstudio.essentials.core.mixin.client.gui.containers;

import org.vmstudio.essentials.core.client.extensions.AbstractContainerScreenExtension;
import org.vmstudio.essentials.core.common.VisorEssentials;
import net.minecraft.client.gui.screens.inventory.ItemCombinerScreen;
import net.minecraft.client.gui.screens.inventory.SmithingScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.SmithingMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.vmstudio.visor.api.compatibility.mcversion.McVersionUtils;

@Mixin(SmithingScreen.class)
public abstract class SmithingScreenMixin
        extends ItemCombinerScreen<SmithingMenu>
        implements AbstractContainerScreenExtension {
    @Unique
    private Identifier visorEssentials$VrTexture = McVersionUtils.newResourceLoc(
            VisorEssentials.MOD_ID,
            "textures/gui/container/smithing.png"
    );

    public SmithingScreenMixin(SmithingMenu menu, Inventory playerInventory, Component title, Identifier menuResource) {
        super(menu, playerInventory, title, menuResource);
    }

    @Override
    public void visorEssentials$preInit() {
        imageWidth = 176;
        imageHeight = 82;
    }

    @Inject(method = "subInit", at = @At("TAIL"))
    private void visorEssentials$updateEdges(CallbackInfo ci){

        visorEssentials$setEdgeX(leftPos);
        visorEssentials$setEdgeY(topPos);
        visorEssentials$setEdgeWidth(imageWidth);
        visorEssentials$setEdgeHeight(imageHeight);
    }

    /**
     * PORT-26.1: was a {@code @Redirect} of the inherited {@code ItemCombinerScreen#renderBg} call.
     * The panel blit now lives behind {@link org.vmstudio.essentials.core.mixin.client.gui.containers.ItemCombinerScreenMixin},
     * which asks for the texture here - see that class for why the redirect had to move.
     */
    @Override
    public Identifier visorEssentials$getVRBackgroundTexture() {
        return visorEssentials$VrTexture;
    }

    @Override
    public boolean visorEssentials$supportsVRContainer() {
        return true;
    }
}
