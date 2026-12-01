package dev.lumen.mixin;

import dev.lumen.Hooks;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.item.EntityItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityPlayerSP.class)
public abstract class MixinEntityPlayerSP {
    /** Drop Guard: the drop key does nothing while a guarded weapon is in hand. */
    @Inject(method = "dropOneItem", at = @At("HEAD"), cancellable = true)
    private void lumen$dropGuard(boolean all, CallbackInfoReturnable<EntityItem> cir) {
        if (Hooks.dropGuard((EntityPlayerSP) (Object) this)) cir.setReturnValue(null);
    }
}
