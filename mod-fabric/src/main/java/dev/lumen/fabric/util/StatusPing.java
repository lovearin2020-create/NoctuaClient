package dev.lumen.fabric.util;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;

/**
 * The ping the multiplayer list shows: a status connection, then one ping packet timed until its echo.
 * Timing only the connection handshake is wrong on networks behind a nearby relay (Hypixel): the relay
 * answers in a few milliseconds while the server itself is far away.
 */
public final class StatusPing {
    private static void varint(OutputStream o, int v) throws IOException {
        while ((v & ~0x7F) != 0) { o.write((v & 0x7F) | 0x80); v >>>= 7; }
        o.write(v);
    }
    private static int varint(DataInputStream in) throws IOException {
        int v = 0, shift = 0, b;
        do { b = in.readUnsignedByte(); v |= (b & 0x7F) << shift; shift += 7; if (shift > 35) throw new IOException("bad length"); } while ((b & 0x80) != 0);
        return v;
    }
    private static void packet(OutputStream out, ByteArrayOutputStream body) throws IOException {
        varint(out, body.size()); body.writeTo(out);
    }

    /** Milliseconds from the ping packet to its echo. Throws when the server does not answer the way a Minecraft server does. */
    public static long measure(String host, InetAddress address, int port, int timeout) throws IOException {
        Socket socket = new Socket();
        try {
            socket.setTcpNoDelay(true);
            socket.setSoTimeout(timeout);
            socket.connect(new InetSocketAddress(address, port), timeout);
            OutputStream out = socket.getOutputStream();
            DataInputStream in = new DataInputStream(socket.getInputStream());
            byte[] name = (host == null || host.isEmpty() ? address.getHostAddress() : host).getBytes("UTF-8");
            ByteArrayOutputStream hello = new ByteArrayOutputStream();
            hello.write(0); varint(hello, 47); varint(hello, name.length); hello.write(name); hello.write(port >> 8); hello.write(port); varint(hello, 1);
            ByteArrayOutputStream both = new ByteArrayOutputStream();
            packet(both, hello); both.write(1); both.write(0); // then the status request
            out.write(both.toByteArray()); out.flush();
            int length = varint(in);
            if (length <= 0 || length > 4000000) throw new IOException("bad status reply");
            in.readFully(new byte[length]);
            ByteArrayOutputStream ping = new ByteArrayOutputStream();
            DataOutputStream d = new DataOutputStream(ping);
            d.writeByte(9); d.writeByte(1); d.writeLong(System.currentTimeMillis());
            long start = System.nanoTime();
            out.write(ping.toByteArray()); out.flush();
            if (varint(in) != 9 || in.readUnsignedByte() != 1) throw new IOException("bad pong");
            in.readLong();
            return (System.nanoTime() - start) / 1000000L;
        } finally {
            try { socket.close(); } catch (Throwable ignored) {}
        }
    }

    /** "mc.hypixel.net:25565" -> "mc.hypixel.net". */
    public static String host(String typed) {
        if (typed == null) return "";
        String s = typed.trim();
        int c = s.lastIndexOf(':');
        return c > 0 && s.indexOf(':') == c ? s.substring(0, c) : s;
    }

    private StatusPing() {}
}
