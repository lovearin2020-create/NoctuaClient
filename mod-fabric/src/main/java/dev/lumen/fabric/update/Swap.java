package dev.lumen.fabric.update;

import java.io.File;

/** Runs by itself after the game has closed: removes the old jar, then gives the downloaded one its real name. Uses nothing but the JDK. */
public final class Swap {
    public static void main(String[] a) throws Exception {
        if (a.length < 3) return;
        File old = new File(a[0]), pending = new File(a[1]), fin = new File(a[2]);
        for (int i = 0; i < 240; i++) { // up to two minutes for the game to let go of its jar
            if (!pending.isFile()) return;
            if (!old.exists() || old.delete()) {
                if (fin.exists() && !fin.equals(old)) fin.delete();
                if (pending.renameTo(fin)) return;
            }
            Thread.sleep(500);
        }
        // never got it: the old jar stays, the download waits for the next exit
    }
}
