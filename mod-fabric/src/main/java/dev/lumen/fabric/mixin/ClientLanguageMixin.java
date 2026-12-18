package dev.lumen.fabric.mixin;

import dev.lumen.fabric.core.Client;
import net.minecraft.client.resources.language.ClientLanguage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Enchantment and potion levels as numbers: "enchantment.level.4" is 4, not IV. */
@Mixin(ClientLanguage.class)
public class ClientLanguageMixin {
    @Inject(method = "getOrDefault", at = @At("HEAD"), cancellable = true)
    private void lumen$numeral(String key, String fallback, CallbackInfoReturnable<String> cir) {
        if (key == null || !Client.numerals.value) return;
        try {
            if (key.startsWith("enchantment.level.")) cir.setReturnValue(String.valueOf(Integer.parseInt(key.substring(18))));
            else if (key.startsWith("potion.potency.")) { int n = Integer.parseInt(key.substring(15)); if (n > 0) cir.setReturnValue(String.valueOf(n + 1)); }
        } catch (NumberFormatException ignored) {}
    }
}
