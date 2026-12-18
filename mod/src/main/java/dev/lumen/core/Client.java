package dev.lumen.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.lumen.mods.MenuBlur;
import dev.lumen.util.Fnt;

import java.util.Arrays;
import java.util.List;

/** Settings of the client itself (the Settings tab), as opposed to settings of one mod. */
public final class Client {
    public static final Setting.Mode theme = new Setting.Mode("Theme", "Dark", "Dark", "Glass");
    public static final Setting.Mode corners = new Setting.Mode("Corners", "Rounded", "Rounded", "Square");
    public static final Setting.Num menuSize = new Setting.Num("Menu Size (%)", 100, 60, 100, 5);
    public static final Setting.Bool blur = new Setting.Bool("Menu Blur", false);
    public static final Setting.Num blurStrength = new Setting.Num("Blur Strength", 5, 1, 10, 1);
    public static final Setting.Mode font = new Setting.Mode("Font", "Smooth", "Smooth", "Minecraft");
    public static final Setting.Bool nameIcon = new Setting.Bool("Noctua Icon Next To Names", true);
    /** [EARTH], [ADMIN] and the like in front of the names of players who have a Noctua rank or are staff. */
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
    public static final Setting.Key keyKorean = new Setting.Key("Key: Korean / English", "RALT");
    public static final Setting.Key keyWaypointNew = new Setting.Key("Key: New Waypoint", "M");
    public static final Setting.Key keyWaypointList = new Setting.Key("Key: Waypoint List", "N");
    /** The keys Stats Overlay and /ns look players up with. They belong to this PC, not to a profile. */
    public static final Setting.Text hypixelKey = new Setting.Text("Hypixel API Key", "", 80);
    public static final Setting.Text urchinKey = new Setting.Text("Urchin API Key", "", 80);
    public static final Setting.Text seraphKey = new Setting.Text("Seraph API Key", "", 80);
    /** Players whose Urchin cheater tags this PC does not show, separated by commas. Other tags stay. */
    public static final Setting.Text hideCheatTag = new Setting.Text("Hide Cheater Tag For", "", 120);
    /** Your Hypixel /nick, so your own kills and beds are recognised while it is on. Filled in by itself when the server says it. */
    public static final Setting.Text hypixelNick = new Setting.Text("Hypixel Nick", "", 16);
    public static final Setting.Text[] apiKeys = {hypixelKey, urchinKey, seraphKey};
    private static final String[] apiKeyNames = {"hypixelKey", "urchinKey", "seraphKey"};

    /** Shown in the Settings tab, in this order. Blur strength is fixed by the shader on 1.8.9, so it is saved but not shown. */
    public static final List<Setting> shown = Arrays.<Setting>asList(theme, corners, menuSize, blur, font, nameIcon, rankTags, numerals, packScreen, autoUpdate, language, hypixelKey, urchinKey, seraphKey, hideCheatTag, hypixelNick, keyMenu, keyZoom, keyQuickPlay, keyKorean, keyWaypointNew, keyWaypointList);
    private static final Setting[] saved = {theme, corners, menuSize, blurStrength, nameIcon, rankTags, numerals, packScreen, autoUpdate, language, keyMenu, keyZoom, keyQuickPlay, keyKorean, keyWaypointNew, keyWaypointList};

    private Client() {}

    /** Copies the on/off state of the hidden Menu Blur mod into its switch. */
    public static void sync() {
        if (MenuBlur.INSTANCE != null) blur.value = MenuBlur.INSTANCE.isEnabled();
        font.index = Fnt.minecraft ? 1 : 0;
    }

    /** Pushes the switches into the things they control. */
    public static void apply() {
        if (MenuBlur.INSTANCE != null && MenuBlur.INSTANCE.isEnabled() != blur.value) MenuBlur.INSTANCE.setEnabled(blur.value);
        Fnt.minecraft = font.is("Minecraft");
        dev.lumen.gui.Theme.apply();
    }

