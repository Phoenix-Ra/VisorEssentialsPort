package org.vmstudio.essentials.core.client.gui.screens;

import org.vmstudio.visor.api.VisorAPI;
import org.vmstudio.essentials.core.client.gui.ContainerSlot;
import org.vmstudio.essentials.core.client.gui.overlays.VROverlayContainer;
import org.vmstudio.essentials.core.client.extensions.AbstractContainerScreenExtension;
import org.vmstudio.essentials.core.common.VisorEssentials;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.recipebook.CraftingRecipeBookComponent;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.vmstudio.visor.api.client.gui.GuiTexture;
import org.vmstudio.visor.api.compatibility.mcversion.McVersionUtils;
import org.vmstudio.visor.api.server.VRServerSettings;

import java.util.List;


public class VRInvScreen extends VRInvEffectInvScreen implements AbstractContainerScreenExtension, RecipeUpdateListener {
    private GuiTexture IMAGE_FULL = new GuiTexture(
            McVersionUtils.newResourceLoc(VisorEssentials.MOD_ID,"textures/gui/inventory.png"),
            0,0,258,156
    );
    private GuiTexture IMAGE_FULL_WITH_OFFHAND = new GuiTexture(
            McVersionUtils.newResourceLoc(VisorEssentials.MOD_ID,"textures/gui/inventory_with_offhand.png"),
            0,0,278,156
    );
    private GuiTexture IMAGE_SIMPLIFIED = new GuiTexture(
            McVersionUtils.newResourceLoc(VisorEssentials.MOD_ID,"textures/gui/inventory_simplified.png"),
            0,0,258,156
    );

    public static final int IMAGE_HEIGHT = 156;
    public static final int RECIPE_BOOK_GAP = 2;
    // canvas tall enough to fit the recipe book below the centered inventory
    public static final int MIN_CANVAS_HEIGHT =
            IMAGE_HEIGHT + 2 * (RecipeBookComponent.IMAGE_HEIGHT + RECIPE_BOOK_GAP);

    /**
     * Since 1.21.2 the component is bound to its menu at construction time and is only defined for
     * crafting menus, so it stays null while the panel shows a container's menu instead.
     */
    @Nullable
    private final CraftingRecipeBookComponent recipeBookComponent;
    private boolean recipeBookAvailable;

    private float xMouse;
    private float yMouse;

    private boolean buttonClicked;

    public VRInvScreen(AbstractContainerMenu menu,
                       Inventory inventory) {
        // PORT-26.1: imageWidth/imageHeight are final now, so the panel size goes through the
        // AbstractContainerScreen(menu, inventory, title, width, height) overload 26.1 added
        // instead of being assigned afterwards. Both values were already constants of the screen.
        super(menu, inventory, Component.literal(""), hasOffhandSlot() ? 278 : 258, IMAGE_HEIGHT);
        this.recipeBookComponent = menu instanceof AbstractCraftingMenu craftingMenu
                ? new CraftingRecipeBookComponent(craftingMenu)
                : null;
        this.titleLabelX = 97;
        visorEssentials$setVRContainer(true);
    }

