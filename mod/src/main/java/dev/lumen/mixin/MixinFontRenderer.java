package dev.lumen.mixin;

import dev.lumen.Hooks;
import dev.lumen.mods.GameFont;
import dev.lumen.online.Online;
import dev.lumen.util.FontAccess;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FontRenderer.class)
public abstract class MixinFontRenderer implements FontAccess {
    @Shadow protected int[] charWidth;
    @Shadow @Final @Mutable protected ResourceLocation locationFontTexture;
    @Shadow protected float posX;
    @Shadow protected float posY;
    @Shadow private float red;
    @Shadow private float green;
    @Shadow private float blue;
    @Shadow private float alpha;
    @Shadow private boolean unicodeFlag;
    @Shadow @Final private net.minecraft.client.renderer.texture.TextureManager renderEngine;
    @Shadow public abstract int drawString(String text, float x, float y, int color, boolean dropShadow);
    @Shadow public abstract int getStringWidth(String text);
    @Shadow public abstract int getCharWidth(char character);
    private String lumen$widthKey;
    /** The colouring a rank tag or name gradient has opened (0 none), where it began, and whether the next character names it. */
    private char lumen$grad;
    private float lumen$gradX;
    private boolean lumen$gradNext, lumen$shadowPass;

    /** A line drawn a few times already is replayed from a ready-made drawing; see {@link dev.lumen.perf.TextCache}. */
    @Inject(method = "renderStringAtPos", at = @At("HEAD"), cancellable = true)
    private void lumen$fast(String text, boolean shadow, CallbackInfo ci) {
        lumen$shadowPass = shadow; lumen$grad = 0; lumen$gradNext = false;
        if (renderEngine == null || Hooks.rawLetter || !Hooks.fastText()) return;
        dev.lumen.perf.TextCache.Entry e = dev.lumen.perf.TextCache.find(text, shadow, unicodeFlag, locationFontTexture, red, green, blue, alpha, Online.MARK);
        if (e == null) return;
        if (dev.lumen.perf.TextCache.ready(e)) {
            dev.lumen.perf.TextCache.draw(e, posX, posY);
            posX += e.advance;
            ci.cancel();
            return;
        }
        net.minecraft.client.renderer.texture.ITextureObject sheet = renderEngine.getTexture(locationFontTexture);
        if (sheet == null) return;
        if (dev.lumen.perf.TextCache.begin(e, text, sheet.getGlTextureId(), posX, posY)) { posX = 0f; posY = 0f; }
    }

    @Inject(method = "renderStringAtPos", at = @At("RETURN"))
    private void lumen$fastEnd(String text, boolean shadow, CallbackInfo ci) {
        if (!dev.lumen.perf.TextCache.recording()) return;
        float x = dev.lumen.perf.TextCache.saveX(), y = dev.lumen.perf.TextCache.saveY();
        dev.lumen.perf.TextCache.Entry e = dev.lumen.perf.TextCache.end(posX);
        posX = x + e.advance;
        posY = y;
    }

    @Inject(method = "getStringWidth", at = @At("HEAD"), cancellable = true)
    private void lumen$width(String text, CallbackInfoReturnable<Integer> cir) {
        lumen$widthKey = null;
        if (text == null || (Object) this != net.minecraft.client.Minecraft.getMinecraft().fontRendererObj || !Hooks.fastText()) return;
        String s = Hooks.nick(text);
        if (s == null) return;
        Integer w = dev.lumen.perf.TextCache.width(s, unicodeFlag);
        if (w != null) cir.setReturnValue(w); else lumen$widthKey = s;
    }

    @Inject(method = "getStringWidth", at = @At("RETURN"))
    private void lumen$widthEnd(String text, CallbackInfoReturnable<Integer> cir) {
        String k = lumen$widthKey;
        if (k == null) return;
        lumen$widthKey = null;
        dev.lumen.perf.TextCache.width(k, unicodeFlag, cir.getReturnValue());
    }

