package dev.lumen.fabric.online;

/** A text colour that stands for a place in a rank tag or a gradient name; see {@link Rank#encode}. Put on the game's TextColor by a mixin. */
public interface MovingColor {
    void lumen$moving(int encoded);
}
