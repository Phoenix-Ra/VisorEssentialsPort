package org.vmstudio.essentials.core.client.gui.screens;

import com.google.common.collect.Ordering;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ComponentRenderUtils;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Copy of the vanilla active-effect strip, which since 1.21.2 lives in
 * {@code EffectsInInventory} instead of {@code EffectRenderingInventoryScreen}.
 * It is kept as a screen base class so the strip can be shifted when the inventory panel is
 * drawn in its simplified form, and so the screen knows whether any effect is on show.
 * <p>
 * 1.21.11 reworked the strip itself: one width-adaptive background sprite (plus an ambient
 * variant) replaced the fixed large/small pair, the icon comes from {@link Hud#getMobEffectSprite}
 * now that {@code MobEffectTextureManager} is gone, the label is clipped instead of hidden, and
 * the tooltip is queued for the frame rather than drawn inline. This follows that rework so the
 * VR panel keeps looking like the vanilla one.
 */
public abstract class VRInvEffectInvScreen extends AbstractContainerScreen<AbstractContainerMenu> {

    private static final Identifier EFFECT_BACKGROUND_SPRITE =
            Identifier.withDefaultNamespace("container/inventory/effect_background");
    private static final Identifier EFFECT_BACKGROUND_AMBIENT_SPRITE =
            Identifier.withDefaultNamespace("container/inventory/effect_background_ambient");

    private static final int ICON_SIZE = 18;
    private static final int SPACING = 7;
    private static final int TEXT_X_OFFSET = 32;
    private static final int SPRITE_SQUARE_SIZE = 32;

    @Setter
    @Getter
    protected boolean fullInventory;
    protected boolean hasEffects;

    public VRInvEffectInvScreen(AbstractContainerMenu menu,
                                Inventory inventory,
                                Component component) {
        super(menu, inventory, component);
    }

    /**
     * PORT-26.1: {@code imageWidth}/{@code imageHeight} became final, and 26.1 added the
     * {@code AbstractContainerScreen(menu, inventory, title, width, height)} overload for screens
     * that want a panel size other than the 176x166 default. Subclasses that know their size up
     * front pass it through here instead of assigning the fields after construction.
     */
    public VRInvEffectInvScreen(AbstractContainerMenu menu,
                                Inventory inventory,
                                Component component,
                                int imageWidth,
                                int imageHeight) {
        super(menu, inventory, component, imageWidth, imageHeight);
    }

    // PORT-26.1: render -> extractRenderState, and vanilla's own strip (EffectsInInventory)
    // renamed its helpers render* -> extract* in the same pass; this copy follows it.
    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick);
        this.extractEffects(guiGraphics, mouseX, mouseY);
    }

    private void extractEffects(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        int startPos = this.leftPos + this.imageWidth + 2;
        // [-- Modified
        startPos += fullInventory ? 0 : 36;
        // --]
        int available = this.width - startPos;
        Collection<MobEffectInstance> collection = this.minecraft.player.getActiveEffects();
        if (collection.isEmpty() || available < SPRITE_SQUARE_SIZE) {
            // [-- Modified
            hasEffects = false;
            // --]
            return;
        }
        // [-- Modified
        hasEffects = true;
        // --]
        int maxWidth = available >= 120 ? available - SPACING : SPRITE_SQUARE_SIZE;
        int rowHeight = 33;
        if (collection.size() > 5) {
            rowHeight = 132 / (collection.size() - 1);
        }
        this.extractEffects(guiGraphics, collection, startPos, rowHeight, mouseX, mouseY, maxWidth);
    }


    //---Nothing modified below
    private void extractEffects(GuiGraphicsExtractor guiGraphics,
                               Collection<MobEffectInstance> effects,
                               int x, int y,
                               int mouseX, int mouseY,
                               int minWidth) {
        Iterable<MobEffectInstance> iterable = Ordering.natural().<MobEffectInstance>sortedCopy(effects);
        int i = this.topPos;
        Font font = this.getFont();

        for (MobEffectInstance mobEffectInstance : iterable) {
            boolean ambient = mobEffectInstance.isAmbient();
            Component name = this.getEffectName(mobEffectInstance);
            Component duration = MobEffectUtil.formatDuration(mobEffectInstance, 1.0F, this.tickrate());
            int width = this.extractBackground(guiGraphics, font, name, duration, x, i, ambient, minWidth);
            this.extractText(guiGraphics, name, duration, font, x, i, width, y, mouseX, mouseY);
            guiGraphics.blitSprite(
                    RenderPipelines.GUI_TEXTURED,
                    // PORT-26.2: the HUD was split off Gui into its own Hud class - Gui is the
                    // screen/overlay manager now - and this static came along with the HUD half.
                    Hud.getMobEffectSprite(mobEffectInstance.getEffect()),
                    x + SPACING, i + SPACING, ICON_SIZE, ICON_SIZE
            );
            i += y;
        }
    }

    private int extractBackground(GuiGraphicsExtractor guiGraphics, Font font,
                                 Component text, Component duration,
                                 int x, int y, boolean ambient, int minWidth) {
        int textWidth = TEXT_X_OFFSET + font.width(text) + SPACING;
        int durationWidth = TEXT_X_OFFSET + font.width(duration) + SPACING;
        int width = Math.min(minWidth, Math.max(textWidth, durationWidth));
        guiGraphics.blitSprite(
                RenderPipelines.GUI_TEXTURED,
                ambient ? EFFECT_BACKGROUND_AMBIENT_SPRITE : EFFECT_BACKGROUND_SPRITE,
                x, y, width, SPRITE_SQUARE_SIZE
        );
        return width;
    }

    private void extractText(GuiGraphicsExtractor guiGraphics, Component effect, Component name, Font font,
                            int x, int y, int width, int height, int mouseX, int mouseY) {
        int textX = x + TEXT_X_OFFSET;
        int textY = y + SPACING;
        int textWidth = width - TEXT_X_OFFSET - SPACING;
        boolean clipped;
        if (textWidth > 0) {
            boolean overflows = font.width(effect) > textWidth;
            FormattedCharSequence label = overflows
                    ? ComponentRenderUtils.clipText(effect, font, textWidth)
                    : effect.getVisualOrderText();
            guiGraphics.text(font, label, textX, textY, -1);
            guiGraphics.text(font, name, textX, textY + 9, -8355712);
            clipped = overflows;
        } else {
            clipped = true;
        }

        if (clipped && mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height) {
            guiGraphics.setTooltipForNextFrame(font, List.of(effect, name), Optional.empty(), mouseX, mouseY);
        }
    }

    private Component getEffectName(MobEffectInstance effect) {
        MutableComponent mutableComponent = effect.getEffect().value().getDisplayName().copy();
        if (effect.getAmplifier() >= 1 && effect.getAmplifier() <= 9) {
            mutableComponent.append(CommonComponents.SPACE)
                    .append(Component.translatable("enchantment.level." + (effect.getAmplifier() + 1)));
        }

        return mutableComponent;
    }

    private float tickrate() {
        return this.minecraft.level.tickRateManager().tickrate();
    }


    public boolean canSeeEffects() {
        int i = this.leftPos + this.imageWidth + 2;
        int j = this.width - i;
        return j >= SPRITE_SQUARE_SIZE;
    }
}
