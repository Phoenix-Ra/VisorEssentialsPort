package org.vmstudio.essentials.core.mixin.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.vmstudio.essentials.core.client.EssentialsClientSettings;
import org.vmstudio.essentials.core.client.extensions.AbstractContainerScreenExtension;
import org.vmstudio.essentials.core.client.gui.overlays.VROverlayContainer;
import org.vmstudio.visor.api.VisorAPI;

/**
 * PORT-26.2: screen management moved off {@code Minecraft} onto {@code Gui}. The {@code screen}
 * field, {@code setScreen}, {@code setOverlay} and the screen-related keybinds all live here now,
 * and {@code Minecraft.setScreen} is gone outright - so the container-replacement hook that used
 * to sit in {@code MinecraftMixin} follows the method it injects into.
 * <p>
 * {@code Minecraft.setScreenAndShow} is not a substitute target: it force-renders a frame on the
 * spot and vanilla only uses it on teardown paths. {@code Gui.setScreen} is the drop-in successor,
 * and every vanilla caller - including {@code Minecraft.setScreenAndShow} itself - funnels through
 * it, so the hook sees exactly the screens it saw before.
 * <p>
 * Not to be confused with the HUD half of the old {@code Gui}, which became
 * {@code net.minecraft.client.gui.Hud}.
 */
@Mixin(Gui.class)
public abstract class GuiMixin {

    @Shadow
    @Final
    private Minecraft minecraft;

    /**
     * The screen currently on show. Read at {@code HEAD}, i.e. before {@code setScreen} overwrites
     * it, so this is still the outgoing screen - the same value the old {@code Minecraft.screen}
     * shadow held at this point.
     */
    @Shadow
    private Screen screen;

    /**
     * Replaces vanilla container screen with overlay
     *
     * @param screen s
     * @param info   s
     */
    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    public void visorEssentials$UseVRContainerScreen(Screen screen, CallbackInfo info) {
        if(!EssentialsClientSettings.getBetterInventory().isEnabled()) return;
        if(VisorAPI.clientState().stateMode().isNotActive()) return;
        // we need containers attached to entity or block,
        // otherwise display it vanilla way
        HitResult hitResult = this.minecraft.hitResult;
        if(hitResult == null
                || hitResult.getType() == HitResult.Type.MISS){
            return;
        }

        // if already have screen opened, don't use container overlay,
        // This approach helps with server GUIs support and just more stable
        if (this.screen != null) {
            return;
        }

        if (!(screen instanceof InventoryScreen)
                && !(screen instanceof CreativeModeInventoryScreen)
                && (screen instanceof AbstractContainerScreen<?> containerScreen)) {
            boolean supportsVR = ((AbstractContainerScreenExtension)containerScreen)
                    .visorEssentials$supportsVRContainer();
            if(!supportsVR){
                return;
            }
            info.cancel();


            var overlayContainer = VisorAPI.client().getGuiManager()
                    .getOverlayManager()
                    .getOverlay(
                            "container",
                            VROverlayContainer.class
                    );

            overlayContainer.openMenu(
                    containerScreen
            );
        }
    }
}
