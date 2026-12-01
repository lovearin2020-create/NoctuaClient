package dev.lumen.mixin;

import dev.lumen.Hooks;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.util.EnumFacing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Working out which chunks are visible copied the list of six directions once per chunk, every frame. */
@Mixin(RenderGlobal.class)
public abstract class MixinRenderGlobal {
    @Redirect(method = "setupTerrain", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/EnumFacing;values()[Lnet/minecraft/util/EnumFacing;"), require = 0)
    private EnumFacing[] lumen$faces() { return Hooks.FACES; }
}
