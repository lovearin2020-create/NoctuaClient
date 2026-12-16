package dev.lumen.cosmetics;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/** Draws the equipped Lumen wings on any player (yours, or another Lumen user's as reported by the backend). */
public class WingsLayer implements LayerRenderer<AbstractClientPlayer> {
    private static final Minecraft mc = Minecraft.getMinecraft();
    /** The arm of the wing, shoulder to wrist, that the feathers hang from. Declared first: the feathers are built from it. */
    private static final float[][] ARM = {{0f, 0f}, {4.5f, -5.5f}, {10f, -8.5f}, {16f, -8.5f}, {21f, -6f}};
    /**
     * A feathered wing, built once: every feather is {baseX, baseY, sideX, sideY, tipX, tipY, side2X, side2Y, shade}.
     * Model pixels, x outwards from the back, y downwards. Long flight feathers first, then two rows of coverts over them.
     */
    private static final float[][] FEATHER = feathers();

    private static float[] along(float t) {
        float f = t * (ARM.length - 1);
        int i = Math.min(ARM.length - 2, (int) f);
        float k = f - i;
        return new float[]{ARM[i][0] + (ARM[i + 1][0] - ARM[i][0]) * k, ARM[i][1] + (ARM[i + 1][1] - ARM[i][1]) * k};
    }

    private static float[][] feathers() {
        java.util.List<float[]> out = new java.util.ArrayList<float[]>();
        // {count, shortest, longest, width, shade}: flight feathers, then coverts lying over their roots
        float[][] rows = {{11, 8.5f, 17f, 0.30f, 0f}, {10, 5.5f, 9f, 0.42f, 0.5f}, {9, 3f, 4.5f, 0.62f, 1f}};
        for (float[] row : rows) {
            int n = (int) row[0];
            for (int i = 0; i < n; i++) {
                float t = i / (float) (n - 1);
                float[] b = along(0.06f + t * 0.94f);
                // near the body the feathers hang straight down; towards the tip they sweep outwards
                double ang = Math.toRadians(100 - 62 * Math.pow(t, 1.25));
                float len = row[1] + (row[2] - row[1]) * (float) Math.pow(t, 0.8), w = len * row[3] * 0.5f;
                float dx = (float) Math.cos(ang), dy = (float) Math.sin(ang);
                float mx = b[0] + dx * len * 0.55f, my = b[1] + dy * len * 0.55f;
                out.add(new float[]{b[0], b[1], mx - dy * w, my + dx * w, b[0] + dx * len, b[1] + dy * len, mx + dy * w, my - dx * w, row[4]});
            }
        }
        return out.toArray(new float[0][]);
    }

    private static final ResourceLocation DRAGON = new ResourceLocation("textures/entity/enderdragon/dragon.png");

    private final RenderPlayer renderer;
    private final DragonWing dragon = new DragonWing();

    public WingsLayer(RenderPlayer renderer) { this.renderer = renderer; }

    /** The Ender Dragon's own wing (bone + membrane, with a jointed tip), using the vanilla dragon texture. */
    private static final class DragonWing extends ModelBase {
        final ModelRenderer wing, tip;
        DragonWing() {
            textureWidth = 256; textureHeight = 256;
            setTextureOffset("wing.bone", 112, 88);
            setTextureOffset("wing.skin", -56, 88);
            setTextureOffset("wingtip.bone", 112, 136);
            setTextureOffset("wingtip.skin", -56, 144);
            wing = new ModelRenderer(this, "wing");
            wing.setTextureSize(256, 256);
            wing.setRotationPoint(-2.0F, 0.0F, 0.0F);
            wing.addBox("bone", -56.0F, -4.0F, -4.0F, 56, 8, 8);
            wing.addBox("skin", -56.0F, 0.0F, 2.0F, 56, 0, 56);
            tip = new ModelRenderer(this, "wingtip");
            tip.setTextureSize(256, 256);
            tip.setRotationPoint(-56.0F, 0.0F, 0.0F);
            tip.addBox("bone", -56.0F, -2.0F, -2.0F, 56, 4, 4);
            tip.addBox("skin", -56.0F, 0.0F, 2.0F, 56, 0, 56);
            wing.addChild(tip);
        }
    }

