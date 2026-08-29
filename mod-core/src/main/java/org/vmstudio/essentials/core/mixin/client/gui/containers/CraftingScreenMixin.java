package org.vmstudio.essentials.core.mixin.client.gui.containers;

import org.vmstudio.essentials.core.client.extensions.AbstractContainerScreenExtension;
import org.vmstudio.essentials.core.common.VisorEssentials;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenPosition;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.CraftingMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.vmstudio.visor.api.compatibility.mcversion.McVersionUtils;

import java.util.function.Function;

@Mixin(CraftingScreen.class)
public abstract class CraftingScreenMixin
        extends AbstractContainerScreen<CraftingMenu>
        implements AbstractContainerScreenExtension {

    @Unique
    private ResourceLocation visorEssentials$VrTexture = McVersionUtils.newResourceLoc(
            VisorEssentials.MOD_ID,
            "textures/gui/container/crafting_table.png"
            );



    public CraftingScreenMixin(CraftingMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    public void visorEssentials$preInit() {
        imageWidth = 176;
        imageHeight = 86;
    }


    @Redirect(method = "renderBg", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Ljava/util/function/Function;Lnet/minecraft/resources/ResourceLocation;IIFFIIII)V"))
    private void visorEssentials$background(GuiGraphics instance, Function<ResourceLocation, RenderType> renderTypeGetter, ResourceLocation atlasLocation, int x, int y, float uOffset, float vOffset, int uWidth, int vHeight, int textureWidth, int textureHeight){
        instance.blit(
                renderTypeGetter,
                visorEssentials$isVRContainer() ? visorEssentials$VrTexture : atlasLocation,
                x, y, uOffset, vOffset, uWidth, vHeight, textureWidth, textureHeight
        );
    }

    /**
     * Since 1.21.2 the recipe book button is placed by {@code AbstractRecipeBookScreen} from this
     * hook, so the VR placement is a return value instead of a rebuilt widget.
     */
    @Inject(method = "getRecipeBookButtonPosition", at = @At("HEAD"), cancellable = true)
    private void visorEssentials$recipeBookButton(CallbackInfoReturnable<ScreenPosition> cir){
        if(visorEssentials$isVRContainer()){
            cir.setReturnValue(new ScreenPosition(this.leftPos + 5, this.topPos + 35));
        }
    }

    @Override
    public boolean visorEssentials$supportsVRContainer() {
        return true;
    }

}
