package org.vmstudio.essentials.core.client.render;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import me.phoenixra.atumvr.api.misc.color.AtumColorImmutable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.vmstudio.essentials.core.client.EssentialsClientSettings;
import org.vmstudio.visor.api.ModLoader;
import org.vmstudio.visor.api.VisorAPI;
import org.vmstudio.visor.api.client.events.render.RenderPipelineStageVREvent;
import org.vmstudio.visor.api.client.player.VRClientPlayer;
import org.vmstudio.visor.api.client.player.pose.PlayerPoseType;
import org.vmstudio.visor.api.client.render.RenderPipelineStage;
import org.vmstudio.visor.api.common.addon.VisorAddon;
import org.vmstudio.visor.api.common.eventbus.listener.VREventHandler;
import org.vmstudio.visor.api.common.eventbus.listener.VREventListener;
import org.vmstudio.visor.api.common.player.VRPose;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

// TODO: Add an icon to this display, such as eyes or a Visor logo
public class RemoteOverlayRenderHelper implements VREventListener {
    private static final String DISPLAY_TEXT = "OVERLAY";
    private static final AtumColorImmutable DISPLAY_COLOR =
            new AtumColorImmutable(40, 45, 60, 140);
    private static final AtumColorImmutable DISPLAY_TEXT_COLOR =
            new AtumColorImmutable(92, 100, 118, DISPLAY_COLOR.getAlphaInt());
    private static final float DISPLAY_WIDTH = 1.6f;
    private static final float DISPLAY_HEIGHT = 0.9f;
    private static final float DISPLAY_SIZE = 0.8f;
    private static final float DISPLAY_TEXT_SCALE = 0.01f;
    private static final float DISPLAY_TEXT_Z_OFFSET = 0.01f;

    /** Full-bright, as the old {@code drawInBatch} call passed. */
    private static final int FULL_BRIGHT = 15728880;

    /**
     * PORT-26.2: the label is one fixed ASCII word, and {@code submitText} takes a
     * {@link FormattedCharSequence} rather than a {@code String}, so it is built once here
     * instead of per frame.
     */
    private static final FormattedCharSequence DISPLAY_TEXT_SEQUENCE =
            FormattedCharSequence.forward(DISPLAY_TEXT, Style.EMPTY);

    public RemoteOverlayRenderHelper(@NotNull VisorAddon owner) {
        VisorAPI.eventBus().registerListener(owner, this);
        ModLoader.get().addToRenderPipeline(
                RenderPipelineStage.AFTER_TRANSLUCENT,
                this::renderWorld
        );
    }

    private static void render(@NotNull PoseStack poseStack,
                               @NotNull Vec3 cameraPos,
                               float partialTicks) {
        if (!EssentialsClientSettings.getOverlayFocusVisualizer().isEnabled()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            return;
        }

        List<OverlayRenderData> overlays = new ArrayList<>();

        for (Player player : minecraft.level.players()) {
            if (player == minecraft.player) {
                continue;
            }
            if (!player.isAlive() || player.isSleeping() || player.isInvisible()) {
                continue;
            }

            VRClientPlayer vrPlayer = VisorAPI.client().getVRPlayer(player.getUUID());
            if (vrPlayer == null || !vrPlayer.isOverlayFocused()) {
                continue;
            }

            VRPose hmdPose = vrPlayer.getPoseData(PlayerPoseType.RENDER).getHmd();
            RotationAngles rotationAngles = getOverlayRotation(player, hmdPose, partialTicks);
            Vector3f position = getIndicatorPosition(hmdPose, rotationAngles);
            double dx = position.x - cameraPos.x;
            double dy = position.y - cameraPos.y;
            double dz = position.z - cameraPos.z;
            overlays.add(new OverlayRenderData(
                    position,
                    rotationAngles,
                    isCameraBehindOverlay(position, rotationAngles, cameraPos),
                    dx * dx + dy * dy + dz * dz
            ));
        }

        if (overlays.isEmpty()) {
            return;
        }

        overlays.sort(Comparator.comparingDouble(OverlayRenderData::distanceToCameraSq).reversed());

        for (OverlayRenderData overlay : overlays) {
            poseStack.pushPose();
            poseStack.translate(
                    overlay.position().x - cameraPos.x,
                    overlay.position().y - cameraPos.y,
                    overlay.position().z - cameraPos.z
            );
            poseStack.mulPose(Axis.YP.rotationDegrees(-overlay.rotationAngles().yaw()));
            poseStack.mulPose(Axis.XP.rotationDegrees(overlay.rotationAngles().pitch()));
            renderPlaceholderQuad(
                    poseStack.last().pose(),
                    DISPLAY_COLOR,
                    DISPLAY_WIDTH,
                    DISPLAY_HEIGHT,
                    DISPLAY_SIZE
            );
            renderPlaceholderText(poseStack, minecraft.font, overlay.cameraBehind());
            poseStack.popPose();
        }
    }

