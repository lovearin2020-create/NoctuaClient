package dev.lumen.util;

import dev.lumen.gui.HudEditorScreen;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * The Font setting is for what is on screen while playing. The client's own screens keep the client's font: they are
 * laid out for it, and the game's letters do not survive the sizes those screens use. The HUD editor is the HUD, so it
 * follows the setting, apart from its few labels.
 */
public final class UiFont {
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void before(GuiScreenEvent.DrawScreenEvent.Pre e) {
        Fnt.ui = e.gui != null && e.gui.getClass().getName().startsWith("dev.lumen.") && !(e.gui instanceof HudEditorScreen);
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void after(GuiScreenEvent.DrawScreenEvent.Post e) { Fnt.ui = false; }
}