    private static boolean hasOffhandSlot() {
        return !VRServerSettings.isTwoHandedVR();
    }
    @Override
    public void visorEssentials$fillVRSlots(
            @NotNull List<ContainerSlot> slots
    ) {
        fullInventory = !VisorAPI.client().getGuiManager()
                .getOverlayManager().getOverlay(VROverlayContainer.ID).isEnabled();

        boolean hasOffhand = hasOffhandSlot();

        int xOffset = hasOffhand ? 20 : 0;

        slots.clear();
        for(Slot slot : menu.slots){
            int posX = 0;
            int posY = 0;
            if((slot.container instanceof CraftingContainer)
                    && fullInventory){
                // 2x2 grid layout
                int index = slot.getContainerSlot();
                int row = index / 2;
                int col = index % 2;
                posX = 181 + xOffset + col * 18;
                posY = 26 + row * 18;
                slots.add(new ContainerSlot(slot, posX,posY));
            }else if(slot.container instanceof Inventory){
                if(slot.getContainerSlot()<=8){
                    //hotbar
                    switch (slot.getContainerSlot()){
                        case 0 -> {
                            posX = 121 + xOffset;
                            posY = 38;
                        }
                        case 1 -> {
                            posX = 121 + xOffset;
                            posY = 11;
                        }
                        case 2 -> {
                            posX = 148 + xOffset;
                            posY = 11;
                        }
                        case 3 -> {
                            posX = 148 + xOffset;
                            posY = 38;
                        }
                        case 4 -> {
                            posX = 148 + xOffset;
                            posY = 65;
                        }
                        case 5 -> {
                            posX = 121 + xOffset;
                            posY = 65;
                        }
                        case 6 -> {
                            posX = 94 + xOffset;
                            posY = 65;
                        }
                        case 7 -> {
                            posX = 94 + xOffset;
                            posY = 38;
                        }
                        case 8 -> {
                            posX = 94 + xOffset;
                            posY = 11;
                        }
                    }

                }else if(slot.getContainerSlot()<=35) {
                    // 9x3 grid layout
                    int index = slot.getContainerSlot() - 9;
                    int row = index / 9;
                    int col = index % 9;
                    posX = 49 + xOffset + col * 18;
                    posY = 96 + row * 18;
                }else{
                    if(!fullInventory) continue;
                    if(slot.getContainerSlot() == 40){
                        if(!hasOffhand) continue;
                        // offhand slot
                        posX = 79;
                        posY = 62;
                    }else {
                        // equipment slots
                        int index = slot.getContainerSlot() - 36;
                        posX = 8;
                        posY = 62 + index * -18;
                    }
                }
                slots.add(new ContainerSlot(slot,posX,posY));
            }
            else if(fullInventory && slot instanceof ResultSlot){
                posX = 237 + xOffset;
                posY = 36;
                slots.add(new ContainerSlot(slot, posX,posY));
            }
        }
    }
    @Override
    protected void init() {
        super.init();
        // [-- Modified: creative-screen switch removed for VR,
        // recipe book only available while the crafting grid is shown
        recipeBookAvailable = fullInventory && this.recipeBookComponent != null;
        if (!recipeBookAvailable) {
            return;
        }
        // the component hardcodes the book position relative to the
        // dimensions given here: x = (w - 147) / 2 - 86, y = (h - 166) / 2.
        // Feed it virtual dimensions that anchor the book
        // centered below the inventory
        int bookLeft = (this.width - RecipeBookComponent.IMAGE_WIDTH) / 2;
        int bookTop = this.topPos + this.imageHeight + RECIPE_BOOK_GAP;
        this.recipeBookComponent.init(
                2 * (bookLeft + 86) + RecipeBookComponent.IMAGE_WIDTH,
                2 * bookTop + RecipeBookComponent.IMAGE_HEIGHT,
                this.minecraft,
                false
        );
        // button placed under the 2x2 crafting grid
        int xOffset = hasOffhandSlot() ? 20 : 0;
        this.addRenderableWidget(new ImageButton(this.leftPos + 188 + xOffset, this.topPos + 62, 20, 18, RecipeBookComponent.RECIPE_BUTTON_SPRITES, (button) -> {
            this.recipeBookComponent.toggleVisibility();
            this.buttonClicked = true;
        }));
        // --]
        this.addWidget(this.recipeBookComponent);
    }

    /**
     * Since 1.20.2 the initial focus is chosen from this hook instead of inside {@link #init()}
     */
    @Override
    protected void setInitialFocus() {
        if (recipeBookAvailable) {
            this.setInitialFocus(this.recipeBookComponent);
        }
    }

    @Override
    public void containerTick() {
        // [-- Modified: creative-screen switch removed for VR
        if (recipeBookAvailable) {
            this.recipeBookComponent.tick();
        }
        // --]
    }

