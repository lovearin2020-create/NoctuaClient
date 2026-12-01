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
    private String lumen$widthKey;

    /** A line drawn a few times already is replayed from a ready-made drawing; see {@link dev.lumen.perf.TextCache}. */
    @Inject(method = "renderStringAtPos", at = @At("HEAD"), cancellable = true)
    private void lumen$fast(String text, boolean shadow, CallbackInfo ci) {
        if (renderEngine == null || !Hooks.fastText()) return;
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

    @ModifyVariable(method = "renderString", at = @At("HEAD"), argsOnly = true)
    private String lumen$nickDraw(String s) { return Hooks.nick(s); }

    @ModifyVariable(method = "getStringWidth", at = @At("HEAD"), argsOnly = true)
    private String lumen$nickWidth(String s) { return Hooks.nick(s); }

    /** The Lumen mark in front of a Lumen user's name is one reserved character, drawn here as a picture. */
    @Inject(method = "renderChar", at = @At("HEAD"), cancellable = true)
    private void lumen$mark(char ch, boolean italic, CallbackInfoReturnable<Float> cir) {
        if (ch != Online.MARK) return;
        Hooks.nameMark(posX, posY, red, green, blue, alpha);
        cir.setReturnValue(Online.MARK_WIDTH);
    }

    @Inject(method = "getCharWidth", at = @At("HEAD"), cancellable = true)
    private void lumen$markWidth(char ch, CallbackInfoReturnable<Integer> cir) {
        if (ch == Online.MARK) cir.setReturnValue((int) Online.MARK_WIDTH);
    }

    /** The game re-reads its own glyph sheet here; ours is not a file it can read, so it is taken off first. */
    @Inject(method = "onResourceManagerReload", at = @At("HEAD"))
    private void lumen$beforeReload(IResourceManager manager, CallbackInfo ci) { dev.lumen.perf.TextCache.clear(); GameFont.beforeReload((FontRenderer) (Object) this); }

    public ResourceLocation lumen$sheet() { return locationFontTexture; }
    public void lumen$sheet(ResourceLocation sheet) { locationFontTexture = sheet; }
    public int[] lumen$widths() { return charWidth; }
}
