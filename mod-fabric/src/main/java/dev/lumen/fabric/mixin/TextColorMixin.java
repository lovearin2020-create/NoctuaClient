package dev.lumen.fabric.mixin;

import dev.lumen.fabric.online.MovingColor;
import dev.lumen.fabric.online.Rank;
import net.minecraft.network.chat.TextColor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The letters of rank tags and gradient names carry a colour that is worked out anew each time it is asked for, so it moves. */
@Mixin(TextColor.class)
public class TextColorMixin implements MovingColor {
    /** 0 for an ordinary colour. */
    @Unique private int lumen$moving;

    @Override public void lumen$moving(int encoded) { lumen$moving = encoded; }

    @Inject(method = "getValue", at = @At("HEAD"), cancellable = true)
    private void lumen$moving(CallbackInfoReturnable<Integer> cir) {
        if (lumen$moving != 0) cir.setReturnValue(Rank.decode(lumen$moving, System.currentTimeMillis()));
    }
}
