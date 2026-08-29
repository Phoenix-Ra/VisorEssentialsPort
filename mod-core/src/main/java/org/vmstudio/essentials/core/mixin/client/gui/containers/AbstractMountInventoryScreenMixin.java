package org.vmstudio.essentials.core.mixin.client.gui.containers;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractMountInventoryScreen;
import net.minecraft.client.gui.screens.inventory.HorseInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractMountInventoryMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.vmstudio.essentials.core.client.extensions.AbstractContainerScreenExtension;
import org.vmstudio.essentials.core.common.VisorEssentials;
import org.vmstudio.visor.api.compatibility.mcversion.McVersionUtils;

/**
 * 1.21.11 pulled the horse inventory's drawing out of {@code HorseInventoryScreen} into a shared
 * {@link AbstractMountInventoryScreen}, which paints the background from an abstract
 * {@code getBackgroundTextureLocation()} hook. The screen the panel used to redirect therefore no
 * longer draws anything itself, so the VR texture swap moves down to the base class - the same
 * move {@code AbstractFurnaceScreenMixin} already makes for the three furnace screens.
 * <p>
 * The base class also serves the nautilus, which has no VR texture, so the texture is chosen by
 * the concrete screen type and {@code supportsVRContainer} stays false when none was found - those
 * screens keep opening the vanilla way.
 */
@Mixin(AbstractMountInventoryScreen.class)
public abstract class AbstractMountInventoryScreenMixin<T extends AbstractMountInventoryMenu>
        extends AbstractContainerScreen<T>
        implements AbstractContainerScreenExtension {

    @Unique
    private Identifier visorEssentials$VrTexture;

    public AbstractMountInventoryScreenMixin(T menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    public void visorEssentials$onInit(AbstractMountInventoryMenu menu,
                                       Inventory playerInventory,
                                       Component title,
                                       int inventoryColumns,
                                       LivingEntity mount,
                                       CallbackInfo ci) {
        if (((Object) this) instanceof HorseInventoryScreen) {
            visorEssentials$VrTexture = McVersionUtils.newResourceLoc(
                    VisorEssentials.MOD_ID,
                    "textures/gui/container/horse.png"
            );
        }
    }

    @Override
    public void visorEssentials$preInit() {
        imageWidth = 176;
        imageHeight = 88;
    }

    // PORT-26.1: render -> extractRenderState (the GUI pass became render-state extraction).
    // This class still declares it, so the hook keeps its original home.
    @Inject(method = "extractRenderState", at = @At("TAIL"))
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
        return visorEssentials$VrTexture != null;
    }
}
