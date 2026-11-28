package dev.lumen.fabric.update;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

/**
 * Keeps the mod up to date. On start it reads a small version file from the project's public repository; a newer
 * build for this Minecraft version is downloaded next to the running jar, checked against the SHA-256 the version
 * file gives, and swapped in when the game closes (a running jar cannot be replaced). Nothing is touched unless
 * the download is complete and matches; if anything fails the current jar simply stays.
 */
public final class Updater {
    private Updater() {}

    public enum State { OFF, CHECKING, UP_TO_DATE, AVAILABLE, DOWNLOADING, READY, FAILED }

    private static final String DEFAULT_URL = "https://raw.githubusercontent.com/lovearin2020-create/NoctuaClient/main/dist/version.json";
    public static volatile State state = State.OFF;
    /** The newest version on offer ("" until known), a short word on why something failed, and download progress 0..1. */
    public static volatile String latest = "", error = "";
    public static volatile float progress;

    private static String current, key, base, fileName, sha;
    private static long size;
    private static File own, pending;
    private static boolean hooked;

    /**
     * @param currentVersion this build, e.g. "2.10.0"
     * @param mcKey          which file of the release is ours: "1.8.9", "26.2" or "26.3"
     * @param ownJar         the jar this mod is running from; null or not a jar (a dev run) switches the updater off
     * @param auto           download without being asked
     */
    public static synchronized void start(String currentVersion, String mcKey, File ownJar, final boolean auto) {
        if (state != State.OFF) return;
        current = currentVersion; key = mcKey; own = ownJar;
        if (own == null || !own.isFile() || !own.getName().toLowerCase().endsWith(".jar") || "false".equals(System.getProperty("lumen.update"))) return;
        // a download from last time that never got swapped in: apply it on this exit, or drop it if it is not newer any more
        File[] left = own.getParentFile().listFiles();
        if (left != null) for (File f : left) {
            String n = f.getName();
            if (n.endsWith(".part")) { if (n.startsWith("NoctuaClient")) f.delete(); continue; }
            if (!n.startsWith("NoctuaClient") || !n.endsWith(".jar.pending")) continue;
            String v = versionIn(n);
            if (v != null && newer(v, current) && n.contains(key)) { pending = f; latest = v; state = State.READY; hook(); } else f.delete();
        }
        if (state == State.READY) return;
        state = State.CHECKING;
        Thread t = new Thread(new Runnable() { public void run() {
            try {
                String url = System.getProperty("lumen.update.url", DEFAULT_URL);
                base = url.substring(0, url.lastIndexOf('/') + 1);
                JsonObject m = new JsonParser().parse(new InputStreamReader(open(url), "UTF-8")).getAsJsonObject();
                String v = m.get("version").getAsString();
                JsonObject files = m.getAsJsonObject("files");
                if (!newer(v, current) || files == null || !files.has(key)) { state = State.UP_TO_DATE; return; }
                JsonObject f = files.getAsJsonObject(key);
                fileName = f.get("name").getAsString();
                sha = f.get("sha256").getAsString().toLowerCase();
                size = f.has("size") ? f.get("size").getAsLong() : -1;
                if (!fileName.matches("[A-Za-z0-9.+_-]+\\.jar") || !sha.matches("[0-9a-f]{64}")) throw new IllegalStateException("bad version file");
                latest = v;
                state = State.AVAILABLE;
                if (auto) fetch();
            } catch (Throwable e) { error = "could not check"; state = State.FAILED; System.out.println("[Noctua] Update check failed: " + e); }
        } }, "Noctua updater");
        t.setDaemon(true);
        t.start();
    }

    /** Starts the download when one is on offer (or failed last time). Safe to call from a button. */
    public static void download() {
        if ((state != State.AVAILABLE && state != State.FAILED) || fileName == null) return;
        state = State.DOWNLOADING;
        Thread t = new Thread(new Runnable() { public void run() { fetch(); } }, "Noctua updater");
        t.setDaemon(true);
        t.start();
    }

