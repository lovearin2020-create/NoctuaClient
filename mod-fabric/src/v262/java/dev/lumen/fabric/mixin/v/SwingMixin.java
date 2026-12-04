package dev.lumen.fabric.mixin.v;

import dev.lumen.fabric.Hooks;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Slow Hold: your own arm swing lasts longer. Only the animation; clicks and hits are sent as always. */
@Mixin(LivingEntity.class)
public class SwingMixin {
    @Inject(method = "getCurrentSwingDuration", at = @At("RETURN"), cancellable = true)
    private void lumen$swingTicks(CallbackInfoReturnable<Integer> cir) {
        int now = cir.getReturnValue(), want = Hooks.swingTicks(this, now);
        if (want != now) cir.setReturnValue(want);
    }
}