    private void renderDragon(AbstractClientPlayer p, int tint, float age) {
        float f = WingMotion.of(p, age, !p.onGround).time(age, 2.2f) * 0.1f;
        float k = 0.2f;
        GlStateManager.pushMatrix();
        if (p.isSneaking()) {
            GlStateManager.translate(0, 0.2f, 0);
            GlStateManager.rotate(28.6f, 1, 0, 0);
        }
        GlStateManager.translate(0, 0.2f, 0.14f);
        GlStateManager.scale(k, k, k);
        if (tint != 0) {
            int c = tint;
            GlStateManager.color((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, 1f);
        } else GlStateManager.color(1, 1, 1, 1);
        renderer.bindTexture(DRAGON);
        GlStateManager.enableCull();
        for (int side = 0; side < 2; side++) {
            dragon.wing.rotateAngleX = (float) Math.toRadians(-80) - (float) Math.cos(f) * 0.2f;
            dragon.wing.rotateAngleY = (float) Math.toRadians(20) + (float) Math.sin(f) * 0.4f;
            dragon.wing.rotateAngleZ = (float) Math.toRadians(20);
            dragon.tip.rotateAngleZ = -(float) (Math.sin(f + 2.0f) + 0.5) * 0.75f;
            dragon.wing.render(0.0625f);
            GlStateManager.scale(-1, 1, 1);
            if (side == 0) GlStateManager.cullFace(GL11.GL_FRONT);
        }
        GlStateManager.cullFace(GL11.GL_BACK);
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.popMatrix();
    }

    /** The Santa cloak: a cloth that follows the wearer the way the game's own cape does, with folds and waves of its own. */
    private void renderCloak(AbstractClientPlayer p, float pt, float age, float walk) {
        double d0 = p.prevChasingPosX + (p.chasingPosX - p.prevChasingPosX) * pt - (p.prevPosX + (p.posX - p.prevPosX) * pt);
        double d1 = p.prevChasingPosY + (p.chasingPosY - p.prevChasingPosY) * pt - (p.prevPosY + (p.posY - p.prevPosY) * pt);
        double d2 = p.prevChasingPosZ + (p.chasingPosZ - p.prevChasingPosZ) * pt - (p.prevPosZ + (p.posZ - p.prevPosZ) * pt);
        float f = p.prevRenderYawOffset + (p.renderYawOffset - p.prevRenderYawOffset) * pt;
        double sin = Math.sin(f * Math.PI / 180.0), cos = -Math.cos(f * Math.PI / 180.0);
        float lift = Math.max(-6f, Math.min(32f, (float) d1 * 10f));
        float back = Math.max(0, (float) (d0 * sin + d2 * cos) * 100f);
        float side = (float) (d0 * cos - d2 * sin) * 100f;
        float bob = p.prevCameraYaw + (p.cameraYaw - p.prevCameraYaw) * pt;
        lift += (float) Math.sin((p.prevDistanceWalkedModified + (p.distanceWalkedModified - p.prevDistanceWalkedModified) * pt) * 6f) * 32f * bob;
        if (Float.isNaN(lift) || Float.isNaN(back) || Float.isNaN(side)) { lift = back = side = 0; }
        java.util.List<Cloak.Piece> pieces = Cloak.build(6f + Math.min(back, 150f) / 2f + lift, side / 2f, Math.max(0f, Math.min(1f, walk)), age, p.getCurrentArmor(2) != null);
        GlStateManager.pushMatrix();
        if (p.isSneaking()) {
            GlStateManager.translate(0, 0.2f, 0);
            GlStateManager.rotate(28.6f, 1, 0, 0);
        }
        GlStateManager.scale(0.0625f, 0.0625f, 0.0625f);
        GlStateManager.disableTexture2D();
        GlStateManager.enableRescaleNormal();
        GlStateManager.disableCull();
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glNormal3f(0, -1, 0); // lit evenly; the folds are shaded by the cloth's own colours
        for (Cloak.Piece q : pieces) {
            for (int i = 0; i < 4; i++) {
                int c = q.c[i];
                GL11.glColor4f((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, 1f);
                GL11.glVertex3f(q.p[i * 3], q.p[i * 3 + 1], q.p[i * 3 + 2]);
            }
        }
        GL11.glEnd();
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.enableCull();
        GlStateManager.enableTexture2D();
        GL11.glColor4f(1f, 1f, 1f, 1f);
        GlStateManager.resetColor();
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.popMatrix();
    }

    public void doRenderLayer(AbstractClientPlayer p, float limbSwing, float limbSwingAmount, float pt, float age, float yaw, float pitch, float scale) {
        if (dev.lumen.util.PerfTest.skipWorld) return; // /nperf: the run with everything of Noctua off
        String id = dev.lumen.online.Online.wear(p, "wings");
        if (id == null || p.isInvisible()) return;
        if (id.equals("wings_dragon")) { renderDragon(p, 0, age); return; }
        if (id.equals("wings_shadow")) { renderDragon(p, 0xFF7A5BD6, age); return; }
        if (id.equals("wings_ruby")) { renderDragon(p, 0xFFFF3B55, age); return; }
        if (Cloak.is(id)) { renderCloak(p, pt, age, limbSwingAmount); return; }
        if (Art.wings(id)) { renderArt(p, id, age); return; }
        boolean angel = id.equals("wings_angel");
        // feather colour at the root and at the tip, the edge line, and how solid the wing is
        int c = angel ? 0xFFFFFF : id.equals("wings_rose") ? 0xFF6FB5 : 0x4C8DFF;
        float r = (c >> 16 & 255) / 255f, g = (c >> 8 & 255) / 255f, b = (c & 255) / 255f;
        float[] root = angel ? new float[]{0.74f, 0.80f, 0.93f} : new float[]{r * 0.55f, g * 0.55f, b * 0.75f};
        float[] tip = angel ? new float[]{1f, 1f, 1f} : new float[]{r + (1 - r) * 0.7f, g + (1 - g) * 0.7f, b + (1 - b) * 0.7f};
        float[] edge = angel ? new float[]{0.60f, 0.68f, 0.86f} : new float[]{r + (1 - r) * 0.5f, g + (1 - g) * 0.5f, b + (1 - b) * 0.5f};
        float solid = angel ? 1f : 0.72f;
        WingMotion motion = WingMotion.of(p, age, !p.onGround);
        float flap = (float) Math.sin(motion.time(age, 2.2f) * 0.12f);
        float angle = 30f + flap * motion.size(10f, 26f);
        float s = 0.0625f * 0.92f;

        GlStateManager.pushMatrix();
        if (p.isSneaking()) {
            GlStateManager.translate(0, 0.2f, 0);
            GlStateManager.rotate(28.6f, 1, 0, 0);
        }
        GlStateManager.translate(0, 0.17f, 0.135f);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        if (!angel) GlStateManager.depthMask(false); // see-through wings must not hide what is behind them
        for (int side = -1; side <= 1; side += 2) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(side * 0.06f, 0, 0);
            GlStateManager.scale(side * s, s, s);
            GlStateManager.rotate(-angle, 0, 1, 0);
            GlStateManager.rotate(-6f - flap * 3f, 0, 0, 1);
            for (int i = 0; i < FEATHER.length; i++) {
                float[] f = FEATHER[i];
                // each row sits a hair further back so the coverts cover the roots of the row before
                float z = f[8] * 0.12f + (i % 2) * 0.02f, k = 1f - f[8] * 0.06f;
                GL11.glBegin(GL11.GL_TRIANGLE_FAN);
                GL11.glColor4f(root[0] * k, root[1] * k, root[2] * k, solid);
                GL11.glVertex3f(f[0], f[1], z);
                GL11.glColor4f((root[0] + tip[0]) * 0.5f, (root[1] + tip[1]) * 0.5f, (root[2] + tip[2]) * 0.5f, solid);
                GL11.glVertex3f(f[2], f[3], z);
                GL11.glColor4f(tip[0], tip[1], tip[2], solid);
                GL11.glVertex3f(f[4], f[5], z);
                GL11.glColor4f(tip[0] * 0.94f, tip[1] * 0.94f, tip[2] * 0.94f, solid);
                GL11.glVertex3f(f[6], f[7], z);
                GL11.glEnd();
                // the edge and the shaft
                GL11.glLineWidth(1.2f);
                GL11.glColor4f(edge[0], edge[1], edge[2], angel ? 0.9f : 0.85f);
                GL11.glBegin(GL11.GL_LINE_STRIP);
                GL11.glVertex3f(f[2], f[3], z + 0.01f); GL11.glVertex3f(f[4], f[5], z + 0.01f); GL11.glVertex3f(f[6], f[7], z + 0.01f);
                GL11.glEnd();
                GL11.glBegin(GL11.GL_LINES);
                GL11.glVertex3f(f[0], f[1], z + 0.01f); GL11.glVertex3f(f[4], f[5], z + 0.01f);
                GL11.glEnd();
            }
            // the arm of the wing, over the roots
            GL11.glBegin(GL11.GL_QUAD_STRIP);
            for (int i = 0; i < ARM.length; i++) {
                float w = 1.5f - i * 0.22f;
                GL11.glColor4f(tip[0], tip[1], tip[2], solid);
                GL11.glVertex3f(ARM[i][0], ARM[i][1] - w, 0.3f);
                GL11.glColor4f(root[0], root[1], root[2], solid);
                GL11.glVertex3f(ARM[i][0], ARM[i][1] + w * 0.6f, 0.3f);
            }
            GL11.glEnd();
            GL11.glLineWidth(1f);
            GlStateManager.popMatrix();
        }
        GlStateManager.depthMask(true);
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.enableCull();
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GL11.glColor4f(1f, 1f, 1f, 1f);
        GlStateManager.resetColor();
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.popMatrix();
    }

    /** The wings that are drawn from Art's flat pieces: butterfly, phoenix and void. They give off their own light. */
    private void renderArt(AbstractClientPlayer p, String id, float age) {
        float[] flap = Art.flap(id, age, WingMotion.of(p, age, !p.onGround));
        float s = 0.0625f * 0.92f;
        float lx = net.minecraft.client.renderer.OpenGlHelper.lastBrightnessX, ly = net.minecraft.client.renderer.OpenGlHelper.lastBrightnessY;
        java.util.List<Art.Q> quads = Art.wing(id, age);
        GlStateManager.pushMatrix();
        if (p.isSneaking()) {
            GlStateManager.translate(0, 0.2f, 0);
            GlStateManager.rotate(28.6f, 1, 0, 0);
        }
        GlStateManager.translate(0, 0.17f, 0.135f);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        net.minecraft.client.renderer.OpenGlHelper.setLightmapTextureCoords(net.minecraft.client.renderer.OpenGlHelper.lightmapTexUnit, 240f, 240f);
        if (Art.sheer(id)) GlStateManager.depthMask(false);
        for (int side = -1; side <= 1; side += 2) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(side * 0.06f, 0, 0);
            GlStateManager.scale(side * s, s, s);
            GlStateManager.rotate(-flap[0], 0, 1, 0);
            GlStateManager.rotate(flap[1], 0, 0, 1);
            GL11.glBegin(GL11.GL_QUADS);
            for (Art.Q q : quads) {
                for (int pass = 0; pass < (q.lift > 0 ? 2 : 1); pass++) {
                    float z = q.z + (pass == 0 ? q.lift : -q.lift);
                    for (int i = 0; i < 4; i++) {
                        int c = q.c[i];
                        GL11.glColor4f((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, (c >>> 24) / 255f);
                        GL11.glVertex3f(q.p[i * 2], q.p[i * 2 + 1], z);
                    }
                }
            }
            GL11.glEnd();
            GlStateManager.popMatrix();
        }
        GlStateManager.depthMask(true);
        net.minecraft.client.renderer.OpenGlHelper.setLightmapTextureCoords(net.minecraft.client.renderer.OpenGlHelper.lightmapTexUnit, lx, ly);
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.enableCull();
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GL11.glColor4f(1f, 1f, 1f, 1f);
        GlStateManager.resetColor();
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.popMatrix();
    }

    public boolean shouldCombineTextures() { return false; }
}
