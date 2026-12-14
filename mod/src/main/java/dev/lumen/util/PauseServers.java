package dev.lumen.util;

import dev.lumen.core.Ko;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.network.NetworkManager;
import net.minecraft.util.ChatComponentText;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** A "Server List" button on the pause menu, so you can hop servers without disconnecting first. */
public class PauseServers {
    private static final int ID = 0x4E0C;
    private static final Minecraft mc = Minecraft.getMinecraft();
    /** The connection you were on when the list was opened; closed the moment you join somewhere else. */
    private NetworkManager old;

    @SubscribeEvent
    public void onInit(GuiScreenEvent.InitGuiEvent.Post e) {
        if (!(e.gui instanceof GuiIngameMenu)) return;
        int bottom = 0, x = e.gui.width / 2 - 100;
        for (GuiButton b : e.buttonList) if (b.yPosition + b.height > bottom) { bottom = b.yPosition + b.height; if (b.width >= 198) x = b.xPosition; }
        e.buttonList.add(new GuiButton(ID, x, bottom + 4, 200, 20, Ko.of("Server List")));
    }

    @SubscribeEvent
    public void onClick(GuiScreenEvent.ActionPerformedEvent.Pre e) {
        if (!(e.gui instanceof GuiIngameMenu) || e.button.id != ID) return;
        e.setCanceled(true);
        old = mc.getNetHandler() == null ? null : mc.getNetHandler().getNetworkManager();
        mc.displayGuiScreen(new GuiMultiplayer(e.gui));
    }

    @SubscribeEvent
    public void onOpen(GuiOpenEvent e) {
        if (!(e.gui instanceof GuiConnecting) || old == null) return;
        NetworkManager was = old; old = null;
        try { if (was.isChannelOpen()) was.closeChannel(new ChatComponentText("Quitting")); } catch (Throwable ignored) {}
    }
}
