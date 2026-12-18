package dev.lumen.fabric.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.lumen.fabric.Lumen;
import dev.lumen.fabric.mods.MenuBlur;
import dev.lumen.fabric.util.Draw;

import java.util.List;

/** Settings of the client itself (the Settings tab), as opposed to settings of one mod. */
public final class Client {
    public static final Setting.Mode theme = new Setting.Mode("Theme", "Dark", "Dark", "Glass");
    public static final Setting.Mode corners = new Setting.Mode("Corners", "Rounded", "Rounded", "Square");
    public static final Setting.Num menuSize = new Setting.Num("Menu Size (%)", 100, 60, 100, 5);
    public static final Setting.Bool blur = new Setting.Bool("Menu Blur", true);
    public static final Setting.Num blurStrength = new Setting.Num("Blur Strength", 5, 1, 10, 1);
    public static final Setting.Mode font = new Setting.Mode("Font", "Smooth", "Smooth", "Minecraft");
    public static final Setting.Bool nameIcon = new Setting.Bool("Noctua Icon Next To Names", true);
    public static final Setting.Bool rankTags = new Setting.Bool("Rank Tags", true);
    public static final Setting.Bool autoUpdate = new Setting.Bool("Auto Update", true);
    /** Enchantment and potion levels as 4 instead of IV. */
    public static final Setting.Bool numerals = new Setting.Bool("Numeric Enchantment Levels", true);
    public static final Setting.Bool packScreen = new Setting.Bool("Noctua Resource Pack Screen", true);
    /** The language of the descriptions. Names of mods and settings are English in both. */
    public static final Setting.Mode language = new Setting.Mode("Language", "English", "English", "\ud55c\uad6d\uc5b4");
    public static final Setting.Key keyMenu = new Setting.Key("Key: Open This Menu", "RSHIFT");
    public static final Setting.Key keyZoom = new Setting.Key("Key: Zoom (hold)", "C");
    public static final Setting.Key keyQuickPlay = new Setting.Key("Key: Quick Play", "G");
    public static final Setting.Key keyWaypointNew = new Setting.Key("Key: New Waypoint", "M");
    public static final Setting.Key keyWaypointList = new Setting.Key("Key: Waypoint List", "N");
    public static final Setting.Key keyKorean = new Setting.Key("Key: Korean / English", "RALT");
    /** Shown in the Settings tab, in this order. */
    public static final List<Setting> shown = List.of(theme, corners, menuSize, blur, blurStrength, font, nameIcon, rankTags, numerals, packScreen, autoUpdate, language, keyMenu, keyZoom, keyQuickPlay, keyKorean, keyWaypointNew, keyWaypointList);
    private static final Setting[] saved = {theme, corners, menuSize, blurStrength, nameIcon, rankTags, numerals, packScreen, autoUpdate, language, keyMenu, keyZoom, keyQuickPlay, keyKorean, keyWaypointNew, keyWaypointList};

    private Client() {}

    private static MenuBlur blurMod() { return Lumen.modules == null ? null : Lumen.modules.get(MenuBlur.class); }

    /** Copies the on/off state of the hidden Menu Blur mod into its switch. */
    public static void sync() {
        MenuBlur m = blurMod();
        if (m != null) blur.value = m.isEnabled();
        font.index = Draw.minecraftFont ? 1 : 0;
    }

    /** Pushes the switches into the things they control. */
    public static void apply() {
        MenuBlur m = blurMod();
        if (m != null && m.isEnabled() != blur.value) m.setEnabled(blur.value);
        Draw.minecraftFont = font.is("Minecraft");
        dev.lumen.fabric.gui.Theme.apply();
    }

    public static void save(JsonObject client) {
        client.addProperty("font", Draw.minecraftFont ? "minecraft" : "smooth");
        for (Setting s : saved) client.add(key(s), s.save());
    }

    public static void load(JsonObject client) {
        try { if (client.has("font")) Draw.minecraftFont = "minecraft".equals(client.get("font").getAsString()); } catch (Throwable ignored) {}
        for (Setting s : saved) {
            JsonElement e = client.get(key(s));
            if (e != null) try { s.load(e); } catch (Throwable ignored) {}
        }
        dev.lumen.fabric.gui.Theme.apply();
    }

    private static String key(Setting s) {
        return s == language ? "language" : s == autoUpdate ? "autoUpdate" : s == numerals ? "numerals" : s == packScreen ? "packScreen" : s == nameIcon ? "nameIcon" : s == rankTags ? "rankTags" : s == theme ? "theme" : s == corners ? "corners" : s == menuSize ? "menuSize" : s == blurStrength ? "blurStrength"
                : s == keyMenu ? "keyMenu" : s == keyZoom ? "keyZoom" : s == keyQuickPlay ? "keyQuickPlay" : s == keyWaypointNew ? "keyWaypointNew" : s == keyWaypointList ? "keyWaypointList" : "keyKorean";
    }
}
