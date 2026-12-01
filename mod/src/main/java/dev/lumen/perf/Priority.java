package dev.lumen.perf;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.win32.StdCallLibrary;

/** Asks Windows to schedule the game a step above ordinary programs, as a game normally would be. */
public final class Priority {
    public interface Kernel extends StdCallLibrary {
        Pointer GetCurrentProcess();
        boolean SetPriorityClass(Pointer process, int priorityClass);
    }

    private static boolean done;

    private Priority() {}

    public static void apply() {
        if (done) return;
        done = true;
        try {
            String os = System.getProperty("os.name", "").toLowerCase();
            if (!os.contains("win")) return;
            Kernel k = (Kernel) Native.loadLibrary("kernel32", Kernel.class);
            boolean ok = k.SetPriorityClass(k.GetCurrentProcess(), 0x8000); // ABOVE_NORMAL_PRIORITY_CLASS
            System.out.println("[Noctua] Process priority above normal: " + ok);
        } catch (Throwable t) {
            System.out.println("[Noctua] Process priority left alone: " + t);
        }
    }
}
