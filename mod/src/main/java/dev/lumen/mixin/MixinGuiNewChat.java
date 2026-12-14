package dev.lumen.mixin;

import dev.lumen.Hooks;
import dev.lumen.util.ChatAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.MathHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(GuiNewChat.class)
public abstract class MixinGuiNewChat implements ChatAccess {
    @Shadow @Final private Minecraft mc;
    @Shadow @Final private List<ChatLine> chatLines;
    @Shadow @Final private List<ChatLine> drawnChatLines;
    @Shadow private int scrollPos;
    @Shadow public abstract boolean getChatOpen();
    @Shadow public abstract float getChatScale();
    @Shadow public abstract int getChatWidth();
    @Shadow public abstract int getLineCount();

    @ModifyConstant(method = "setChatLine", constant = @Constant(intValue = 100))
    private int lumen$history(int original) { return Hooks.chatHistory(original); }

    @Redirect(method = "drawChat", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiNewChat;drawRect(IIIII)V", ordinal = 0))
    private void lumen$background(int left, int top, int right, int bottom, int color) {
        if (!Hooks.chatNoBackground()) Gui.drawRect(left, top, right, bottom, color);
    }

    @Inject(method = "printChatMessage", at = @At("HEAD"), cancellable = true)
    private void lumen$compact(IChatComponent c, CallbackInfo ci) {
        if (Hooks.chatPrint((GuiNewChat) (Object) this, c)) ci.cancel();
    }

    /** How far the chat is drawn from where vanilla puts it, in GUI pixels. Other mods move it (up, to clear the hearts). */
    private float lumen$shiftX, lumen$shiftY;
    private static final java.nio.FloatBuffer lumen$matrix = org.lwjgl.BufferUtils.createFloatBuffer(16);

    @Inject(method = "drawChat", at = @At("HEAD"))
    private void lumen$where(int updateCounter, CallbackInfo ci) {
        if (!getChatOpen()) return; // only clicks need it
        try {
            lumen$matrix.clear();
            org.lwjgl.opengl.GL11.glGetFloat(org.lwjgl.opengl.GL11.GL_MODELVIEW_MATRIX, lumen$matrix);
            float sx = lumen$matrix.get(0), sy = lumen$matrix.get(5);
            if (Math.abs(sx - 1f) > 0.001f || Math.abs(sy - 1f) > 0.001f) { lumen$shiftX = lumen$shiftY = 0; return; }
            lumen$shiftX = lumen$matrix.get(12);
            lumen$shiftY = lumen$matrix.get(13) - (new ScaledResolution(mc).getScaledHeight() - 48);
        } catch (Throwable t) { lumen$shiftX = lumen$shiftY = 0; }
    }

    private int lumen$x;
    /** The drawn line under the mouse, with {@link #lumen$x} set to how far into it. */
    private ChatLine lumen$lineAt(int mouseX, int mouseY) {
        if (!getChatOpen()) return null;
        int sf = new ScaledResolution(mc).getScaleFactor();
        float cs = getChatScale();
        int x = MathHelper.floor_float((mouseX / sf - 3 - lumen$shiftX) / cs), y = MathHelper.floor_float((mouseY / sf - 27 + lumen$shiftY) / cs);
        if (x < 0 || y < 0) return null;
        int shown = Math.min(getLineCount(), drawnChatLines.size());
        int fh = mc.fontRendererObj.FONT_HEIGHT;
        if (x > MathHelper.floor_float(getChatWidth() / cs) || y >= fh * shown + shown) return null;
        int idx = y / fh + scrollPos;
        if (idx < 0 || idx >= drawnChatLines.size()) return null;
        lumen$x = x;
        return drawnChatLines.get(idx);
    }

    private static final java.util.regex.Pattern lumen$NAME = java.util.regex.Pattern.compile("\\w{3,16}");
    private static final java.util.regex.Pattern lumen$SENDER = java.util.regex.Pattern.compile("(\\w{3,16})(?: \\[[^\\]]{1,12}\\])?: ");

    private int lumen$width(String decorated, int end) {
        int marks = 0;
        StringBuilder b = new StringBuilder(end);
        for (int i = 0; i < end; i++) {
            char c = decorated.charAt(i);
            if (c == dev.lumen.online.Online.MARK) marks++;
            else if (!dev.lumen.online.Rank.reserved(c)) b.append(c);
        }
        boolean raw = Hooks.rawText;
        Hooks.rawText = true;
        try { return mc.fontRendererObj.getStringWidth(b.toString()) + marks * (int) dev.lumen.online.Online.MARK_WIDTH; }
        finally { Hooks.rawText = raw; }
    }

    public String lumen$nameAt(int mouseX, int mouseY) {
        ChatLine line = lumen$lineAt(mouseX, mouseY);
        if (line == null) return null;
        String s = Hooks.nick(line.getChatComponent().getFormattedText()); // as it is drawn, rank tags included
        int at = -1;
        for (int i = 1; i <= s.length(); i++) if (lumen$width(s, i) > lumen$x) { at = i - 1; break; }
        if (at >= 0 && lumen$word(s, at)) {
            int a = at, z = at + 1;
            while (a > 0 && lumen$word(s, a - 1)) a--;
            while (z < s.length() && lumen$word(s, z)) z++;
            String w = s.substring(a, z);
            String flat = net.minecraft.util.EnumChatFormatting.getTextWithoutFormattingCodes(s.substring(0, a)), rest = net.minecraft.util.EnumChatFormatting.getTextWithoutFormattingCodes(s.substring(z));
            boolean label = flat != null && flat.endsWith("[") || rest != null && (rest.startsWith("]") || rest.startsWith("+") || rest.startsWith(" >")); // a rank, a guild tag, "Guild >"
            if (!label && lumen$NAME.matcher(w).matches() && !w.matches("\\d+")) return w;
        }
        String plain = net.minecraft.util.EnumChatFormatting.getTextWithoutFormattingCodes(lumen$whole(line));
        java.util.regex.Matcher m = lumen$SENDER.matcher(plain == null ? "" : plain);
        return m.find() ? m.group(1) : null;
    }

    /** A letter of a word: not a colour code's letter, and not one of the marks a rank tag is wrapped in. */
    private static boolean lumen$word(String s, int i) {
        char c = s.charAt(i);
        if (!(c == '_' || (c >= '0' && c <= '9') || (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z'))) return false;
        return i == 0 || s.charAt(i - 1) != '\u00a7';
    }

    private String lumen$whole(ChatLine line) {
        String part = line.getChatComponent().getUnformattedText();
        for (ChatLine full : chatLines) {
            if (full.getUpdatedCounter() != line.getUpdatedCounter() || full.getChatLineID() != line.getChatLineID()) continue;
            String text = full.getChatComponent().getUnformattedText();
            if (text.contains(part.trim())) return text;
        }
        return part;
    }

    public String lumen$messageAt(int mouseX, int mouseY) {
        ChatLine line = lumen$lineAt(mouseX, mouseY);
        if (line == null) return null;
        String part = line.getChatComponent().getUnformattedText();
        for (ChatLine full : chatLines) {
            if (full.getUpdatedCounter() != line.getUpdatedCounter() || full.getChatLineID() != line.getChatLineID()) continue;
            String text = full.getChatComponent().getUnformattedText();
            if (text.contains(part.trim())) return text;
        }
        return part;
    }
}