    /**
     * Rank tags and gradient names. Their letters are drawn one at a time, each as a text of its own in its own colour,
     * and the rest of the line goes through the game's usual drawing. Colouring letters from inside the renderer worked
     * only with the game's own renderer; other mods (Patcher, OptiFine) replace that part, and the colours were lost.
     */
    @Inject(method = "drawString(Ljava/lang/String;FFIZ)I", at = @At("HEAD"), cancellable = true)
    private void lumen$tags(String text, float x, float y, int color, boolean shadow, CallbackInfoReturnable<Integer> cir) {
        if (Hooks.rawText || text == null) return;
        String s;
        try { s = Hooks.nick(text); } catch (Throwable t) { return; }
        if (s == null || (s.indexOf(dev.lumen.online.Rank.OPEN) < 0 && s.indexOf(Online.MARK) < 0)) return;
        Hooks.rawText = true;
        try {
            int alpha = (color & 0xFC000000) == 0 ? 0xFF000000 : color & 0xFF000000;
            long now = System.currentTimeMillis();
            String colour = "", style = "";       // the formatting codes in effect, carried from piece to piece
            StringBuilder plain = new StringBuilder();
            int n = s.length();
            for (int i = 0; i < n; i++) {
                char c = s.charAt(i);
                if (c == dev.lumen.online.Rank.OPEN && i + 1 < n) {
                    if (plain.length() > 0) { String p = colour + style + plain; drawString(p, x, y, color, shadow); x += getStringWidth(p); plain.setLength(0); }
                    char which = s.charAt(++i);
                    boolean bold = style.indexOf("\u00a7l") >= 0;
                    float from = x;
                    for (i++; i < n && s.charAt(i) != dev.lumen.online.Rank.CLOSE; i++) {
                        char ch = s.charAt(i);
                        if (ch == '\u00a7') { i++; continue; }
                        if (dev.lumen.online.Rank.reserved(ch)) continue;
                        x += lumen$letter(ch, x, y, alpha | dev.lumen.online.Rank.colour(which, x - from, now), shadow, bold, style);
                    }
                    continue;
                }
                if (dev.lumen.online.Rank.reserved(c)) continue;
                if (c == Online.MARK) { // the Noctua mark is a picture, drawn here so that it shows whatever draws the letters
                    if (plain.length() > 0) { String p = prevFormat + plain; drawString(p, x, y, color, shadow); x += getStringWidth(p); plain.setLength(0); }
                    float a = (alpha >>> 24) / 255f;
                    if (shadow) Hooks.nameMark(x + 1f, y + 1f, 0f, 0f, 0f, a);
                    Hooks.nameMark(x, y, 1f, 1f, 1f, a);
                    net.minecraft.client.renderer.GlStateManager.resetColor();
                    x += Online.MARK_WIDTH;
                    continue;
                }
                if (c == '\u00a7' && i + 1 < n) {
                    char k = Character.toLowerCase(s.charAt(i + 1));
                    if ((k >= '0' && k <= '9') || (k >= 'a' && k <= 'f')) { colour = "\u00a7" + k; style = ""; }
                    else if (k == 'r') { colour = ""; style = ""; }
                    else if (k >= 'k' && k <= 'o') style += "\u00a7" + k;
                    // the code itself is not copied: it is put in front of the next piece from what is kept here
                    if (plain.length() > 0) { String p0 = prevFormat + plain; drawString(p0, x, y, color, shadow); x += getStringWidth(p0); plain.setLength(0); }
                    prevFormat = colour + style;
                    i++;
                    continue;
                }
                if (plain.length() == 0) prevFormat = colour + style;
                plain.append(c);
            }
            if (plain.length() > 0) { String p = prevFormat + plain; drawString(p, x, y, color, shadow); x += getStringWidth(p); }
            cir.setReturnValue((int) x + (shadow ? 1 : 0));
        } catch (Throwable t) {
            // anything unexpected: let the game draw the line its own way
        } finally {
            Hooks.rawText = false;
        }
    }
    /**
     * One letter of a rank tag or a gradient name, in its own colour, drawn straight from the font's picture sheet.
     * Handing each letter to the text renderer as a text of its own made renderers that keep a drawing of every text
     * they have seen (Patcher) keep a new one for every letter in every shade, pushing out everything else.
     * @return how far the next letter is to the right
     */
    private float lumen$letter(char ch, float x, float y, int argb, boolean shadow, boolean bold, String style) {
        int w = ch >= 32 && ch <= 126 && !unicodeFlag && renderEngine != null ? getCharWidth(ch) : 0;
        if (w <= 0) { // not a letter of the plain sheet: the usual way after all
            Hooks.rawLetter = true;
            try { drawString(style + ch, x, y, argb, shadow); } finally { Hooks.rawLetter = false; }
            return getCharWidth(ch) + (bold ? 1 : 0);
        }
        float a = (argb >>> 24) / 255f, r = (argb >> 16 & 255) / 255f, g = (argb >> 8 & 255) / 255f, b = (argb & 255) / 255f;
        net.minecraft.client.renderer.GlStateManager.enableAlpha();
        net.minecraft.client.renderer.GlStateManager.enableTexture2D();
        renderEngine.bindTexture(locationFontTexture);
        float u = (ch % 16 * 8) / 128f, v = (ch / 16 * 8) / 128f, gw = w - 1.01f, du = gw / 128f, dv = 7.99f / 128f;
        for (int pass = shadow ? 1 : 0; pass >= 0; pass--) {
            float k = pass == 1 ? 0.25f : 1f;
            org.lwjgl.opengl.GL11.glColor4f(r * k, g * k, b * k, a);
            for (int thick = 0; thick <= (bold ? 1 : 0); thick++) {
                float px = x + pass + thick, py = y + pass;
                org.lwjgl.opengl.GL11.glBegin(org.lwjgl.opengl.GL11.GL_TRIANGLE_STRIP);
                org.lwjgl.opengl.GL11.glTexCoord2f(u, v); org.lwjgl.opengl.GL11.glVertex3f(px, py, 0f);
                org.lwjgl.opengl.GL11.glTexCoord2f(u, v + dv); org.lwjgl.opengl.GL11.glVertex3f(px, py + 7.99f, 0f);
                org.lwjgl.opengl.GL11.glTexCoord2f(u + du, v); org.lwjgl.opengl.GL11.glVertex3f(px + gw, py, 0f);
                org.lwjgl.opengl.GL11.glTexCoord2f(u + du, v + dv); org.lwjgl.opengl.GL11.glVertex3f(px + gw, py + 7.99f, 0f);
                org.lwjgl.opengl.GL11.glEnd();
            }
        }
        // the colour was set behind the game's back: make it forget what it believes is set
        net.minecraft.client.renderer.GlStateManager.resetColor();
        return w + (bold ? 1 : 0);
    }

