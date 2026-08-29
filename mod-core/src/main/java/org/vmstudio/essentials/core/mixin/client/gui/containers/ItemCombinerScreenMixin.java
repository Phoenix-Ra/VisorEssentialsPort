package org.vmstudio.essentials.core.mixin.client.gui.containers;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.ItemCombinerScreen;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.vmstudio.essentials.core.client.extensions.AbstractContainerScreenExtension;

/**
 * The panel texture swap for the two screens that do not blit their own background: the anvil and
 * the smithing table both inherit it from {@link ItemCombinerScreen}.
 * <p>
 * PORT-26.1: up to 1.21.11 each of those two mixins redirected the whole inherited
 * {@code ItemCombinerScreen#renderBg} call and drew the VR texture plus the error icon in its
 * place. That was safe then, because {@code renderBg} only drew the panel - the blurred/darkened
 * screen backdrop came from {@code AbstractContainerScreen#renderBackground}, which called
 * {@code super.renderBackground} (i.e. {@code Screen}) before it.
 * <p>
 * 26.1 merged those two: {@code renderBg} is gone, {@code AbstractContainerScreen} no longer
 * overrides the background at all, and {@code ItemCombinerScreen#extractBackground} now starts
 * with {@code super.extractBackground(...)} - the backdrop - before blitting the panel. Redirecting
 * that call away would therefore also delete the backdrop for exactly these two screens, while the
 * other twenty kept it. Redirecting the panel blit instead restores the old split: the backdrop and
 * the error icon still run, and only the texture changes - the same shape every other container
 * mixin in this package uses.
 */
@Mixin(ItemCombinerScreen.class)
public abstract class ItemCombinerScreenMixin implements AbstractContainerScreenExtension {

    @Redirect(
            method = "extractBackground",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V")
    )
    private void visorEssentials$background(GuiGraphicsExtractor instance,
                                            RenderPipeline pipeline,
                                            Identifier atlasLocation,
                                            int x, int y,
                                            float uOffset, float vOffset,
                                            int uWidth, int vHeight,
                                            int textureWidth, int textureHeight) {
        Identifier vrTexture = visorEssentials$getVRBackgroundTexture();
        instance.blit(
                pipeline,
                visorEssentials$isVRContainer() && vrTexture != null ? vrTexture : atlasLocation,
                x, y, uOffset, vOffset, uWidth, vHeight, textureWidth, textureHeight
        );
    }
}