    private static void fetch() {
        state = State.DOWNLOADING; progress = 0; error = "";
        File dir = own.getParentFile(), part = new File(dir, fileName + ".part");
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            InputStream in = open(base + fileName);
            OutputStream out = new FileOutputStream(part);
            long got = 0;
            try {
                byte[] buf = new byte[65536];
                for (int n; (n = in.read(buf)) > 0; ) {
                    out.write(buf, 0, n); md.update(buf, 0, n); got += n;
                    if (size > 0) progress = Math.min(1f, got / (float) size);
                    if (got > 200L * 1024 * 1024) throw new IllegalStateException("too large");
                }
            } finally { out.close(); in.close(); }
            StringBuilder hex = new StringBuilder();
            for (byte b : md.digest()) hex.append(String.format("%02x", b));
            if (!hex.toString().equals(sha) || (size > 0 && got != size)) { part.delete(); error = "download did not match"; state = State.FAILED; return; }
            File done = new File(dir, fileName + ".pending");
            done.delete();
            if (!part.renameTo(done)) { part.delete(); error = "could not save"; state = State.FAILED; return; }
            pending = done; progress = 1;
            hook();
            state = State.READY;
        } catch (Throwable e) { part.delete(); error = "download failed"; state = State.FAILED; }
    }

    private static InputStream open(String url) throws Exception {
        if (!url.startsWith("https://") && !url.startsWith("http://127.0.0.1")) throw new IllegalStateException("https only");
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(8000); c.setReadTimeout(20000);
        c.setRequestProperty("User-Agent", "NoctuaClient-Updater");
        if (c.getResponseCode() != 200) throw new IllegalStateException("HTTP " + c.getResponseCode());
        return c.getInputStream();
    }

    /** When the game closes, a small helper waits for this jar to be free, removes it and puts the new one in its place. */
    private static synchronized void hook() {
        if (hooked) return;
        hooked = true;
        Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() { public void run() {
            try {
                if (pending == null || !pending.isFile()) return;
                // the helper runs from a copy outside the mods folder, so it holds neither jar open
                File tmp = new File(System.getProperty("java.io.tmpdir"), "noctua-update");
                String cls = Swap.class.getName().replace('.', '/') + ".class";
                File target = new File(tmp, cls);
                target.getParentFile().mkdirs();
                InputStream in = Updater.class.getClassLoader().getResourceAsStream(cls);
                OutputStream out = new FileOutputStream(target);
                try { byte[] buf = new byte[8192]; for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n); } finally { out.close(); in.close(); }
                String name = pending.getName();
                File fin = new File(pending.getParentFile(), name.substring(0, name.length() - ".pending".length()));
                boolean win = System.getProperty("os.name", "").toLowerCase().contains("win");
                String java = new File(System.getProperty("java.home"), "bin" + File.separator + (win ? "javaw.exe" : "java")).getAbsolutePath();
                new ProcessBuilder(java, "-cp", tmp.getAbsolutePath(), Swap.class.getName(), own.getAbsolutePath(), pending.getAbsolutePath(), fin.getAbsolutePath()).start();
            } catch (Throwable ignored) {}
        } }, "Noctua update swap"));
    }

    /** "NoctuaClient-2.10.0-1.8.9.jar.pending" or "NoctuaClient-fabric-2.10.0+mc26.3.jar.pending" gives "2.10.0". */
    static String versionIn(String name) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^NoctuaClient-(?:fabric-)?(\\d+(?:\\.\\d+)*)[-+]").matcher(name);
        return m.find() ? m.group(1) : null;
    }

    /** True when version a is later than b, number by number. */
    public static boolean newer(String a, String b) {
        String[] x = a.split("\\."), y = b.split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int p = i < x.length ? num(x[i]) : 0, q = i < y.length ? num(y[i]) : 0;
            if (p != q) return p > q;
        }
        return false;
    }
    private static int num(String s) { try { return Integer.parseInt(s.replaceAll("[^0-9].*$", "")); } catch (Exception e) { return 0; } }

    /** One line for the title screen, "" when there is nothing to say. */
    public static String line() {
        switch (state) {
            case AVAILABLE: return "Update " + latest + " available";
            case DOWNLOADING: return "Downloading " + latest + "  " + Math.round(progress * 100) + "%";
            case READY: return latest + " is ready - restart to apply";
            case FAILED: return latest.isEmpty() ? "" : "Update " + latest + ": " + error;
            default: return "";
        }
    }
    /** Whether the line is something to click (start or retry the download). */
    public static boolean clickable() { return state == State.AVAILABLE || (state == State.FAILED && !latest.isEmpty()); }
}
