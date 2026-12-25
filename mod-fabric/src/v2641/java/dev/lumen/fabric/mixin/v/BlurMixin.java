package dev.lumen.fabric.mixin.v;

import dev.lumen.fabric.Hooks;
import net.minecraft.client.Options;
import net.minecraft.client.renderer.state.OptionsRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Menu Blur must not depend on the game's own "menu background blur" option, which many players set to 0. */
@Mixin(Options.class)
public class BlurMixin {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void lumen$blur(OptionsRenderState state, CallbackInfo ci) { state.menuBackgroundBlurriness = Hooks.blurRadius(state.menuBackgroundBlurriness); }
}
