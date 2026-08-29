package org.vmstudio.essentials.core.client.render;

import com.mojang.blaze3d.vertex.MeshData;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.rendertype.RenderType;

/**
 * PORT-26.2: replaces {@code RenderType.draw(MeshData)}, which 26.2 removed.
 * <p>
 * Up to 26.1 a {@link RenderType} could draw a mesh by itself in one call: it wrote the dynamic
 * transforms from the current model-view, bound its textures and pipeline, uploaded the mesh and
 * issued the draw. 26.2 splits that in two. {@link RenderType#prepare()} does the state half and
 * hands back a {@code PreparedRenderType}; the geometry half goes through a
 * {@link StagedVertexBuffer}, which batches meshes into pooled GPU buffers and returns an
 * {@code ExecuteInfo} describing where a given draw landed.
 * <p>
 * The sequence below is vanilla's, taken from {@code GuiRenderer}: append a draw for the type's
 * format and topology, append the mesh into it, upload, then execute. Note that {@code GuiRenderer}
 * owns a {@code StagedVertexBuffer} of its own rather than sharing the one on
 * {@code RenderBuffers}, which is what this does too - the addon's draws then never interleave
 * with whatever vanilla or Visor has staged but not yet uploaded. Mirrors Visor's own
 * {@code VRMeshDrawer}.
 * <p>
 * This uploads and executes per call, because that is the contract both call sites were written
 * against: {@code type.draw(mesh)} drew <em>now</em>, into whatever target and pass state was
 * current. Batching the two meshes into one upload would be faster, but only if the draws
 * genuinely share a frame and a target - which across VR passes and eyes they do not.
 * <p>
 * Like the vanilla call it replaces, this must not run while a render pass is open: it drives the
 * command encoder, and an open pass rejects encoder commands. Both call sites run from Visor's
 * {@code RenderPipelineStage} hooks, which fire between passes.
 */
public final class EssentialsMeshDrawer {

    private static StagedVertexBuffer buffer;

    private EssentialsMeshDrawer() {
        throw new UnsupportedOperationException("This is an utility class and cannot be instantiated");
    }

    /**
     * Draws one mesh with one render type, immediately.
     * <p>
     * Takes ownership of {@code mesh} and closes it, exactly as {@code RenderType.draw} did - the
     * call sites build their mesh inline with {@code builder.buildOrThrow()} and never close it
     * themselves, and the region has to go back to {@link EssentialsTesselator}'s shared buffer.
     */
    public static void draw(RenderType type, MeshData mesh) {
        try (mesh) {
            StagedVertexBuffer staged = buffer();
            StagedVertexBuffer.Draw draw = staged.appendDraw(type.format(), type.primitiveTopology());
            draw.append(mesh);
            // NB: endDraw() is not "finish this draw" - it clears the draw list and drops the GPU
            // buffers, i.e. resets the batch. Before upload() that would leave nothing to upload
            // and getExecuteInfo would throw "Cannot execute before upload". endFrame() calls it.
            staged.upload();
            // getExecuteInfo is @Nullable - it answers null for a draw that took no vertices.
            // Both vanilla call sites (RenderTypeFeatureRenderer, QuadParticleFeatureRenderer)
            // skip on null rather than passing it on, and drawFromBuffer would dereference it.
            StagedVertexBuffer.ExecuteInfo info = staged.getExecuteInfo(draw);
            if (info != null) {
                type.prepare().drawFromBuffer(info);
            }
            staged.endFrame();
        }
    }

    private static StagedVertexBuffer buffer() {
        if (buffer == null) {
            buffer = new StagedVertexBuffer(() -> "VisorEssentials mesh drawer", 4096);
        }
        return buffer;
    }
}
