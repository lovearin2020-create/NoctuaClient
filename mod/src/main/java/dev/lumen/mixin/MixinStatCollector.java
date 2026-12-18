package dev.lumen.mixin;

import dev.lumen.Hooks;
import net.minecraft.util.StatCollector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Enchantment and potion levels as numbers (item tooltips ask for their words here). */
@Mixin(StatCollector.class)
public class MixinStatCollector {
    @Inject(method = "translateToLocal", at = @At("HEAD"), cancellable = true)
    private static void lumen$numeral(String key, CallbackInfoReturnable<String> cir) {
        String n = Hooks.numeral(key);
        if (n != null) cir.setReturnValue(n);
    }
}
