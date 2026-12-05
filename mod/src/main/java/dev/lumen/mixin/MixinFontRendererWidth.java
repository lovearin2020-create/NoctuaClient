package dev.lumen.mixin;

import dev.lumen.Hooks;
import dev.lumen.online.Online;
import dev.lumen.online.Rank;
import net.minecraft.client.gui.FontRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * How wide a line is once the Noctua mark, a rank tag or a gradient name is in it. Runs ahead of other mods'
 * own measuring (Patcher's replaces the game's), which knows nothing of the mark or of the characters a tag is
 * wrapped in: the line is measured without them, and the mark's width is added.
 */
@Mixin(value = FontRenderer.class, priority = 1200)
public abstract class MixinFontRendererWidth {
    @Shadow public abstract int getStringWidth(String text);
    private boolean lumen$measuring;

    @Inject(method = "getStringWidth", at = @At("HEAD"), cancellable = true)
    private void lumen$decorated(String text, CallbackInfoReturnable<Integer> cir) {
        if (lumen$measuring || Hooks.rawText || text == null) return;
        String s;
        try { s = Hooks.nick(text); } catch (Throwable t) { return; }
        if (s == null) return;
        boolean decorated = s.indexOf(Online.MARK) >= 0 || s.indexOf(Rank.OPEN) >= 0;
        if (!decorated && s.equals(text)) return;
        int marks = 0;
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == Online.MARK) marks++;
            else if (!Rank.reserved(c)) b.append(c);
        }
        boolean raw = Hooks.rawText;
        lumen$measuring = true; Hooks.rawText = true;
        try { cir.setReturnValue(getStringWidth(b.toString()) + marks * (int) Online.MARK_WIDTH); }
        catch (Throwable t) { /* measured the usual way */ }
        finally { Hooks.rawText = raw; lumen$measuring = false; }
    }
}
