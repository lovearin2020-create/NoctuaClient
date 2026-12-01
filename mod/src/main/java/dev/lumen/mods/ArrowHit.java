package dev.lumen.mods;

import dev.lumen.core.HudModule;
import dev.lumen.core.Setting;
import dev.lumen.util.Fnt;
import dev.lumen.util.R;
import dev.lumen.util.Util;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** After a bow hit the server says in chat how much health the other player has left; this keeps it on screen. */
public class ArrowHit extends HudModule {
    private static final Pattern LINE = Pattern.compile("^(\\w{1,16}) is on ([0-9]+(?:\\.[0-9]+)?) HP!?$");
    private final Setting.Num stay = num("Stay For (seconds)", 4, 1, 10, 0.5);
    private final Setting.Bool hideChat = bool("Hide The Chat Line", false);
    private String name;
    private float hp;
    private long at;

    public ArrowHit() { super("Arrow Hit", "Health of the player your arrow just hit (from the server's chat line).", CENTER, 0, CENTER, 34); optionalBackground(); }

    public float width() { return 124; }
    public float height() { return 14; }
    protected boolean showing(boolean editing) { return editing || (name != null && System.currentTimeMillis() - at <= (long) (stay.value * 1000)); }

    @SubscribeEvent
    public void onChat(ClientChatReceivedEvent e) {
        if (e.type == 2 || e.message == null) return;
        Matcher m = LINE.matcher(Util.strip(e.message.getUnformattedText()).trim());
        if (!m.matches()) return;
        try { hp = Float.parseFloat(m.group(2)); } catch (NumberFormatException ex) { return; }
        name = m.group(1);
        at = System.currentTimeMillis();
        if (hideChat.on()) e.setCanceled(true);
    }

    public void draw(boolean editing) {
        String n = editing ? "Player" : name;
        float h = editing ? 12.5f : hp;
        if (n == null) return;
        int c = h > 12 ? 0xFF4ADE80 : h > 6 ? 0xFFFFC83D : 0xFFFF5A5A;
        String right = String.format("%.1f", h) + " ❤";
        if (lumen()) {
            float rw = Fnt.widthB(right, 8);
            Fnt.draw(Fnt.fit(n, 8, 124 - rw - 12), 4, mid(0, 14, 8), 8, 0xFFFFFFFF);
            Fnt.drawB(right, 124 - 4 - rw, mid(0, 14, 8), 8, c);
            return;
        }
        int rw = mc.fontRendererObj.getStringWidth(right);
        R.mcText(mc.fontRendererObj.trimStringToWidth(n, 124 - rw - 10), 3, 3, 0xFFFFFFFF, true);
        R.mcText(right, 124 - 3 - rw, 3, c, true);
    }
}
