package dev.lumen.fabric.mixin.v;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The overlay's picture cannot be written to once made in this version, so Hit Color swaps in a new one. */
@Mixin(OverlayTexture.class)
public interface OverlayTextureAccessor {
    @Mutable @Accessor("textureView") void lumen$setView(GpuTextureView view);
}
