package org.vmstudio.essentials.core.mixin.client.gui.containers;

import org.vmstudio.essentials.core.client.extensions.AbstractContainerScreenExtension;
import org.vmstudio.essentials.core.common.VisorEssentials;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenPosition;
import net.minecraft.client.gui.screens.inventory.*;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.vmstudio.visor.api.compatibility.mcversion.McVersionUtils;

import java.util.List;
import java.util.function.Function;

@Mixin(AbstractFurnaceScreen.class)
public abstract class AbstractFurnaceScreenMixin <T extends AbstractFurnaceMenu>
        extends AbstractContainerScreen<T>
        implements AbstractContainerScreenExtension {

    @Unique
    private ResourceLocation visorEssentials$VrTexture;

    public AbstractFurnaceScreenMixin(T menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    // 1.21.2 moved the recipe book into AbstractRecipeBookScreen, so the constructor now also
    // takes the book's filter name and tabs
    @Inject(method = "<init>", at = @At("TAIL"))
    public void visorEssentials$onInit(AbstractFurnaceMenu menu,
                                       Inventory playerInventory,
                                       Component title,
                                       Component recipeFilterName,
                                       ResourceLocation texture,
                                       ResourceLocation litProgressSprite,
                                       ResourceLocation burnProgressSprite,
                                       List<RecipeBookComponent.TabInfo> tabInfos,
                                       CallbackInfo ci) {
        if(((Object)this) instanceof BlastFurnaceScreen) {
            visorEssentials$VrTexture = McVersionUtils.newResourceLoc(
                    VisorEssentials.MOD_ID,
                    "textures/gui/container/blast_furnace.png"
            );
        } else if (((Object)this) instanceof SmokerScreen) {
            visorEssentials$VrTexture = McVersionUtils.newResourceLoc(
                    VisorEssentials.MOD_ID,
                    "textures/gui/container/smoker.png"
            );
        } else if(((Object)this) instanceof FurnaceScreen){
            visorEssentials$VrTexture = McVersionUtils.newResourceLoc(
                    VisorEssentials.MOD_ID,
                    "textures/gui/container/furnace.png"
            );
        }
    }

    @Override
    public void visorEssentials$preInit() {
        imageWidth = 176;
        imageHeight = 86;
    }


    @Redirect(method = "renderBg", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Ljava/util/function/Function;Lnet/minecraft/resources/ResourceLocation;IIFFIIII)V", ordinal = 0))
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
            cir.setReturnValue(new ScreenPosition(this.leftPos + 20, this.topPos + 35));
        }
    }

    @Override
    public boolean visorEssentials$supportsVRContainer() {
        return visorEssentials$VrTexture != null;
    }
}
