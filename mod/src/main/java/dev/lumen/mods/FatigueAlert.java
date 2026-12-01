package dev.lumen.mods;

import dev.lumen.core.Category;
import dev.lumen.core.Module;
import dev.lumen.core.Setting;
import dev.lumen.util.Fnt;
import dev.lumen.util.R;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Tells you the moment Mining Fatigue lands on you (in Bed Wars: you walked into a trap). */
public class FatigueAlert extends Module {
    private final Setting.Bool sound = bool("Sound", true);
    private final Setting.Bool text = bool("Show Text", true);
    private final Setting.Num stay = num("Stay For (seconds)", 3, 1, 10, 0.5);
    private final Setting.Col color = col("Text Color", 0xFFFF5A5A);
    private boolean had;
    private long since;

    public FatigueAlert() { super("Fatigue Alert", "Warns you when Mining Fatigue hits you (a Bed Wars trap).", Category.HUD); }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        if (mc.thePlayer == null) { had = false; return; }
        boolean has = mc.thePlayer.isPotionActive(Potion.digSlowdown);
        if (has && !had) {
            since = System.currentTimeMillis();
            if (sound.on()) { mc.thePlayer.playSound("note.pling", 1f, 0.6f); mc.thePlayer.playSound("note.bass", 1f, 0.6f); }
        }
        had = has;
    }

    @SubscribeEvent
    public void onOverlay(RenderGameOverlayEvent.Post e) {
        if (e.type != RenderGameOverlayEvent.ElementType.TEXT || !text.on() || mc.thePlayer == null || !had) return;
        long age = System.currentTimeMillis() - since;
        if (age > (long) (stay.value * 1000)) return;
        PotionEffect pe = mc.thePlayer.getActivePotionEffect(Potion.digSlowdown);
        float a = age < 150 ? age / 150f : 1f;
        float pulse = 0.75f + 0.25f * (float) Math.abs(Math.sin(age / 180.0));
        float cx = e.resolution.getScaledWidth() / 2f, y = e.resolution.getScaledHeight() * 0.28f;
        Fnt.centerB("MINING FATIGUE", cx + 0.6f, y + 0.6f, 16, R.alpha(0xFF000000, 0.55f * a));
        Fnt.centerB("MINING FATIGUE", cx, y, 16, R.alpha(color.get(), a * pulse));
        if (pe != null) Fnt.center(String.format("%.0fs", pe.getDuration() / 20f), cx, y + 18, 9, R.alpha(0xFFFFFFFF, 0.85f * a));
        R.reset();
    }
}
