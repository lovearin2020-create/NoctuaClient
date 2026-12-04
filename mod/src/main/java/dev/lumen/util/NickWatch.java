package dev.lumen.util;

import dev.lumen.core.Client;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Hypixel's /nick: while it is on, chat names you by the nick, so anything that looks for your own name in a
 * chat line (Session Stats, your kill and bed messages) has to know it. It is taken from what the server says
 * when you set it, from your own tab entry when that carries it, or from the Hypixel Nick setting.
 */
public class NickWatch {
    private static final Minecraft mc = Minecraft.getMinecraft();
    private static final Pattern SET = Pattern.compile("(?i)^You (?:are|have been) (?:now |currently )?nicked as (\\w{1,16})[.!]?$");
    private static final Pattern RESET = Pattern.compile("(?i)^Your nick(?:name)? has been (?:reset|removed|cleared)[.!]?$");
    /** A nick seen on your own tab entry; kept apart from the setting so it never overwrites what you typed. */
    private static volatile String seen = "";
    private int ticks;

    /** The nick in use, "" when there is none. */
    public static String nick() {
        String typed = Client.hypixelNick.value.trim();
        return !typed.isEmpty() ? typed : seen;
    }

    /** True for your real name and for your nick. */
    public static boolean isMe(String name) {
        if (name == null || name.isEmpty() || mc.thePlayer == null) return false;
        return name.equalsIgnoreCase(mc.thePlayer.getName()) || name.equalsIgnoreCase(nick());
    }

    /** What a chat line means for the nick: the new nick, "" for a reset, null for any other line. */
    public static String read(String line) {
        Matcher m = SET.matcher(line);
        if (m.matches()) return m.group(1);
        return RESET.matcher(line).matches() ? "" : null;
    }

    @SubscribeEvent
    public void onChat(ClientChatReceivedEvent e) {
        if (e.type == 2 || !Util.onHypixel()) return;
        String got = read(Util.strip(e.message.getUnformattedText()).trim());
        if (got == null || got.equals(Client.hypixelNick.value.trim())) return;
        Client.hypixelNick.value = got;
        if (got.isEmpty()) seen = "";
        dev.lumen.core.Config.save();
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || ++ticks % 40 != 0 || mc.thePlayer == null || mc.getNetHandler() == null || !Util.onHypixel()) return;
        for (NetworkPlayerInfo i : new java.util.ArrayList<NetworkPlayerInfo>(mc.getNetHandler().getPlayerInfoMap())) {
            if (i.getGameProfile() == null || !mc.thePlayer.getUniqueID().equals(i.getGameProfile().getId())) continue;
            String n = i.getGameProfile().getName();
            seen = n != null && n.matches("\\w{1,16}") && !n.equalsIgnoreCase(mc.thePlayer.getName()) ? n : "";
            return;
        }
    }
}