    /** The formatting the piece being gathered started with. */
    private String prevFormat = "";

    @ModifyVariable(method = "renderString", at = @At("HEAD"), argsOnly = true)
    private String lumen$nickDraw(String s) { return Hooks.nick(s); }

    @ModifyVariable(method = "getStringWidth", at = @At("HEAD"), argsOnly = true)
    private String lumen$nickWidth(String s) { return Hooks.nick(s); }

    /** The Lumen mark in front of a Lumen user's name is one reserved character, drawn here as a picture. */
    @Inject(method = "renderChar", at = @At("HEAD"), cancellable = true)
    private void lumen$mark(char ch, boolean italic, CallbackInfoReturnable<Float> cir) {
        if (ch == Online.MARK) {
            Hooks.nameMark(posX, posY, red, green, blue, alpha);
            cir.setReturnValue(Online.MARK_WIDTH);
            return;
        }
        // rank tags and name gradients: the letters between the two reserved characters get their colour here
        if (lumen$gradNext) { lumen$gradNext = false; lumen$grad = ch; lumen$gradX = posX; cir.setReturnValue(0f); return; }
        if (ch == dev.lumen.online.Rank.OPEN) { lumen$gradNext = true; cir.setReturnValue(0f); return; }
        if (ch == dev.lumen.online.Rank.CLOSE) { lumen$grad = 0; cir.setReturnValue(0f); return; }
        if (lumen$grad != 0) {
            int c = dev.lumen.online.Rank.colour(lumen$grad, posX - lumen$gradX, System.currentTimeMillis());
            float k = lumen$shadowPass ? 0.25f / 255f : 1f / 255f;
            net.minecraft.client.renderer.GlStateManager.color(((c >> 16) & 255) * k, ((c >> 8) & 255) * k, (c & 255) * k, alpha);
        }
    }

    @Inject(method = "getCharWidth", at = @At("HEAD"), cancellable = true)
    private void lumen$markWidth(char ch, CallbackInfoReturnable<Integer> cir) {
        if (ch == Online.MARK) cir.setReturnValue((int) Online.MARK_WIDTH);
        else if (dev.lumen.online.Rank.reserved(ch)) cir.setReturnValue(0);
    }

    /** The game re-reads its own glyph sheet here; ours is not a file it can read, so it is taken off first. */
    @Inject(method = "onResourceManagerReload", at = @At("HEAD"))
    private void lumen$beforeReload(IResourceManager manager, CallbackInfo ci) { dev.lumen.perf.TextCache.clear(); GameFont.beforeReload((FontRenderer) (Object) this); }

    public ResourceLocation lumen$sheet() { return locationFontTexture; }
    public void lumen$sheet(ResourceLocation sheet) { locationFontTexture = sheet; }
    public int[] lumen$widths() { return charWidth; }
}
