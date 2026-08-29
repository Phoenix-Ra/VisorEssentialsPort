package org.vmstudio.essentials.core.mixin.client.gui.containers;

import org.vmstudio.essentials.core.client.EssentialsClientSettings;
import org.vmstudio.essentials.core.client.gui.VRSlotRenderContext;
import org.vmstudio.visor.api.VisorAPI;
import org.vmstudio.visor.api.client.gui.overlays.framework.screen.VROverlayScreenInScreen;
import org.vmstudio.visor.api.client.gui.overlays.framework.template.VROverlayTemplateScreenInScreen;
import org.vmstudio.essentials.core.client.gui.ContainerSlot;
import org.vmstudio.essentials.core.client.extensions.AbstractContainerScreenExtension;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.*;

import static org.vmstudio.essentials.core.client.AddonEntryClient.MC;


@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin <T extends AbstractContainerMenu>
        extends Screen
        implements MenuAccess<T>, AbstractContainerScreenExtension {
    @Shadow @Final protected T menu;

    @Unique
    private List<ContainerSlot> visorEssentials$vrSlots;
    @Unique
    private LinkedHashMap<Slot, ContainerSlot> visorEssentials$vrSlotsMap;
    @Unique
    private boolean visorEssentials$isVrContainer;

    @Unique
    private int visorEssentials$edgeX = -1;
    @Unique
    private int visorEssentials$edgeY = -1;
    @Unique
    private int visorEssentials$edgeWidth = -1;
    @Unique
    private int visorEssentials$edgeHeight = -1;

    protected AbstractContainerScreenMixin(Component title) {
        super(title);
    }

    // 1.21.6 split render() into renderContents/renderCarriedItem/renderSnapbackItem; the carried
    // stack's "is there anything to draw" guard is still the second isEmpty() of its method
    @Redirect(
            method = "renderCarriedItem",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;isEmpty()Z", ordinal = 1)
    )
    private boolean visorEssentials$noDraggingItem(ItemStack instance) {
        if(!EssentialsClientSettings.getBetterInventory().isEnabled()){
            return instance.isEmpty();
        }
        if(VisorAPI.clientState().stateMode().isNotActive()){
            return instance.isEmpty();
        }
        var focused = VisorAPI.client().getGuiManager().getCursorHandler()
                .getFocusedOverlay();
        if(focused != null
                && focused.getId().equals("game_screen")){
            if(MC.screen == this){
                return instance.isEmpty();
            }
        }
        if(focused instanceof VROverlayScreenInScreen<?> screenInScreen){
            if(screenInScreen.getScreen() == this){
                return instance.isEmpty();
            }
        }
        if(focused instanceof VROverlayTemplateScreenInScreen<?> screenInScreen){
            if(screenInScreen.getScreen() == this){
                return instance.isEmpty();
            }
        }
        return true;
    }

    @Inject(method = "<init>", at  = @At("TAIL"))
    public void visorEssentials$onInit(AbstractContainerMenu menu, Inventory playerInventory, Component title, CallbackInfo ci){
        visorEssentials$vrSlots = new ArrayList<>();
        visorEssentials$vrSlotsMap = new LinkedHashMap<>();

        visorEssentials$fillVRSlots(
                visorEssentials$vrSlots
        );
        for(var entry : visorEssentials$vrSlots){
            visorEssentials$vrSlotsMap.put(
                    entry.parent(), entry
            );
        }
    }

    @Unique
    private ContainerSlot visorEssentials$vrSlot(Slot slot){
        if(!visorEssentials$hasVRSlots()){
            return null;
        }
        return visorEssentials$vrSlotsMap.get(slot);
    }
    @Unique
    private boolean visorEssentials$hasVRSlots(){
        return visorEssentials$isVrContainer
                && visorEssentials$vrSlots != null
                && visorEssentials$vrSlotsMap != null;
    }
    @Inject(method = "init", at = @At("HEAD"))
    private void onInit(CallbackInfo ci){
        if(visorEssentials$isVrContainer) {
            visorEssentials$preInit();
        }
    }

    /**
     * Since 1.21.2 the ghost recipe is drawn by {@code GhostSlots} from the slots' own
     * coordinates, so it has to be told which screen owns the slots it is about to paint.
     * <p>
     * This sits on {@code renderContents} rather than {@code render}: 1.21.6 split the slot pass
     * out of {@code render}, and {@code AbstractRecipeBookScreen} - the crafting table, the three
     * furnaces - overrides {@code render} to call {@code super.renderContents} directly, so
     * {@code AbstractContainerScreen#render} never runs for exactly the screens that have a ghost
     * recipe to draw. {@code renderContents} is on both paths and still encloses the whole slot
     * pass, which is the only thing that reads this.
     */
    @Inject(method = "renderContents", at = @At("HEAD"))
    private void visorEssentials$beginSlotRender(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci){
        VRSlotRenderContext.begin(this);
    }

    @Inject(method = "renderContents", at = @At("RETURN"))
    private void visorEssentials$endSlotRender(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci){
        VRSlotRenderContext.end();
    }

    // GuiGraphics#drawString returns void since 1.21.6
    @Redirect(method = "renderLabels", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V",ordinal = 1))
    private void visorEssentials$noInventoryTitle(GuiGraphics instance, Font font, Component text, int x, int y, int color, boolean dropShadow){
        if(visorEssentials$isVrContainer){
            return;
        }
        instance.drawString(this.font, text, x, y, color, dropShadow);
    }

    // Since 1.21.2 the slot loops walk menu.slots with a for-each instead of an index,
    // and the render loop was split out into renderSlots/getHoveredSlot
    @Redirect(
            method = "renderSlots",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/core/NonNullList;iterator()Ljava/util/Iterator;")
    )
    private Iterator<Slot> visorEssentials$redirectSlots1(NonNullList<Slot> instance) {
        return visorEssentials$slotIterator(instance);
    }

    @Redirect(
            method = "getHoveredSlot",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/core/NonNullList;iterator()Ljava/util/Iterator;")
    )
    private Iterator<Slot> visorEssentials$redirectSlots2(NonNullList<Slot> instance) {
        return visorEssentials$slotIterator(instance);
    }

    @Redirect(
            method = "mouseReleased",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/core/NonNullList;iterator()Ljava/util/Iterator;")
    )
    private Iterator<Slot> visorEssentials$redirectSlots3(NonNullList<Slot> instance) {
        return visorEssentials$slotIterator(instance);
    }

    @Unique
    private Iterator<Slot> visorEssentials$slotIterator(NonNullList<Slot> instance){
        if(visorEssentials$hasVRSlots()){
            return visorEssentials$vrSlotsMap.keySet().iterator();
        }
        return instance.iterator();
    }


    /**
     * Where a snapped-back item flies to. Up to 1.21.4 the screen kept the target {@code Slot}
     * itself and read its coordinates while drawing, so this pair of redirects sat on
     * {@code render}; since 1.21.6 the destination is resolved to a {@code Vector2i} at the moment
     * the drag is released and only that point is stored, so the same substitution has to happen
     * here instead - otherwise the item animates back to the vanilla grid position.
     */
    @Redirect(method = "mouseReleased", at = @At(value = "FIELD", target = "Lnet/minecraft/world/inventory/Slot;x:I"))
    private int visorEssentials$redirectSlotPos1(Slot instance){
        var vrSlot = visorEssentials$vrSlot(instance);
        return vrSlot != null ? vrSlot.vrPosX() : instance.x;
    }
    @Redirect(method = "mouseReleased", at = @At(value = "FIELD", target = "Lnet/minecraft/world/inventory/Slot;y:I"))
    private int visorEssentials$redirectSlotPos2(Slot instance){
        var vrSlot = visorEssentials$vrSlot(instance);
        return vrSlot != null ? vrSlot.vrPosY() : instance.y;
    }


    /**
     * The slot is drawn shifted onto its VR position instead of rewriting the coordinates vanilla
     * reads out of it. NeoForge splits the item drawing out of {@code renderSlot} into its own
     * {@code renderSlotContents}, which reads {@code Slot#x}/{@code Slot#y} again - and those
     * fields are final since 1.21.2, so they cannot simply be moved. Offsetting the pose for the
     * whole call covers every read inside it, wherever the platform put them.
     */
    @Inject(method = "renderSlot", at = @At("HEAD"))
    private void visorEssentials$offsetSlotToVRPos(GuiGraphics guiGraphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci){
        guiGraphics.pose().pushMatrix();
        var vrSlot = visorEssentials$vrSlot(slot);
        if(vrSlot != null){
            guiGraphics.pose().translate(
                    (float) (vrSlot.vrPosX() - slot.x),
                    (float) (vrSlot.vrPosY() - slot.y)
            );
        }
    }

    // every exit, including the early return the quick-craft branch takes
    @Inject(method = "renderSlot", at = @At("RETURN"))
    private void visorEssentials$restoreSlotPos(GuiGraphics guiGraphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci){
        guiGraphics.pose().popMatrix();
    }


    @Redirect(method = "isHovering(Lnet/minecraft/world/inventory/Slot;DD)Z", at = @At(value = "FIELD", target = "Lnet/minecraft/world/inventory/Slot;x:I"))
    private int visorEssentials$redirectSlotPos5(Slot instance){
        var vrSlot = visorEssentials$vrSlot(instance);
        return vrSlot != null ? vrSlot.vrPosX() : instance.x;
    }
    @Redirect(method = "isHovering(Lnet/minecraft/world/inventory/Slot;DD)Z", at = @At(value = "FIELD", target = "Lnet/minecraft/world/inventory/Slot;y:I"))
    private int visorEssentials$redirectSlotPos6(Slot instance){
        var vrSlot = visorEssentials$vrSlot(instance);
        return vrSlot != null ? vrSlot.vrPosY() : instance.y;
    }

    // 1.21.2 moved the hover highlight out of render() into its own two passes
    @Redirect(method = "renderSlotHighlightBack", at = @At(value = "FIELD", target = "Lnet/minecraft/world/inventory/Slot;x:I"))
    private int visorEssentials$redirectSlotPos7(Slot instance){
        var vrSlot = visorEssentials$vrSlot(instance);
        return vrSlot != null ? vrSlot.vrPosX() : instance.x;
    }
    @Redirect(method = "renderSlotHighlightBack", at = @At(value = "FIELD", target = "Lnet/minecraft/world/inventory/Slot;y:I"))
    private int visorEssentials$redirectSlotPos8(Slot instance){
        var vrSlot = visorEssentials$vrSlot(instance);
        return vrSlot != null ? vrSlot.vrPosY() : instance.y;
    }

    @Redirect(method = "renderSlotHighlightFront", at = @At(value = "FIELD", target = "Lnet/minecraft/world/inventory/Slot;x:I"))
    private int visorEssentials$redirectSlotPos9(Slot instance){
        var vrSlot = visorEssentials$vrSlot(instance);
        return vrSlot != null ? vrSlot.vrPosX() : instance.x;
    }
    @Redirect(method = "renderSlotHighlightFront", at = @At(value = "FIELD", target = "Lnet/minecraft/world/inventory/Slot;y:I"))
    private int visorEssentials$redirectSlotPos10(Slot instance){
        var vrSlot = visorEssentials$vrSlot(instance);
        return vrSlot != null ? vrSlot.vrPosY() : instance.y;
    }


    @Override
    public void visorEssentials$fillVRSlots(
            @NotNull List<ContainerSlot> slots
    ) {
        slots.clear();
        for(Slot slot : menu.slots){
            if(!(slot.container instanceof Inventory)){
                slots.add(
                        new ContainerSlot(
                                slot,
                                slot.x, slot.y
                        )
                );
            }
        }
    }

    @Override
    public void visorEssentials$setVRContainer(boolean flag) {
        visorEssentials$isVrContainer = flag;
    }
    @Override
    public boolean visorEssentials$isVRContainer() {
        return visorEssentials$isVrContainer;
    }

    @Override
    public @NotNull List<ContainerSlot> visorEssentials$getVRSlots() {
        return visorEssentials$vrSlots == null ? List.of() : visorEssentials$vrSlots;
    }

    @Override
    public @Nullable ContainerSlot visorEssentials$getVRSlot(@NotNull Slot slot) {
        return visorEssentials$vrSlot(slot);
    }


    @Override
    public void visorEssentials$setEdgeX(int value) {
        visorEssentials$edgeX = value;
    }
    @Override
    public void visorEssentials$setEdgeY(int value) {
        visorEssentials$edgeY = value;
    }

    @Override
    public void visorEssentials$setEdgeWidth(int value) {
        visorEssentials$edgeWidth = value;
    }
    @Override
    public void visorEssentials$setEdgeHeight(int value) {
        visorEssentials$edgeHeight = value;
    }

    @Override
    public int visorEssentials$getEdgeX() {
        return visorEssentials$edgeX;
    }

    @Override
    public int visorEssentials$getEdgeY() {
        return visorEssentials$edgeY;
    }

    @Override
    public int visorEssentials$getEdgeWidth() {
        return visorEssentials$edgeWidth;
    }

    @Override
    public int visorEssentials$getEdgeHeight() {
        return visorEssentials$edgeHeight;
    }
}
