package dev.lumen.mixin;

import dev.lumen.Hooks;
import net.minecraft.client.resources.I18n;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The potion list in the inventory asks for its level words here. */
@Mixin(I18n.class)
public class MixinI18n {
    @Inject(method = "format", at = @At("HEAD"), cancellable = true)
    private static void lumen$numeral(String key, Object[] args, CallbackInfoReturnable<String> cir) {
        String n = Hooks.numeral(key);
        if (n != null) cir.setReturnValue(n);
    }
}
