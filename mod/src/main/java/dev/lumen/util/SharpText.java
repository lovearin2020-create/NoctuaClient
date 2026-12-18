package dev.lumen.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.FloatBuffer;

/**
 * The game's letters, drawn at sizes the game itself cannot draw them at. The game picks one sheet pixel per screen
 * pixel, which only looks right when a letter pixel covers a whole number of screen pixels; at any size in between
 * (a HUD at 80%, the small print of a panel) strokes come out uneven and a finer pack font loses whole rows, until it
 * no longer looks like that font. Here the same sheet is enlarged first and then sampled smoothly, so strokes keep
 * one thickness and their edges are softened by under a pixel. Whole-number sizes are left to the game.
 */
public final class SharpText {
    private static final Minecraft mc = Minecraft.getMinecraft();
    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);
    private static final int[] CODES = new int[32];
    static {
        for (int i = 0; i < 32; i++) {
            int j = (i >> 3 & 1) * 85;
            int r = (i >> 2 & 1) * 170 + j, g = (i >> 1 & 1) * 170 + j, b = (i & 1) * 170 + j;
            if (i == 6) r += 85;
            if (i >= 16) { r /= 4; g /= 4; b /= 4; }
            CODES[i] = (r & 255) << 16 | (g & 255) << 8 | b & 255;
        }
    }

    /** Raised whenever the sheet may have changed (resource reload, Game Font switched). */
    public static volatile int version;
    private static boolean listening;
    private static int built = -1;
    private static DynamicTexture tex;
    private static int cell;
    /** How much of its cell each letter fills, in the game's units (a cell is 8 wide). */
    private static final float[] wide = new float[256];

    private SharpText() {}

    /** Draws the line and says so; false when the game should draw it itself (whole-number size, or text this cannot do). */
    public static boolean draw(String s, float x, float y, int color, boolean shadow) {
        try {
            FontRenderer fr = mc.fontRendererObj;
            if (s == null || s.isEmpty() || fr == null || fr.getUnicodeFlag() || fr.getBidiFlag()) return false;
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                if (c == '\u00a7') {
                    if (i + 1 >= s.length()) return false;
                    char k = Character.toLowerCase(s.charAt(++i));
                    if ("0123456789abcdeflr".indexOf(k) < 0) return false; // struck, underlined, slanted, scrambled: the game's job
                } else if (c < 32 || c > 126) return false;
            }
            MATRIX.clear();
            GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MATRIX);
            float sx = MATRIX.get(0), sy = MATRIX.get(5);
            if (MATRIX.get(1) != 0 || MATRIX.get(4) != 0 || sx <= 0 || sy <= 0) return false; // turned or mirrored
            if (!ready(fr)) return false;
            float perUnit = sx * new ScaledResolution(mc).getScaleFactor();   // screen pixels per game unit
            float perTexel = perUnit * 8f / cell;                             // screen pixels per pixel of the sheet
            if (perTexel >= 0.99f && Math.abs(perTexel - Math.round(perTexel)) < 0.03f && Math.abs(sy - sx) < 0.001f) return false; // lands on whole pixels: crisp as it is
            if ((color & 0xFC000000) == 0) color |= 0xFF000000;
            GlStateManager.enableBlend();
            GlStateManager.enableTexture2D();
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
            GlStateManager.bindTexture(tex.getGlTextureId());
            GlStateManager.resetColor();
            GL11.glBegin(GL11.GL_QUADS);
            if (shadow) line(fr, s, x + 1, y + 1, (color & 0xFCFCFC) >> 2 | color & 0xFF000000, true);
            line(fr, s, x, y, color, false);
            GL11.glEnd();
            GlStateManager.resetColor();
            GlStateManager.color(1, 1, 1, 1);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static void line(FontRenderer fr, String s, float x, float y, int base, boolean dark) {
        int color = base;
        boolean bold = false;
        float thick = cell > 8 ? 0.5f : 1f;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\u00a7') {
                int k = "0123456789abcdef".indexOf(Character.toLowerCase(s.charAt(++i)));
                if (k >= 0) { color = CODES[dark ? k + 16 : k] | base & 0xFF000000; bold = false; }
                else if (s.charAt(i) == 'l' || s.charAt(i) == 'L') bold = true;
                else { color = base; bold = false; }
                continue;
            }
            float w = wide[c];
            if (c != ' ' && w > 0) {
                glyph(c, x, y, w, color);
                if (bold) glyph(c, x + thick, y, w, color);
            }
            x += fr.getCharWidth(c) + (bold ? thick : 0);
        }
    }

    private static void glyph(char c, float x, float y, float w, int color) {
        float u0 = (c % 16) / 16f, v0 = (c / 16) / 16f, u1 = u0 + w / 8f / 16f, v1 = v0 + 1f / 16f;
        GL11.glColor4f((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, (color >>> 24) / 255f);
        GL11.glTexCoord2f(u0, v0); GL11.glVertex2f(x, y);
        GL11.glTexCoord2f(u0, v1); GL11.glVertex2f(x, y + 8);
        GL11.glTexCoord2f(u1, v1); GL11.glVertex2f(x + w, y + 8);
        GL11.glTexCoord2f(u1, v0); GL11.glVertex2f(x + w, y);
    }

    private static boolean ready(FontRenderer fr) {
        if (!listening) {
            listening = true;
            IResourceManager rm = mc.getResourceManager();
            if (rm instanceof IReloadableResourceManager) ((IReloadableResourceManager) rm).registerReloadListener(new IResourceManagerReloadListener() {
                public void onResourceManagerReload(IResourceManager m) { version++; }
            });
        }
        if (built == version) return tex != null;
        built = version;
        if (tex != null) { try { tex.deleteGlTexture(); } catch (Throwable ignored) {} tex = null; }
        try {
            ResourceLocation sheet = fr instanceof FontAccess ? ((FontAccess) fr).lumen$sheet() : null;
            if (sheet == null) sheet = new ResourceLocation("textures/font/ascii.png");
            BufferedImage img;
            InputStream in = mc.getResourceManager().getResource(sheet).getInputStream();
            try { img = TextureUtil.readBufferedImage(in); } finally { in.close(); }
            int w = img.getWidth(), h = img.getHeight();
            if (w != h || w % 16 != 0 || w > 2048) return false;
            cell = w / 16;
            int[] px = img.getRGB(0, 0, w, h, null, 0, w);
            for (int c = 0; c < 256; c++) {
                int cx = c % 16 * cell, cy = c / 16 * cell, right = -1;
                for (int col = cell - 1; col >= 0 && right < 0; col--)
                    for (int row = 0; row < cell; row++) if ((px[cx + col + (cy + row) * w] >>> 24) != 0) { right = col; break; }
                wide[c] = (right + 1) * 8f / cell;
            }
            // enlarged without smoothing, so that the smooth sampling afterwards only softens the very edge of a stroke
            int n = cell >= 64 ? 1 : cell >= 32 ? 2 : cell >= 16 ? 4 : 8, W = w * n;
            BufferedImage up = new BufferedImage(W, W, BufferedImage.TYPE_INT_ARGB);
            int[] out = new int[W * W];
            for (int yy = 0; yy < W; yy++) {
                int src = (yy / n) * w;
                for (int xx = 0; xx < W; xx++) {
                    int p = px[src + xx / n];
                    out[xx + yy * W] = (p >>> 24) == 0 ? 0x00FFFFFF : p; // clear pixels carry white, or edges would darken
                }
            }
            up.setRGB(0, 0, W, W, out, 0, W);
            tex = new DynamicTexture(up);
            GlStateManager.bindTexture(tex.getGlTextureId());
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            try {
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, 0x813D, Integer.numberOfTrailingZeros(n) + 1); // GL_TEXTURE_MAX_LEVEL: coarser copies would mix neighbouring letters
                org.lwjgl.opengl.GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
            } catch (Throwable noMipmaps) {
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            }
            return true;
        } catch (Throwable t) {
            tex = null;
            return false;
        }
    }
}
