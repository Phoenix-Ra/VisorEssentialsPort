package org.vmstudio.essentials.core.client.gui.screens;

import org.vmstudio.visor.api.VisorAPI;
import org.vmstudio.essentials.core.client.gui.ContainerSlot;
import org.vmstudio.essentials.core.client.gui.overlays.VROverlayContainer;
import org.vmstudio.essentials.core.client.extensions.AbstractContainerScreenExtension;
import org.vmstudio.essentials.core.common.VisorEssentials;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.jetbrains.annotations.NotNull;
import org.joml.Quaternionf;
import org.joml.Vector3f;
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

    private final RecipeBookComponent recipeBookComponent = new VRRecipeBookComponent();
    private boolean recipeBookAvailable;

    private float xMouse;
    private float yMouse;

    private boolean buttonClicked;

    public VRInvScreen(AbstractContainerMenu menu,
                       Inventory inventory) {
        super(menu,  inventory, Component.literal(""));
        this.titleLabelX = 97;
        this.imageWidth = hasOffhandSlot() ? 278 : 258;
        this.imageHeight = IMAGE_HEIGHT;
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
        recipeBookAvailable = fullInventory
                && this.menu instanceof RecipeBookMenu<?, ?>;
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
                false,
                (RecipeBookMenu<?, ?>) this.menu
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

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        // [-- Modified: no narrow-screen mode - the book always fits below,
        // recipe book calls guarded by availability
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        if (recipeBookAvailable) {
            this.recipeBookComponent.render(guiGraphics, mouseX, mouseY, partialTick);
            this.recipeBookComponent.renderGhostRecipe(guiGraphics, this.leftPos, this.topPos, false, partialTick);
        }
        this.renderTooltip(guiGraphics, mouseX, mouseY);
        if (recipeBookAvailable) {
            this.recipeBookComponent.renderTooltip(guiGraphics, this.leftPos, this.topPos, mouseX, mouseY);
        }
        // --]

        this.xMouse = (float)mouseX;
        this.yMouse = (float)mouseY;
    }

    /**
     * Since 1.20.2 the screen background is painted from {@link net.minecraft.client.gui.screens.Screen#render},
     * and {@code AbstractContainerScreen} tints the whole canvas before drawing {@link #renderBg}.
     * Inside a VR overlay only the panel itself should be drawn, so the tint is skipped.
     */
    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.renderBg(guiGraphics, partialTick, mouseX, mouseY);
    }


    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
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
            renderEntityInInventoryFollowsMouse(
                    guiGraphics,
                    i + 26, j + 8, i + 75, j + 78,
                    30, 0.0625F,
                    this.xMouse, this.yMouse,
                    this.minecraft.player
            );
        }
        // --]
    }

    /**
     * Copy of {@link InventoryScreen#renderEntityInInventoryFollowsMouse} without the scissor box.
     * <p>
     * Vanilla clips the preview to the panel, but {@code GuiGraphics#enableScissor} derives the GL
     * scissor rectangle from the <i>main window</i> size and gui scale, while a VR overlay is drawn
     * into its own render target with its own size and projection. The rectangle would land outside
     * that target and clip the whole model away, so the entity is drawn unclipped instead - the
     * preview well is the only thing in that corner of the panel anyway.
     */
    private static void renderEntityInInventoryFollowsMouse(GuiGraphics guiGraphics,
                                                            int x1, int y1, int x2, int y2,
                                                            int scale, float yOffset,
                                                            float mouseX, float mouseY,
                                                            LivingEntity entity) {
        float centerX = (x1 + x2) / 2.0F;
        float centerY = (y1 + y2) / 2.0F;
        float yaw = (float) Math.atan((centerX - mouseX) / 40.0F);
        float pitch = (float) Math.atan((centerY - mouseY) / 40.0F);
        Quaternionf pose = new Quaternionf().rotateZ((float) Math.PI);
        Quaternionf cameraOrientation = new Quaternionf()
                .rotateX(pitch * 20.0F * ((float) Math.PI / 180F));
        pose.mul(cameraOrientation);

        float bodyRot = entity.yBodyRot;
        float yRot = entity.getYRot();
        float xRot = entity.getXRot();
        float headRotO = entity.yHeadRotO;
        float headRot = entity.yHeadRot;
        entity.yBodyRot = 180.0F + yaw * 20.0F;
        entity.setYRot(180.0F + yaw * 40.0F);
        entity.setXRot(-pitch * 20.0F);
        entity.yHeadRot = entity.getYRot();
        entity.yHeadRotO = entity.getYRot();

        float entityScale = entity.getScale();
        Vector3f translate = new Vector3f(
                0.0F,
                entity.getBbHeight() / 2.0F + yOffset * entityScale,
                0.0F
        );
        InventoryScreen.renderEntityInInventory(
                guiGraphics, centerX, centerY, scale / entityScale,
                translate, pose, cameraOrientation, entity
        );

        entity.yBodyRot = bodyRot;
        entity.setYRot(yRot);
        entity.setXRot(xRot);
        entity.yHeadRotO = headRotO;
        entity.yHeadRot = headRot;
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (recipeBookAvailable && this.recipeBookComponent.mouseClicked(mouseX, mouseY, button)) {
            this.setFocused(this.recipeBookComponent);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (this.buttonClicked) {
            this.buttonClicked = false;
            return true;
        } else {
            return super.mouseReleased(mouseX, mouseY, button);
        }
    }

    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop, int mouseButton) {
        boolean bl = mouseX < (double)guiLeft || mouseY < (double)guiTop || mouseX >= (double)(guiLeft + this.imageWidth) || mouseY >= (double)(guiTop + this.imageHeight);
        if (!recipeBookAvailable) {
            return bl;
        }
        return this.recipeBookComponent.hasClickedOutside(mouseX, mouseY, this.leftPos, this.topPos, this.imageWidth, this.imageHeight, mouseButton) && bl;
    }

    protected void slotClicked(Slot slot, int slotId, int mouseButton, ClickType type) {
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

    @Override
    public RecipeBookComponent getRecipeBookComponent() {
        return this.recipeBookComponent;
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

    /**
     * Vanilla component records the ghost recipe ("hint") positions
     * from raw Slot#x/y, which don't match the VR slot layout - remap them
     */
    private class VRRecipeBookComponent extends RecipeBookComponent {

        @Override
        public void setupGhostRecipe(RecipeHolder<?> recipe, List<Slot> slots) {
            if (!recipeBookAvailable) {
                return;
            }
            ItemStack resultStack = recipe.value().getResultItem(this.minecraft.level.registryAccess());
            this.ghostRecipe.setRecipe(recipe);
            addGhostIngredient(Ingredient.of(resultStack), slots.get(0));
            this.placeRecipe(this.menu.getGridWidth(), this.menu.getGridHeight(), this.menu.getResultSlotIndex(), recipe, recipe.value().getIngredients().iterator(), 0);
        }

        @Override
        public void addItemToSlot(Ingredient ingredient, int slotIndex, int maxAmount, int gridX, int gridY) {
            if (!ingredient.isEmpty()) {
                addGhostIngredient(ingredient, this.menu.slots.get(slotIndex));
            }
        }

        private void addGhostIngredient(Ingredient ingredient, Slot slot) {
            for (ContainerSlot vrSlot : visorEssentials$getVRSlots()) {
                if (vrSlot.parent() == slot) {
                    this.ghostRecipe.addIngredient(ingredient, vrSlot.vrPosX(), vrSlot.vrPosY());
                    return;
                }
            }
            this.ghostRecipe.addIngredient(ingredient, slot.x, slot.y);
        }
    }






}