    private static @NotNull Vector3f getIndicatorPosition(@NotNull VRPose hmdPose,
                                                          @NotNull RotationAngles rotationAngles) {
        Vec3 forward = Vec3.directionFromRotation(rotationAngles.pitch(), rotationAngles.yaw()).scale(0.45F);
        return new Vector3f(
                hmdPose.getPosition().x() + (float) forward.x,
                hmdPose.getPosition().y() + (float) forward.y,
                hmdPose.getPosition().z() + (float) forward.z
        );
    }

    /**
     * PORT-26.2: {@code MultiBufferSource} was deleted, taking {@code Font.drawInBatch} and
     * {@code Font.GlyphVisitor.forMultiBufferSource} with it - there is no immediate-mode text
     * door left. Text in the world is submit/extract geometry now: the string goes to a
     * {@code SubmitNodeCollector} as a {@code TextFeatureRenderer.Submit} node, and a dispatcher
     * turns the collected nodes into draws.
     * <p>
     * The arguments carry over one for one; only their order and the carrier change. The old
     * call passed the pose as a {@code Matrix4fc} and the light and background colour as the last
     * two arguments, {@code submitText} takes the whole {@link PoseStack} and reorders them to
     * {@code (light, colour, background, outline)}. Background stays 0 (transparent) and outline
     * is 0, which is what {@code drawInBatch} had no parameter for at all.
     * <p>
     * {@link EssentialsFeatureRenderer#drain()} takes the place of {@code endBatch()}: both mean
     * "put what I just queued on the screen now", and both are needed here because the pose is
     * about to be popped.
     */
    private static void renderPlaceholderText(@NotNull PoseStack poseStack,
                                              @NotNull Font font,
                                              boolean backSide) {
        float textWidth = font.width(DISPLAY_TEXT);
        float textX = -textWidth / 2.0F;
        float textY = -font.lineHeight / 2.0F;

        poseStack.pushPose();
        poseStack.translate(0.0F, 0.0F, backSide ? -DISPLAY_TEXT_Z_OFFSET : DISPLAY_TEXT_Z_OFFSET);
        if (backSide) {
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        }
        poseStack.scale(DISPLAY_TEXT_SCALE, -DISPLAY_TEXT_SCALE, DISPLAY_TEXT_SCALE);
        EssentialsFeatureRenderer.collector().submitText(
                poseStack,
                textX,
                textY,
                DISPLAY_TEXT_SEQUENCE,
                false,
                Font.DisplayMode.NORMAL,
                FULL_BRIGHT,
                DISPLAY_TEXT_COLOR.asInt(),
                0,
                0
        );
        EssentialsFeatureRenderer.drain();
        poseStack.popPose();
    }

    @VREventHandler
    public void onRenderPipelineStage(@NotNull RenderPipelineStageVREvent event) {
        if (event.getStage() != RenderPipelineStage.AFTER_TRANSLUCENT
                || VisorAPI.clientState().stateMode().isNotActive()) {
            return;
        }

        VRPose cameraPose = VisorAPI.client()
                .getVRLocalPlayer()
                .getPoseData(PlayerPoseType.RENDER)
                .getCameraPose(event.getRenderPass());
        render(
                event.getPoseStack(),
                new Vec3(
                        cameraPose.getPosition().x(),
                        cameraPose.getPosition().y(),
                        cameraPose.getPosition().z()
                ),
                event.getPartialTicks()
        );
    }

