package dev.lumen.fabric.mixin.v;

import dev.lumen.fabric.Hooks;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GameRenderer.class)
public class BlurMixin {
    /** Menu Blur must not depend on the game's own "menu background blur" option, which many players set to 0. */
    @org.spongepowered.asm.mixin.injection.Redirect(method = "extractOptions", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Options;getMenuBackgroundBlurriness()I"))
    private int lumen$blur(net.minecraft.client.Options options) { return Hooks.blurRadius(options.getMenuBackgroundBlurriness()); }
}
