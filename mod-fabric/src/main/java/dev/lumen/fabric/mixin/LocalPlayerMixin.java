package dev.lumen.fabric.mixin;

import dev.lumen.fabric.Hooks;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
public class LocalPlayerMixin {
    /** Drop Guard on 26.2, where the drop key ends up here (26.3 moved it; see GameModeMixin). */
    @Inject(method = "drop", at = @At("HEAD"), cancellable = true, require = 0)
    private void lumen$dropGuard(boolean all, CallbackInfoReturnable<Boolean> cir) {
        if (Hooks.dropGuard((LocalPlayer) (Object) this)) cir.setReturnValue(false);
    }
}
