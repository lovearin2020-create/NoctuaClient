package dev.lumen.mods;

import dev.lumen.core.Category;
import dev.lumen.core.Module;
import dev.lumen.core.Setting;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.entity.player.EntityPlayer;
import org.lwjgl.opengl.Display;

import java.util.Random;

/** Frame-rate oriented tweaks in the spirit of Patcher. All of them only skip client-side rendering work. */
public class Performance extends Module {
    public static Performance INSTANCE;
    private final Setting.Num entityDist = num("Mob Render Distance", 64, 16, 128, 8);
    private final Setting.Num playerDist = num("Player Render Distance", 96, 32, 160, 8);
    private final Setting.Num itemDist = num("Dropped Item Render Distance", 32, 8, 96, 8);
    private final Setting.Num standDist = num("Armor Stand Render Distance", 48, 8, 128, 8);
    private final Setting.Num tileDist = num("Chest / Sign / Skull Render Distance", 48, 16, 96, 8);
    private final Setting.Num particles = num("Particles %", 100, 0, 100, 10);
    private final Setting.Num unfocused = num("FPS While Unfocused", 15, 5, 60, 5);
    public final Setting.Bool noGlErrors = bool("Skip OpenGL Error Checks", true);
    public final Setting.Bool noGlint = bool("Disable Enchantment Glint", false);
    public final Setting.Bool fastText = bool("Fast Text", true);
    public final Setting.Bool fastItems = bool("Fast Items", true);
    public final Setting.Bool priority = bool("Game Priority (Windows)", true);
    /** OptiFine swaps item textures while it draws them, which a ready-made drawing would skip. */
    public static final boolean OPTIFINE = net.minecraftforge.fml.client.FMLClientHandler.instance().hasOptifine();
    private final Random rng = new Random();

    public Performance() {
        super("Performance", "Render-distance culling and other FPS tweaks.", Category.PERFORMANCE);
        INSTANCE = this;
    }

    @net.minecraftforge.fml.common.eventhandler.SubscribeEvent
    public void onBake(net.minecraftforge.client.event.ModelBakeEvent e) {
        dev.lumen.perf.ItemCache.clear();
        dev.lumen.perf.TextCache.clear();
    }

    /** Counts recordings that were cut short; after a few, the fast paths stay off until the game is restarted. */
    private static int broken;
    public static boolean fastOk() { return broken < 3 && !PATCHER; }
    /** Patcher replaces the same text drawing with its own; two mods doing it at once would trip over each other. */
    private static final boolean PATCHER = net.minecraftforge.fml.common.Loader.isModLoaded("patcher");

    @net.minecraftforge.fml.common.eventhandler.SubscribeEvent
    public void onFrame(net.minecraftforge.fml.common.gameevent.TickEvent.RenderTickEvent e) {
        if (e.phase != net.minecraftforge.fml.common.gameevent.TickEvent.Phase.START) return;
        boolean a = dev.lumen.perf.TextCache.rescue(), b = dev.lumen.perf.ItemCache.rescue();
        if ((a || b) && ++broken == 3) System.out.println("[Noctua] Fast Text / Fast Items turned themselves off: another mod interrupts the drawing they record.");
    }

    @net.minecraftforge.fml.common.eventhandler.SubscribeEvent
    public void onTick(net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent e) {
        if (priority.on()) dev.lumen.perf.Priority.apply();
        if (e.phase == net.minecraftforge.fml.common.gameevent.TickEvent.Phase.END && mc.displayWidth > 0)
            dev.lumen.perf.TextCache.scale(new net.minecraft.client.gui.ScaledResolution(mc).getScaleFactor());
    }

    /** x/y/z are relative to the camera. */
    public boolean cull(Entity e, double x, double y, double z) {
        if (e == mc.thePlayer || e == mc.getRenderViewEntity()) return false;
        double d = e instanceof EntityPlayer ? playerDist.value
                : e instanceof EntityItem || e instanceof EntityItemFrame ? itemDist.value
                : e instanceof EntityArmorStand ? standDist.value : entityDist.value;
        return x * x + y * y + z * z > d * d;
    }

    public boolean cullTile(double distSq) { return distSq > tileDist.value * tileDist.value; }

    public boolean dropParticle() {
        double p = particles.value;
        return p < 100 && rng.nextInt(100) >= p;
    }

    public int frameLimit(int original) {
        try {
            if (!Display.isActive() && mc.theWorld != null) return Math.min(original, unfocused.i());
        } catch (Throwable ignored) {}
        return original;
    }
}
