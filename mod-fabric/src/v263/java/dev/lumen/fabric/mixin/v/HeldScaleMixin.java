package dev.lumen.fabric.mixin.v;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.lumen.fabric.Hooks;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Slow Hold: the first-person item is scaled right after the game has placed it, so it shrinks where it is. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public class HeldScaleMixin {
    @Inject(method = "applyItemArmTransform", at = @At("HEAD"))
    private void lumen$heldOffset(PoseStack pose, HumanoidArm arm, float equip, CallbackInfo ci) {
        float[] o = Hooks.heldOffset(arm);
        if (o != null) pose.translate(o[0], o[1], 0f);
    }

    @Inject(method = "applyItemArmTransform", at = @At("RETURN"))
    private void lumen$heldScale(PoseStack pose, HumanoidArm arm, float equip, CallbackInfo ci) {
        float s = Hooks.heldScale(arm);
        if (s != 1f) pose.scale(s, s, s);
    }
}
