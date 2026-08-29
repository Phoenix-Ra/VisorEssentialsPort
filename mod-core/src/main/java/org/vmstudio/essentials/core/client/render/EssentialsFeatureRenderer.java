package org.vmstudio.essentials.core.client.render;

import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;

import static org.vmstudio.essentials.core.client.AddonEntryClient.MC;

/**
 * PORT-26.2: a {@link FeatureRenderDispatcher} of the addon's own, for drawing submitted geometry
 * in the middle of a level pass.
 * <p>
 * 26.2 deleted {@code MultiBufferSource} outright, and with it {@code Font.drawInBatch} and
 * {@code Font.GlyphVisitor.forMultiBufferSource} - the route this addon used to paint the
 * remote-overlay label into the world. Text is submit/extract geometry now: a caller hands a
 * {@code TextFeatureRenderer.Submit} node to a {@link SubmitNodeCollector}, and a dispatcher turns
 * the collected nodes into draws. There is no immediate-mode door left.
 * <p>
 * That drain cannot go through vanilla's dispatcher. A dispatcher owns exactly one reusable
 * {@code PreparedFrame} and {@code begin} is a re-entrancy lock - it throws
 * "PreparedFrame already in use" if one is already open. Vanilla gets away with
 * {@code renderAllFeatures(...)} because it drains from {@code renderItemInHand}, after
 * {@code LevelRenderer.render} has closed its frame; this addon draws from Visor's
 * {@code AFTER_TRANSLUCENT} stage, while that frame is still open.
 * <p>
 * A second dispatcher is the smallest fix that keeps the draw where it has to be. It gets its own
 * {@link RenderBuffers} rather than sharing {@code GameRenderer}'s: the frame context carries a
 * {@code StagedVertexBuffer}, and driving vanilla's while its frame is mid-flight would reset a
 * batch that still has pending draws in it. The {@code RenderBuffers} size argument only sizes the
 * chunk-section pool, which this dispatcher never touches, so it is allocated at the minimum.
 * Mirrors Visor's own {@code VRFeatureRenderer}, which exists for the same reason on the hand pass.
 */
public final class EssentialsFeatureRenderer {

    private static RenderBuffers buffers;
    private static FeatureRenderDispatcher dispatcher;
    private static SubmitNodeStorage storage;

    private EssentialsFeatureRenderer() {
        throw new UnsupportedOperationException("This is an utility class and cannot be instantiated");
    }

    /** The collector the addon submits into. Its nodes are consumed by {@link #drain()}. */
    public static SubmitNodeCollector collector() {
        ensureCreated();
        return storage;
    }

    /**
     * Renders everything submitted since the last drain, now.
     * <p>
     * Safe to call inside a level pass - this dispatcher's frame is independent of the one
     * {@code LevelRenderer} holds open. This is what {@code bufferSource.endBatch()} used to be.
     */
    public static void drain() {
        ensureCreated();
        dispatcher.renderAllFeatures(storage);
        // Recycle the staged buffers this drain allocated. Vanilla's dispatcher gets this from
        // renderBuffers.endFrame() at GameRenderer.render()'s tail, which never runs for this
        // private RenderBuffers; without it every drain leaks a fresh set of GPU buffers.
        buffers.endFrame();
    }

    /** Releases the dispatcher and its buffers; the next use rebuilds them. */
    public static void close() {
        if (dispatcher != null) {
            dispatcher.close();
            dispatcher = null;
        }
        if (buffers != null) {
            buffers.close();
            buffers = null;
        }
        storage = null;
    }

    private static void ensureCreated() {
        if (dispatcher != null) {
            return;
        }
        buffers = new RenderBuffers(1);
        dispatcher = new FeatureRenderDispatcher(
                buffers,
                MC.getModelManager(),
                MC.getAtlasManager(),
                MC.font,
                MC.gameRenderer.gameRenderState()
        );
        storage = new SubmitNodeStorage();
    }
}
