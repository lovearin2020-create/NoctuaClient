package dev.lumen.fabric.mixin;

import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.nio.file.Path;

/** Tells the resource pack screen from the data pack one, which is the same class over another folder. */
@Mixin(PackSelectionScreen.class)
public interface PackSelectionScreenAccessor {
    @Accessor("packDir") Path lumen$packDir();
}
