package dev.lumen.mixin;

import dev.lumen.Hooks;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityLivingBase.class)
public abstract class MixinEntityLivingBase {
    /** Clean View: skip spawning your own potion swirls while in first person. */
    @Redirect(method = "updatePotionEffects", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;spawnParticle(Lnet/minecraft/util/EnumParticleTypes;DDDDDD[I)V"))
    private void lumen$potionParticles(World world, EnumParticleTypes type, double x, double y, double z, double dx, double dy, double dz, int[] args) {
        if (!Hooks.hideOwnPotionParticles(this)) world.spawnParticle(type, x, y, z, dx, dy, dz, args);
    }

    /** Slow Hold: your own arm swing lasts longer. Only the animation; clicks and hits are sent as always. */
    @Inject(method = "getArmSwingAnimationEnd", at = @At("RETURN"), cancellable = true)
    private void lumen$swingTicks(CallbackInfoReturnable<Integer> cir) {
        int now = cir.getReturnValue(), want = Hooks.swingTicks(this, now);
        if (want != now) cir.setReturnValue(want);
    }
}