    /** @param keys false for a profile file: API keys are never written into one */
    public static void save(JsonObject client, boolean keys) {
        client.addProperty("font", Fnt.minecraft ? "minecraft" : "smooth");
        for (Setting s : saved) client.add(key(s), s.save());
        for (int i = 0; i < apiKeys.length; i++) { if (keys) client.add(apiKeyNames[i], apiKeys[i].save()); else client.remove(apiKeyNames[i]); }
        if (keys) client.add("hideCheatTag", hideCheatTag.save()); else client.remove("hideCheatTag");
        if (keys) client.add("hypixelNick", hypixelNick.save()); else client.remove("hypixelNick");
    }

    /** @param keys false for a profile file: loading a profile leaves your API keys alone */
    public static void load(JsonObject client, boolean keys) {
        if (keys) { JsonElement h = client.get("hypixelNick"); if (h != null) try { hypixelNick.load(h); } catch (Throwable ignored) {} }
        if (keys) { JsonElement h = client.get("hideCheatTag"); if (h != null) try { hideCheatTag.load(h); } catch (Throwable ignored) {} }
        if (keys) for (int i = 0; i < apiKeys.length; i++) {
            JsonElement e = client.get(apiKeyNames[i]);
            if (e != null) try { apiKeys[i].load(e); apiKeys[i].value = apiKeys[i].value.trim(); } catch (Throwable ignored) {}
        }
        load(client);
    }

    /** Before 2.16 the keys were Stats Overlay settings: they are taken over once, and no longer kept there. */
    public static void adopt(JsonObject root, boolean take) {
        try {
            JsonObject s = root.getAsJsonObject("Stats Overlay").getAsJsonObject("settings");
            Setting.Text[] to = {hypixelKey, urchinKey};
            String[] old = {"Hypixel API Key", "Urchin API Key"};
            for (int i = 0; i < old.length; i++) {
                JsonElement e = s.get(old[i]);
                if (e == null) continue;
                if (take && to[i].value.trim().isEmpty()) try { to[i].load(e); to[i].value = to[i].value.trim(); } catch (Throwable ignored) {}
                s.remove(old[i]);
            }
        } catch (Throwable ignored) {}
    }

    /** True when that player's cheater tags are not to be shown on this PC. */
    public static boolean hidesCheatTag(String player) {
        if (player == null || hideCheatTag.value.trim().isEmpty()) return false;
        for (String n : hideCheatTag.value.split("[,\\s]+")) if (n.equalsIgnoreCase(player.trim())) return true;
        return false;
    }

    /** How many of the keys are filled in. */
    public static int keysSet() { int n = 0; for (Setting.Text k : apiKeys) if (!k.value.trim().isEmpty()) n++; return n; }

    private static void load(JsonObject client) {
        try { if (client.has("font")) Fnt.minecraft = "minecraft".equals(client.get("font").getAsString()); } catch (Throwable ignored) {}
        for (Setting s : saved) {
            JsonElement e = client.get(key(s));
            if (e != null) try { s.load(e); } catch (Throwable ignored) {}
        }
        dev.lumen.gui.Theme.apply();
    }

    private static String key(Setting s) {
        return s == language ? "language" : s == autoUpdate ? "autoUpdate" : s == numerals ? "numerals" : s == packScreen ? "packScreen" : s == nameIcon ? "nameIcon" : s == rankTags ? "rankTags" : s == theme ? "theme" : s == corners ? "corners" : s == menuSize ? "menuSize" : s == blurStrength ? "blurStrength"
                : s == keyMenu ? "keyMenu" : s == keyZoom ? "keyZoom" : s == keyQuickPlay ? "keyQuickPlay" : s == keyWaypointNew ? "keyWaypointNew" : s == keyWaypointList ? "keyWaypointList" : "keyKorean";
    }
}
