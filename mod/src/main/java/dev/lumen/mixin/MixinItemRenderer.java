package dev.lumen.mixin;

import dev.lumen.Hooks;
import net.minecraft.client.renderer.ItemRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemRenderer.class)
public abstract class MixinItemRenderer {
    @Inject(method = "renderItemInFirstPerson", at = @At("HEAD"))
    private void lumen$firstPerson(float partialTicks, CallbackInfo ci) { Hooks.firstPersonStart(partialTicks); }

    @ModifyVariable(method = "transformFirstPersonItem", at = @At("HEAD"), ordinal = 1, argsOnly = true)
    private float lumen$swing(float swingProgress) { return Hooks.swingProgress(swingProgress); }

    /** Slow Hold: the held item is moved before the game places it, so X is across the screen and Y is up. */
    @Inject(method = "transformFirstPersonItem", at = @At("HEAD"))
    private void lumen$heldOffset(float equipProgress, float swingProgress, CallbackInfo ci) {
        float x = Hooks.heldX(), y = Hooks.heldY();
        if (x != 0f || y != 0f) net.minecraft.client.renderer.GlStateManager.translate(x, y, 0f);
    }

    /** Slow Hold: the held item is scaled after the game has placed it, so it shrinks where it is. */
    @Inject(method = "transformFirstPersonItem", at = @At("RETURN"))
    private void lumen$heldScale(float equipProgress, float swingProgress, CallbackInfo ci) {
        float s = Hooks.heldScale();
        if (s != 1f) net.minecraft.client.renderer.GlStateManager.scale(s, s, s);
    }

    @Inject(method = "renderFireInFirstPerson", at = @At("HEAD"))
    private void lumen$firePre(float partialTicks, CallbackInfo ci) { Hooks.firePre(); }

    @Inject(method = "renderFireInFirstPerson", at = @At("RETURN"))
    private void lumen$firePost(float partialTicks, CallbackInfo ci) { Hooks.firePost(); }
}