    // PORT-26.1: render -> extractRenderState on Screen, and RecipeBookComponent renamed its
    // whole render* family to extract* with it.
    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        // [-- Modified: no narrow-screen mode - the book always fits below,
        // recipe book calls guarded by availability
        super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick);
        if (recipeBookAvailable) {
            // 1.21.6 batches GUI draws per stratum instead of painting them in submission order,
            // so "the book sits on top of the panel" has to be stated rather than implied by
            // drawing it last - vanilla's AbstractRecipeBookScreen opens a stratum here too.
            guiGraphics.nextStratum();
            this.recipeBookComponent.extractRenderState(guiGraphics, mouseX, mouseY, partialTick);
        }
        // PORT-26.1: the explicit this.renderTooltip(...) that stood here is gone.
        // AbstractContainerScreen#render used to be contents + carriedItem + snapbackItem only, so
        // the slot tooltip had to be asked for separately; extractRenderState added extractTooltip
        // as a fourth step, and super already ran it above. Tooltips are deferred to the end of the
        // frame (Screen#extractRenderStateWithTooltipAndSubtitles flushes them), so where in this
        // method it is queued does not change what is drawn - only that the book's own tooltip,
        // still queued after, keeps overriding the slot one exactly as before.
        if (recipeBookAvailable) {
            this.recipeBookComponent.extractTooltip(guiGraphics, mouseX, mouseY, this.hoveredSlot);
        }
        // --]

        this.xMouse = (float)mouseX;
        this.yMouse = (float)mouseY;
    }

    /**
     * Since 1.21.2 the ghost recipe is drawn as part of the slot pass, from the slots' own
     * coordinates - same place vanilla's {@code AbstractRecipeBookScreen} puts it, which is what
     * keeps it inside the VR slot layout.
     */
    @Override
    protected void extractSlots(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        super.extractSlots(guiGraphics, mouseX, mouseY);
        if (recipeBookAvailable) {
            // the 2x2 grid uses the small result slot, like the vanilla inventory screen
            this.recipeBookComponent.extractGhostRecipe(guiGraphics, false);
        }
    }

    /**
     * Only the panel itself is drawn, never the tint or the blur behind it - inside a VR overlay
     * there is no screen to darken.
     * <p>
     * Up to 1.21.11 that took two methods: {@code renderBackground} was overridden to drop
     * {@code Screen}'s tint and call {@code renderBg} directly, and {@code renderBg} painted the
     * panel. PORT-26.1: {@code renderBg} is gone and {@code AbstractContainerScreen} no longer
     * overrides the background at all - every screen now paints its panel from
     * {@code extractBackground} and reaches the tint through {@code super}. The two collapse into
     * this single override, which simply never calls {@code super}. Note the parameter order
     * changed with the merge: {@code (gui, partialTick, mouseX, mouseY)} -> {@code (gui, mouseX, mouseY, partialTick)}.
     */
    @Override
    public void extractBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        int i = this.leftPos;
        int j = this.topPos;

        // [-- Modified
        //guiGraphics.blit(INVENTORY_LOCATION, i, j, 0, 0, this.imageWidth, this.imageHeight);

        if(fullInventory){
            (hasOffhandSlot() ? IMAGE_FULL_WITH_OFFHAND : IMAGE_FULL).blit(guiGraphics, i, j);
        }else {
            IMAGE_SIMPLIFIED.blit(guiGraphics, i + imageWidth - IMAGE_SIMPLIFIED.getWidth(), j);
        }

        if(fullInventory) {
            // Up to 1.21.4 this went through a local copy of the vanilla helper, because that one
            // wrapped the model in enableScissor and the GL scissor rectangle was derived from the
            // main window's size and gui scale - inside a VR overlay's own render target it landed
            // outside and clipped the whole model away. 1.21.6 moved the model onto the queued
            // picture-in-picture path, which carries its own bounds and only scissors when a
            // scissor is actually pushed, so the vanilla helper is usable directly again.
            InventoryScreen.extractEntityInInventoryFollowsMouse(
                    guiGraphics,
                    i + 26, j + 8, i + 75, j + 78,
                    30, 0.0625F,
                    this.xMouse, this.yMouse,
                    this.minecraft.player
            );
        }
        // --]
    }

    // 1.21.6 folded the mouse coordinates, the button and its modifiers into MouseButtonEvent,
    // and dropped the button from hasClickedOutside on both the screen and the book
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (recipeBookAvailable && this.recipeBookComponent.mouseClicked(event, doubleClick)) {
            this.setFocused(this.recipeBookComponent);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (this.buttonClicked) {
            this.buttonClicked = false;
            return true;
        } else {
            return super.mouseReleased(event);
        }
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop) {
        boolean bl = mouseX < (double)guiLeft || mouseY < (double)guiTop || mouseX >= (double)(guiLeft + this.imageWidth) || mouseY >= (double)(guiTop + this.imageHeight);
        if (!recipeBookAvailable) {
            return bl;
        }
        return this.recipeBookComponent.hasClickedOutside(mouseX, mouseY, this.leftPos, this.topPos, this.imageWidth, this.imageHeight) && bl;
    }

    protected void slotClicked(Slot slot, int slotId, int mouseButton, ContainerInput type) {
        super.slotClicked(slot, slotId, mouseButton, type);
        if (recipeBookAvailable) {
            this.recipeBookComponent.slotClicked(slot);
        }
    }

    @Override
    public void recipesUpdated() {
        if (recipeBookAvailable) {
            this.recipeBookComponent.recipesUpdated();
        }
    }

    /**
     * Since 1.21.2 the ghost recipe reaches the screen as a {@link RecipeDisplay} instead of the
     * screen handing out its book component.
     */
    @Override
    public void fillGhostRecipe(RecipeDisplay recipeDisplay) {
        if (recipeBookAvailable) {
            this.recipeBookComponent.fillGhostRecipe(recipeDisplay);
        }
    }


    private boolean isRecipeBookOpen() {
        return recipeBookAvailable && this.recipeBookComponent.isVisible();
    }

    @Override
    public int visorEssentials$getEdgeX() {
        return fullInventory ? leftPos
                : leftPos + imageWidth - IMAGE_SIMPLIFIED.getWidth() + 40;
    }

    @Override
    public int visorEssentials$getEdgeY() {
        return topPos;
    }

    @Override
    public int visorEssentials$getEdgeWidth() {
        if(hasEffects){
            return fullInventory
                    ? imageWidth + 40 : IMAGE_SIMPLIFIED.getWidth() - 40;
        }else {
            return fullInventory
                    ? imageWidth : IMAGE_SIMPLIFIED.getWidth() - 80;
        }    }

    @Override
    public int visorEssentials$getEdgeHeight() {
        // extend the interactable area over the book below
        if (isRecipeBookOpen()) {
            return imageHeight + RECIPE_BOOK_GAP + RecipeBookComponent.IMAGE_HEIGHT;
        }
        return imageHeight;
    }
}
