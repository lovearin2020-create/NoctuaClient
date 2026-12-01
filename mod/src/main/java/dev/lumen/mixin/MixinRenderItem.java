package dev.lumen.mixin;

import dev.lumen.Hooks;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.client.resources.model.IBakedModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderItem.class)
public abstract class MixinRenderItem {
    @Inject(method = "renderEffect", at = @At("HEAD"), cancellable = true)
    private void lumen$glint(IBakedModel model, CallbackInfo ci) { if (Hooks.noGlint()) ci.cancel(); }

    /** An item's shape is replayed from a ready-made drawing; see {@link dev.lumen.perf.ItemCache}. */
    @Inject(method = "renderModel(Lnet/minecraft/client/resources/model/IBakedModel;ILnet/minecraft/item/ItemStack;)V", at = @At("HEAD"), cancellable = true)
    private void lumen$fast(IBakedModel model, int color, net.minecraft.item.ItemStack stack, CallbackInfo ci) {
        if (Hooks.fastItems() && dev.lumen.perf.ItemCache.draw(model, color, stack)) ci.cancel();
    }

    @Inject(method = "renderModel(Lnet/minecraft/client/resources/model/IBakedModel;ILnet/minecraft/item/ItemStack;)V", at = @At("RETURN"))
    private void lumen$fastEnd(IBakedModel model, int color, net.minecraft.item.ItemStack stack, CallbackInfo ci) { dev.lumen.perf.ItemCache.end(); }
}
