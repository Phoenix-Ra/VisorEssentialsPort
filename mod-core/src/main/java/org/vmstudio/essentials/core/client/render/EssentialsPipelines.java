package org.vmstudio.essentials.core.client.render;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.BlendFactor;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.vmstudio.visor.api.compatibility.mcversion.McVersionUtils;

import java.util.Optional;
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
     * inverting blend that keeps the aim crosshair readable against any backdrop.
     * <p>
     * PORT-26.2: {@code SourceFactor} and {@code DestFactor} were merged into the single
     * {@link BlendFactor} enum; the four-factor constructor is otherwise unchanged. The constant
     * is kept spelled out rather than switched to {@link BlendFunction#INVERT}, which currently
     * happens to hold these same four factors: the intent here is this specific separate-alpha
     * function, and inheriting whatever vanilla decides INVERT should mean would change the draw
     * silently.
     */
    private static final BlendFunction CROSSHAIR_INVERT = new BlendFunction(
            BlendFactor.ONE_MINUS_DST_COLOR, BlendFactor.ONE_MINUS_SRC_COLOR,
            BlendFactor.ONE, BlendFactor.ZERO);

    /**
     * {@code blendFuncSeparate(SRC_ALPHA, ONE_MINUS_SRC_ALPHA, ONE_MINUS_DST_ALPHA, ONE)}.
     * <p>
     * Differs from {@link BlendFunction#TRANSLUCENT} only in the alpha channel, which matters
     * here: the marker is drawn into the eye target the mixed-reality compositor reads the alpha
     * of. The colour-mask half of that intent lives on the pipeline itself.
     */
    private static final BlendFunction MARKER_IN_WORLD = new BlendFunction(
            BlendFactor.SRC_ALPHA, BlendFactor.ONE_MINUS_SRC_ALPHA,
            BlendFactor.ONE_MINUS_DST_ALPHA, BlendFactor.ONE);

    /*
     * Every pipeline built from a bare RenderPipeline.builder() has to declare its own bindings.
     * Vanilla declares them on snippets that all of RenderPipelines inherits, which is why no
     * vanilla pipeline repeats them - and why one built from scratch inherits nothing. Anything
     * the linked program declares and the pipeline does not is left unbound, and the shader then
     * reads its matrices out of whatever the previous draw left at that binding point.
     *
     * PORT-26.2: named uniform blocks and samplers were replaced by bind group layouts.
     * `withUniform("DynamicTransforms", UNIFORM_BUFFER)` and `withSampler("Sampler0")` become
     * `withBindGroupLayout(BindGroupLayouts.<X>)`. The two below mirror exactly what vanilla
     * declares for these same two core shaders in 26.2: GLOBALS + MATRICES_PROJECTION for
     * core/position_color (see RenderPipelines.SUNRISE_SUNSET), plus SAMPLER0 for
     * core/position_tex_color (see RenderPipelines.END_SKY).
     *
     * PORT-26.2: `withVertexFormat(format, VertexFormat.Mode)` also split in two -
     * `withVertexBinding(0, format)` and `withPrimitiveTopology(PrimitiveTopology)`.
     */

    /**
     * The bow aim crosshair: always visible, writes no depth, both faces, inverting blend.
     * <p>
     * 1.21.4 expressed "always visible" as {@code depthFunc(GL_ALWAYS)} with {@code depthMask(false)}.
     * 1.21.11 said it as {@code NO_DEPTH_TEST} - it disables the test, under which GL writes no
     * depth either - so unlike a draw that also wanted the write, this one maps onto a single
     * pipeline.
     * <p>
     * PORT-26.1: {@code DepthTestFunction} is gone and depth is one nullable {@link DepthStencilState}
     * ({@code CompareOp} + write flag + polygon offset). A <i>null</i> state is what
     * {@code NO_DEPTH_TEST} became: {@code GlCommandEncoder.applyPipelineState} answers it with
     * {@code _disableDepthTest()} plus {@code _depthMask(false)} - exactly the pair this draw
     * asked for - so the state is simply left unset. Note the default flipped: 1.21.11 defaulted
     * to {@code LEQUAL_DEPTH_TEST} with depth writes on, 26.1 defaults to no depth state at all.
     */
    public static final RenderPipeline BOW_CROSSHAIR = RenderPipeline.builder()
            .withLocation(essentials("pipeline/bow_crosshair"))
            .withVertexShader("core/position_tex_color")
            .withFragmentShader("core/position_tex_color")
            .withBindGroupLayout(BindGroupLayouts.GLOBALS)
            .withBindGroupLayout(BindGroupLayouts.MATRICES_PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            // PORT-26.1: withBlend + withColorWrite collapsed into one ColorTargetState. This
            // one wrote every channel (both flags defaulted to true), which is its WRITE_ALL default.
            .withColorTargetState(new ColorTargetState(CROSSHAIR_INVERT))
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
            .withBindGroupLayout(BindGroupLayouts.GLOBALS)
            .withBindGroupLayout(BindGroupLayouts.MATRICES_PROJECTION)
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            // PORT-26.1: blend and colour mask are one ColorTargetState now.
            // colorMask(true, true, true, false) - the alpha channel is the compositor's - is the
            // WRITE_COLOR mask (red|green|blue), which is what withColorWrite(true, false) meant.
            // PORT-26.2: the record gained a target format between the two. RGBA8_UNORM is what
            // both the one-argument constructor and ColorTargetState.DEFAULT use, so passing it
            // keeps the target exactly as it was.
            .withColorTargetState(new ColorTargetState(
                    Optional.of(MARKER_IN_WORLD), GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_COLOR))
            // PORT-26.1: LEQUAL_DEPTH_TEST + withDepthWrite(false). Unlike the crosshair this one
            // does test against the world, so it has to say so explicitly - 26.1 no longer
            // defaults to a depth test.
            // PORT-26.2: LESS_THAN_OR_EQUAL -> GREATER_THAN_OR_EQUAL. 26.2 moved to a reversed-Z
            // depth buffer: near is 1 and far is 0, so "closer than what is already there" is now
            // the greater test. This is not cosmetic - every one of vanilla's own depth-testing
            // pipelines flipped the same way, and CompareOp.LESS_THAN_OR_EQUAL appears nowhere in
            // the 26.2 client any more. Left unflipped this compiles and binds, and the marker
            // simply draws inside-out against the world: hidden in the open, visible through walls.
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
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
