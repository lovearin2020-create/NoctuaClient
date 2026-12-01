package dev.lumen.fabric.mixin;

import dev.lumen.fabric.util.Draw;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(GuiGraphicsExtractor.class)
public class GuiGraphicsMixin {
    /** Lets Draw hand over a stack of rows as one piece in place of the plain rectangle covering the same area. */
    @ModifyArg(method = "innerFill", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/state/gui/GuiRenderState;addGuiElement(Lnet/minecraft/client/renderer/state/gui/GuiElementRenderState;)V"))
    private GuiElementRenderState lumen$pieces(GuiElementRenderState plain) { return Draw.swap(plain); }
}
