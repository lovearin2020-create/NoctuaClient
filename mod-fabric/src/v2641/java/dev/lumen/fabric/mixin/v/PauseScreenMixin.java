package dev.lumen.fabric.mixin.v;

import dev.lumen.fabric.core.Ko;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A "Server List" button under Disconnect, so you can hop servers straight from the pause menu. */
@Mixin(PauseScreen.class)
public abstract class PauseScreenMixin extends Screen {
    protected PauseScreenMixin() { super(Component.empty()); }

    @Inject(method = "init", at = @At("TAIL"))
    private void lumen$servers(CallbackInfo ci) {
        // this version keeps no handle on the Disconnect button: it is found by its label
        String label = net.minecraft.network.chat.CommonComponents.disconnectButtonLabel(minecraft.isLocalServer()).getString();
        net.minecraft.client.gui.components.AbstractWidget d = null;
        for (net.minecraft.client.gui.components.events.GuiEventListener c : children())
            if (c instanceof net.minecraft.client.gui.components.AbstractWidget w && label.equals(w.getMessage().getString())) d = w;
        if (d == null) return; // the menu is hidden (F3+Esc)
        final net.minecraft.client.gui.components.AbstractWidget at = d;
        addRenderableWidget(Button.builder(Component.literal(Ko.of("Server List")), b -> minecraft.gui.setScreen(new JoinMultiplayerScreen(this)))
                .bounds(at.getX(), at.getY() + at.getHeight() + 4, at.getWidth(), 20).build());
    }
}
