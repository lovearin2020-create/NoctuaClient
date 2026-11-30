package dev.lumen.mixin;

import dev.lumen.Hooks;
import net.minecraft.client.gui.GuiPlayerTabOverlay;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.IChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiPlayerTabOverlay.class)
public abstract class MixinGuiPlayerTabOverlay {
    @Shadow private IChatComponent header;
    @Shadow private IChatComponent footer;
    private IChatComponent lumen$header, lumen$footer;
    private boolean lumen$hidden;

    @Inject(method = "drawPing", at = @At("HEAD"), cancellable = true)
    private void lumen$ping(int columnWidth, int x, int y, NetworkPlayerInfo info, CallbackInfo ci) {
        if (Hooks.tabPing(columnWidth, x, y, info)) ci.cancel();
    }

    /** Stats Overlay's own tab list, with stats beside each name, when it is switched on and a Bed Wars game is running. */
    @Inject(method = "renderPlayerlist", at = @At("HEAD"), cancellable = true)
    private void lumen$stats(int width, Scoreboard scoreboard, ScoreObjective objective, CallbackInfo ci) {
        if (Hooks.tabStats(width, scoreboard, objective, header, footer)) ci.cancel();
    }

    @org.spongepowered.asm.mixin.injection.Redirect(method = "renderPlayerlist", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiPlayerTabOverlay;drawRect(IIIII)V"))
    private void lumen$rect(int l, int t, int r, int b, int color) { Hooks.tabRect(l, t, r, b, color); }

    @Inject(method = "renderPlayerlist", at = @At("HEAD"))
    private void lumen$hide(int width, Scoreboard scoreboard, ScoreObjective objective, CallbackInfo ci) {
        lumen$header = header; lumen$footer = footer; lumen$hidden = true;
        if (Hooks.tabHideHeader()) header = null;
        if (Hooks.tabHideFooter()) footer = null;
    }

    @Inject(method = "renderPlayerlist", at = @At("RETURN"))
    private void lumen$restore(int width, Scoreboard scoreboard, ScoreObjective objective, CallbackInfo ci) {
        if (!lumen$hidden) return;
        lumen$hidden = false;
        header = lumen$header; footer = lumen$footer;
    }
}
