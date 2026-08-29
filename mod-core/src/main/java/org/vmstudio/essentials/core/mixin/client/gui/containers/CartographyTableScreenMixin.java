package org.vmstudio.essentials.core.mixin.client.gui.containers;

import org.vmstudio.essentials.core.client.extensions.AbstractContainerScreenExtension;
import org.vmstudio.essentials.core.common.VisorEssentials;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CartographyTableScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.CartographyTableMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.vmstudio.visor.api.compatibility.mcversion.McVersionUtils;


@Mixin(CartographyTableScreen.class)
public abstract class CartographyTableScreenMixin
        extends AbstractContainerScreen<CartographyTableMenu>
        implements AbstractContainerScreenExtension {
    @Unique
    private Identifier visorEssentials$VrTexture = McVersionUtils.newResourceLoc(
            VisorEssentials.MOD_ID,
            "textures/gui/container/cartography_table.png"
    );

    public CartographyTableScreenMixin(CartographyTableMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }


    @Override
    public void visorEssentials$preInit() {
        imageWidth = 176;
        imageHeight = 89;
    }

    // PORT-26.1: this screen no longer has a render() of its own. 1.21.11 overrode it only to
    // add the tooltip pass ("super.render(...); this.renderTooltip(...)"), and 26.1 folded that
    // into AbstractContainerScreen.extractRenderState, so the override was deleted outright.
    // extractBackground is the only per-frame method the class still declares - it runs once a
    // frame from Screen.extractRenderStateWithTooltipAndSubtitles, just before the slot pass -
    // and the edges it publishes are init-time values that do not change mid-frame.
    @Inject(method = "extractBackground", at = @At("HEAD"))
    private void visorEssentials$updateEdges(CallbackInfo ci){
        visorEssentials$setEdgeX(leftPos);
        visorEssentials$setEdgeY(topPos);
        visorEssentials$setEdgeWidth(imageWidth);
        visorEssentials$setEdgeHeight(imageHeight);
    }

    @Redirect(method = "extractBackground", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V", ordinal = 0))
    private void visorEssentials$background(GuiGraphicsExtractor instance, RenderPipeline pipeline, Identifier atlasLocation, int x, int y, float uOffset, float vOffset, int uWidth, int vHeight, int textureWidth, int textureHeight){
        instance.blit(
                pipeline,
                visorEssentials$isVRContainer() ? visorEssentials$VrTexture : atlasLocation,
                x, y, uOffset, vOffset, uWidth, vHeight, textureWidth, textureHeight
        );
    }


    @Override
    public boolean visorEssentials$supportsVRContainer() {
        return true;
    }
}
