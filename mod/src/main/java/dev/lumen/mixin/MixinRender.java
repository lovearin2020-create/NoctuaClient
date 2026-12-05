package dev.lumen.mixin;

import dev.lumen.Hooks;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Render.class, priority = 1500)
public abstract class MixinRender {
    private boolean lumen$renaming;

    @Shadow @org.spongepowered.asm.mixin.Final protected net.minecraft.client.renderer.entity.RenderManager renderManager;
    @Shadow public abstract net.minecraft.client.gui.FontRenderer getFontRendererFromRenderManager();

    private static boolean lumen$tagged(String s) {
        try { String c = Hooks.nick(s); return c != null && c.indexOf(dev.lumen.online.Rank.OPEN) >= 0; } catch (Throwable t) { return false; }
    }

    /** The game's own name label, step for step; only the text is ours to draw. */
    private void lumen$label(Entity entity, String str, double x, double y, double z, int maxDistance) {
        double d = entity.getDistanceSqToEntity(renderManager.livingPlayer);
        if (d > (double) (maxDistance * maxDistance)) return;
        net.minecraft.client.gui.FontRenderer fr = getFontRendererFromRenderManager();
        float f1 = 0.016666668F * 1.6F;
        net.minecraft.client.renderer.GlStateManager.pushMatrix();
        net.minecraft.client.renderer.GlStateManager.translate((float) x, (float) y + entity.height + 0.5F, (float) z);
        org.lwjgl.opengl.GL11.glNormal3f(0.0F, 1.0F, 0.0F);
        net.minecraft.client.renderer.GlStateManager.rotate(-renderManager.playerViewY, 0.0F, 1.0F, 0.0F);
        net.minecraft.client.renderer.GlStateManager.rotate(renderManager.playerViewX, 1.0F, 0.0F, 0.0F);
        net.minecraft.client.renderer.GlStateManager.scale(-f1, -f1, f1);
        net.minecraft.client.renderer.GlStateManager.disableLighting();
        net.minecraft.client.renderer.GlStateManager.depthMask(false);
        net.minecraft.client.renderer.GlStateManager.disableDepth();
        net.minecraft.client.renderer.GlStateManager.enableBlend();
        net.minecraft.client.renderer.GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        net.minecraft.client.renderer.Tessellator t = net.minecraft.client.renderer.Tessellator.getInstance();
        net.minecraft.client.renderer.WorldRenderer w = t.getWorldRenderer();
        int half = fr.getStringWidth(str) / 2;
        net.minecraft.client.renderer.GlStateManager.disableTexture2D();
        w.begin(7, net.minecraft.client.renderer.vertex.DefaultVertexFormats.POSITION_COLOR);
        w.pos(-half - 1, -1, 0.0D).color(0.0F, 0.0F, 0.0F, 0.25F).endVertex();
        w.pos(-half - 1, 8, 0.0D).color(0.0F, 0.0F, 0.0F, 0.25F).endVertex();
        w.pos(half + 1, 8, 0.0D).color(0.0F, 0.0F, 0.0F, 0.25F).endVertex();
        w.pos(half + 1, -1, 0.0D).color(0.0F, 0.0F, 0.0F, 0.25F).endVertex();
        t.draw();
        net.minecraft.client.renderer.GlStateManager.enableTexture2D();
        fr.drawString(str, -half, 0, 553648127);
        net.minecraft.client.renderer.GlStateManager.enableDepth();
        net.minecraft.client.renderer.GlStateManager.depthMask(true);
        fr.drawString(str, -half, 0, -1);
        net.minecraft.client.renderer.GlStateManager.enableLighting();
        net.minecraft.client.renderer.GlStateManager.disableBlend();
        net.minecraft.client.renderer.GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        net.minecraft.client.renderer.GlStateManager.popMatrix();
    }

    @Shadow protected void renderLivingLabel(Entity entity, String str, double x, double y, double z, int maxDistance) {}

    /** Own Nametag: draw your custom text instead of your name. Only the label over your own head changes. */
    @Inject(method = "renderLivingLabel", at = @At("HEAD"), cancellable = true)
    private void lumen$ownName(Entity entity, String str, double x, double y, double z, int maxDistance, CallbackInfo ci) {
        if (lumen$renaming) return;
        String custom = Hooks.ownNameText(entity);
        String shown = custom == null ? str : custom;
        if (lumen$tagged(shown)) { // a rank tag or a gradient name: drawn here, so nothing between the game and the text can lose its colours
            lumen$label(entity, shown, x, y, z, maxDistance);
            ci.cancel();
            return;
        }
        if (custom == null) return;
        lumen$renaming = true;
        try { this.renderLivingLabel(entity, custom, x, y, z, maxDistance); } finally { lumen$renaming = false; }
        ci.cancel();
    }
}
