package dev.lumen.mixin;

import dev.lumen.Hooks;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiUtilRenderComponents;
import net.minecraft.util.IChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * Chat lines are cut to the width of the chat here, piece by piece, from the text as the server sent it. The Noctua
 * mark and rank tags are only added when a line is drawn, so a line measured with them and cut without them could
 * come out as nothing at all (a line with a name in it that was almost as wide as the chat simply vanished).
 * While a message is being cut, text is measured as sent, and the room is made smaller by what will be added.
 */
@Mixin(GuiUtilRenderComponents.class)
public class MixinSplitText {
    private static boolean lumen$again;

    @Inject(method = "splitText", at = @At("HEAD"), cancellable = true)
    private static void lumen$asSent(IChatComponent component, int maxWidth, FontRenderer font, boolean a, boolean b, CallbackInfoReturnable<List<IChatComponent>> cir) {
        if (!lumen$again && !Hooks.rawText && component != null && font != null) {
            int extra = 0;
            try {
                String text = component.getFormattedText();
                int with = font.getStringWidth(text), without;
                Hooks.rawText = true;
                try { without = font.getStringWidth(text); } finally { Hooks.rawText = false; }
                extra = with - without;
            } catch (Throwable ignored) {}
            if (extra > 0) { // cut it again with that much less room
                lumen$again = true;
                try { cir.setReturnValue(GuiUtilRenderComponents.splitText(component, Math.max(40, maxWidth - extra), font, a, b)); }
                finally { lumen$again = false; Hooks.rawText = false; }
                return;
            }
        }
        Hooks.rawText = true;
    }

    @Inject(method = "splitText", at = @At("RETURN"))
    private static void lumen$asSentEnd(IChatComponent component, int maxWidth, FontRenderer font, boolean a, boolean b, CallbackInfoReturnable<List<IChatComponent>> cir) { Hooks.rawText = false; }
}
