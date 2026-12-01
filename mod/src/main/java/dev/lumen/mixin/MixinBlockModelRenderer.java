package dev.lumen.mixin;

import dev.lumen.Hooks;
import net.minecraft.client.renderer.BlockModelRenderer;
import net.minecraft.util.EnumFacing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The game copies the list of six directions for every block it builds; one shared copy does. */
@Mixin(BlockModelRenderer.class)
public abstract class MixinBlockModelRenderer {
    @Redirect(method = {"renderModelAmbientOcclusion", "renderModelStandard", "fillQuadBounds"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/EnumFacing;values()[Lnet/minecraft/util/EnumFacing;"), require = 0)
    private EnumFacing[] lumen$faces() { return Hooks.FACES; }
}
