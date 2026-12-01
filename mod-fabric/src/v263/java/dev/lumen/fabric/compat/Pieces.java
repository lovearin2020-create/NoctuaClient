package dev.lumen.fabric.compat;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.ColoredRectangleRenderState;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2fc;

/**
 * Many same-coloured rectangles handed to the game as ONE piece of interface. A rounded panel is built from a stack of
 * thin rows; as separate pieces each row is compared with every other piece on screen every frame, as one piece the
 * whole panel is compared once. The pixels drawn are the same.
 */
public final class Pieces implements GuiElementRenderState {
    private final RenderPipeline pipeline;
    private final TextureSetup texture;
    private final Matrix3x2fc pose;
    private final int[] quads; // x0, y0, x1, y1 ...
    private final int count, color;
    private final ScreenRectangle scissor, bounds;

    /** Takes pipeline, placement and clipping from the plain rectangle the game has just built for the same area. */
    public Pieces(ColoredRectangleRenderState like, int[] quads, int count, int color) {
        this.pipeline = like.pipeline();
        this.texture = like.textureSetup();
        this.pose = like.pose();
        this.quads = quads;
        this.count = count;
        this.color = color;
        this.scissor = like.scissorArea();
        this.bounds = like.bounds();
    }

    @Override
    public void buildVertices(VertexConsumer out) {
        for (int i = 0; i < count; i += 4) {
            int x0 = quads[i], y0 = quads[i + 1], x1 = quads[i + 2], y1 = quads[i + 3];
            out.addVertexWith2DPose(pose, x0, y0).setColor(color);
            out.addVertexWith2DPose(pose, x0, y1).setColor(color);
            out.addVertexWith2DPose(pose, x1, y1).setColor(color);
            out.addVertexWith2DPose(pose, x1, y0).setColor(color);
        }
    }

    @Override public RenderPipeline pipeline() { return pipeline; }
    @Override public TextureSetup textureSetup() { return texture; }
    @Override public ScreenRectangle scissorArea() { return scissor; }
    @Override public ScreenRectangle bounds() { return bounds; }
}