    private static @NotNull RotationAngles getOverlayRotation(@NotNull Player player,
                                                              @NotNull VRPose hmdPose,
                                                              float partialTicks) {
        Vector3fc direction = hmdPose.getDirection();
        float horizontalLength = Mth.sqrt(direction.x() * direction.x() + direction.z() * direction.z());

        if (horizontalLength < 1.0E-4F) {
            float bodyYaw = Mth.rotLerp(partialTicks, player.yBodyRotO, player.yBodyRot);
            return new RotationAngles(bodyYaw, 0.0F);
        }

        float yaw = (float) Math.toDegrees(Mth.atan2(-direction.x(), direction.z()));
        float pitch = (float) Math.toDegrees(Mth.atan2(-direction.y(), horizontalLength));
        return new RotationAngles(yaw, pitch);
    }

    private static boolean isCameraBehindOverlay(@NotNull Vector3f position,
                                                 @NotNull RotationAngles rotationAngles,
                                                 @NotNull Vec3 cameraPos) {
        Vec3 normal = Vec3.directionFromRotation(rotationAngles.pitch(), rotationAngles.yaw());
        double toCameraX = cameraPos.x - position.x;
        double toCameraY = cameraPos.y - position.y;
        double toCameraZ = cameraPos.z - position.z;
        return toCameraX * normal.x + toCameraY * normal.y + toCameraZ * normal.z < 0.0D;
    }

    private static void renderPlaceholderQuad(@NotNull Matrix4f poseMatrix,
                                              @NotNull AtumColorImmutable color,
                                              float displayWidth,
                                              float displayHeight,
                                              float size) {
        float aspect = displayHeight / displayWidth;
        float halfSize = size * 0.5f;
        float halfHeight = halfSize * aspect;
        float r = color.getRed();
        float g = color.getGreen();
        float b = color.getBlue();
        float a = color.getAlpha();

        // PORT-26.2: Tesselator is gone and VertexFormat.Mode became PrimitiveTopology;
        // EssentialsTesselator restores the shared scratch buffer Tesselator used to own.
        BufferBuilder bufferBuilder = EssentialsTesselator.begin(
                PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_COLOR
        );
        bufferBuilder.addVertex(poseMatrix, -halfSize, -halfHeight, 0f).setColor(r, g, b, a);
        bufferBuilder.addVertex(poseMatrix, halfSize, -halfHeight, 0f).setColor(r, g, b, a);
        bufferBuilder.addVertex(poseMatrix, halfSize, halfHeight, 0f).setColor(r, g, b, a);
        bufferBuilder.addVertex(poseMatrix, -halfSize, halfHeight, 0f).setColor(r, g, b, a);
        // blend, depth test, colour mask and cull all live on the pipeline this type is built on
        // PORT-26.2: RenderType.draw(MeshData) is gone - a finished mesh goes through a
        // StagedVertexBuffer now. EssentialsMeshDrawer is that one call, and closes the mesh.
        EssentialsMeshDrawer.draw(
                EssentialsPipelines.OVERLAY_MARKER_TYPE,
                bufferBuilder.buildOrThrow()
        );
    }

    private void renderWorld(@NotNull PoseStack poseStack, float partialTicks) {
        if (VisorAPI.clientState().stateMode().isActive()) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        // PORT-26.2: GameRenderer.getMainCamera() was renamed to mainCamera().
        if (minecraft.gameRenderer.mainCamera() == null) {
            return;
        }

        render(poseStack, minecraft.gameRenderer.mainCamera().position(), partialTicks);
    }

    private record RotationAngles(float yaw, float pitch) {}

    private record OverlayRenderData(@NotNull Vector3f position,
                                     @NotNull RotationAngles rotationAngles,
                                     boolean cameraBehind,
                                     double distanceToCameraSq) {
    }
}

