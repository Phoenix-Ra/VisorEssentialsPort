package org.vmstudio.essentials.core.client.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.vmstudio.visor.api.compatibility.mcversion.McVersionUtils;

import java.util.function.Function;

/**
 * The pipelines VisorEssentials draws its own world geometry with.
 * <p>
 * Up to 1.21.4 both of these draws were "pick a {@code CoreShaders} program, poke blend, depth and
 * colour-mask state onto {@code GlStateManager}, hand a buffer to {@code BufferUploader}". None of
 * that exists any more: the program, the vertex format, the blend function, the depth test, the
 * colour mask and the cull flag are all baked into an immutable {@link RenderPipeline} that a
 * render pass applies when it binds it. The same draw becomes "pick the pipeline that already has
 * the state you wanted", which is what these two are.
 * <p>
 * Both reuse GLSL vanilla still ships ({@code core/position_color}, {@code core/position_tex_color})
 * - only the {@code CoreShaders} Java registry was deleted, not the shaders themselves - so no
 * shader assets are bundled with the addon.
 * <p>
 * Pipelines are static data: they compile lazily inside the device on first use and survive
 * resource reloads. A {@link RenderType} binds its texture by {@link Identifier} up front, so the
 * textured one is memoized per texture rather than rebuilt for every frame's draw.
 */
public final class EssentialsPipelines {

    private EssentialsPipelines() {
        throw new UnsupportedOperationException("This is an utility class and cannot be instantiated");
    }

    /**
     * {@code blendFuncSeparate(ONE_MINUS_DST_COLOR, ONE_MINUS_SRC_COLOR, ONE, ZERO)} - the
     * inverting blend that keeps the aim crosshair readable against any backdrop. Vanilla's
     * {@link BlendFunction#INVERT} is a different function and is not a substitute.
     */
    private static final BlendFunction CROSSHAIR_INVERT = new BlendFunction(
            SourceFactor.ONE_MINUS_DST_COLOR, DestFactor.ONE_MINUS_SRC_COLOR,
            SourceFactor.ONE, DestFactor.ZERO);

    /**
     * {@code blendFuncSeparate(SRC_ALPHA, ONE_MINUS_SRC_ALPHA, ONE_MINUS_DST_ALPHA, ONE)}.
     * <p>
     * Differs from {@link BlendFunction#TRANSLUCENT} only in the alpha channel, which matters
     * here: the marker is drawn into the eye target the mixed-reality compositor reads the alpha
     * of. The colour-mask half of that intent lives on the pipeline itself.
     */
    private static final BlendFunction MARKER_IN_WORLD = new BlendFunction(
            SourceFactor.SRC_ALPHA, DestFactor.ONE_MINUS_SRC_ALPHA,
            SourceFactor.ONE_MINUS_DST_ALPHA, DestFactor.ONE);

    /*
     * Every pipeline built from a bare RenderPipeline.builder() has to declare DynamicTransforms
     * itself. Vanilla declares it once on a base snippet that all of RenderPipelines inherits,
     * which is why no vanilla pipeline repeats it - and why one built from scratch inherits
     * nothing. Any uniform block the linked program declares and the pipeline does not is left
     * unbound, and the shader then reads ModelViewMat and ColorModulator out of whatever the
     * previous draw left at that binding point.
     */

    /**
     * The bow aim crosshair: always visible, writes no depth, both faces, inverting blend.
     * <p>
     * 1.21.4 expressed "always visible" as {@code depthFunc(GL_ALWAYS)} with {@code depthMask(false)}.
     * {@code NO_DEPTH_TEST} is the same thing - it disables the test, under which GL writes no
     * depth either - so unlike a draw that also wanted the write, this one maps onto a single
     * pipeline.
     */
    public static final RenderPipeline BOW_CROSSHAIR = RenderPipeline.builder()
            .withLocation(essentials("pipeline/bow_crosshair"))
            .withVertexShader("core/position_tex_color")
            .withFragmentShader("core/position_tex_color")
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withSampler("Sampler0")
            .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS)
            .withBlend(CROSSHAIR_INVERT)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build();

    /**
     * The remote-player overlay marker: an untextured quad that world geometry occludes but that
     * occludes nothing itself, drawn from both sides and leaving the target's alpha alone.
     */
    public static final RenderPipeline OVERLAY_MARKER = RenderPipeline.builder()
            .withLocation(essentials("pipeline/overlay_marker"))
            .withVertexShader("core/position_color")
            .withFragmentShader("core/position_color")
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS)
            .withBlend(MARKER_IN_WORLD)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            // colorMask(true, true, true, false) - the alpha channel is the compositor's
            .withColorWrite(true, false)
            .withCull(false)
            .build();


    // ==================== RENDER TYPES ====================

    private static final Function<Identifier, RenderType> BOW_CROSSHAIR_TYPE = Util.memoize(
            texture -> RenderType.create("visor_essentials_bow_crosshair",
                    RenderSetup.builder(BOW_CROSSHAIR)
                            .withTexture("Sampler0", texture)
                            .createRenderSetup()));

    public static final RenderType OVERLAY_MARKER_TYPE = RenderType.create(
            "visor_essentials_overlay_marker",
            RenderSetup.builder(OVERLAY_MARKER).createRenderSetup());

    public static RenderType bowCrosshair(Identifier texture) {
        return BOW_CROSSHAIR_TYPE.apply(texture);
    }

    private static Identifier essentials(String path) {
        return McVersionUtils.newResourceLoc("visor_essentials", path);
    }
}
