package dev.lumen.fabric.cosmetics;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * How one player's wings are moving. Wings beat faster and wider in the air; switching speed outright the
 * moment the feet leave the ground made the beat jump to another place in its cycle on every jump. Here the
 * change is eased in, and the faster beat is added on to where the wing already is.
 */
public final class WingMotion {
    private static final Map<Object, WingMotion> ALL = new WeakHashMap<Object, WingMotion>();

    private float lastAge = Float.NaN;
    /** Ticks of "air time" so far, eased, so a beat that runs m times faster in the air is at age + (m - 1) * extra. */
    private float extra;
    /** 0 on the ground, 1 in the air, moving between the two over a few ticks. */
    private float air;

    /** The motion for that player (any object that stays the same for them), brought up to this moment. */
    public static WingMotion of(Object who, float age, boolean airborne) {
        WingMotion m;
        synchronized (ALL) {
            m = ALL.get(who);
            if (m == null) { if (ALL.size() > 512) ALL.clear(); m = new WingMotion(); ALL.put(who, m); }
        }
        m.advance(age, airborne);
        return m;
    }

    void advance(float age, boolean airborne) {
        float d = age - lastAge;
        float target = airborne ? 1f : 0f;
        if (Float.isNaN(d) || d < 0 || d > 40) { d = 0; air = target; } // first sight, or the player was away
        air += (target - air) * (1f - (float) Math.exp(-d / 4f));
        extra += air * d;
        lastAge = age;
    }

    /** The beat's clock: runs at the normal rate on the ground and {@code airSpeed} times that in the air. */
    public float time(float age, float airSpeed) { return age + (airSpeed - 1f) * extra; }

    /** A size that is {@code ground} standing and {@code inAir} flying. */
    public float size(float ground, float inAir) { return ground + (inAir - ground) * air; }
}
