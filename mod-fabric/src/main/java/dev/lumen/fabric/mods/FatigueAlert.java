package dev.lumen.fabric.mods;

import dev.lumen.fabric.core.*;
import dev.lumen.fabric.util.*;

import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/** Tells you the moment Mining Fatigue lands on you. */
public class FatigueAlert extends HudModule {
    private final Setting.Bool sound = bool("Sound", true);
    private final Setting.Num stay = num("Stay For (seconds)", 3, 1, 10, 0.5);
    private final Setting.Col color = col("Text Color", 0xFFFF5A5A);
    private boolean had;
    private long since;

    public FatigueAlert() { super("Fatigue Alert", "Warns you when Mining Fatigue hits you (a Bed Wars trap).", CENTER, -65, START, 60); }

    protected boolean hasLumenStyle() { return false; }
    public float width() { return 130; }
    public float height() { return 30; }
    protected boolean showing(boolean editing) { return editing || (had && System.currentTimeMillis() - since <= (long) (stay.value * 1000)); }

    @Override
    public void onTick() {
        if (mc.player == null) { had = false; return; }
        boolean has = mc.player.hasEffect(MobEffects.MINING_FATIGUE);
        if (has && !had) {
            since = System.currentTimeMillis();
            if (sound.on()) {
                mc.getSoundManager().play(dev.lumen.fabric.compat.Compat.uiSound(SoundEvents.NOTE_BLOCK_PLING, 0.6f));
                mc.getSoundManager().play(dev.lumen.fabric.compat.Compat.uiSound(SoundEvents.NOTE_BLOCK_BASS, 0.6f));
            }
        }
        had = has;
    }

    public void draw(boolean editing) {
        if (!showing(editing)) return;
        long age = editing ? 1000 : System.currentTimeMillis() - since;
        float a = age < 150 ? age / 150f : 1f;
        float pulse = 0.75f + 0.25f * (float) Math.abs(Math.sin(age / 180.0));
        Draw.uiCenterB("MINING FATIGUE", 65.6f, 3.6f, 15, Draw.alpha(0xFF000000, 0.55f * a));
        Draw.uiCenterB("MINING FATIGUE", 65, 3, 15, Draw.alpha(color.get(), a * pulse));
        MobEffectInstance pe = mc.player == null ? null : mc.player.getEffect(MobEffects.MINING_FATIGUE);
        String left = pe != null ? String.format("%.0fs", pe.getDuration() / 20f) : editing ? "12s" : "";
        if (!left.isEmpty()) Draw.uiCenter(left, 65, 20, 8, Draw.alpha(0xFFFFFFFF, 0.85f * a));
    }
}
