package com.deskbuddy.chip;

import android.content.Context;
import android.net.Uri;
import android.util.Log;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * The phone half of Chip: serves phone/www on 127.0.0.1:8080 and answers /api/* natively.
 * <p>
 * This is phone/server.py without Termux: same port, same routes, same no-cache headers and the same
 * Host/Origin guard (a web page in the phone's browser can't drive the mic or the torch).
 */
final class HttpServer implements Runnable {

    static final int PORT = 8080;

    private static final Map<String, String> MIME = new HashMap<>();

    static {
        MIME.put("html", "text/html; charset=utf-8");
        MIME.put("htm", "text/html; charset=utf-8");
        MIME.put("css", "text/css; charset=utf-8");
        MIME.put("js", "application/javascript; charset=utf-8");
        MIME.put("json", "application/json; charset=utf-8");
        MIME.put("webmanifest", "application/manifest+json");
        MIME.put("png", "image/png");
        MIME.put("jpg", "image/jpeg");
        MIME.put("jpeg", "image/jpeg");
        MIME.put("gif", "image/gif");
        MIME.put("svg", "image/svg+xml");
        MIME.put("ico", "image/x-icon");
        MIME.put("woff", "font/woff");
        MIME.put("woff2", "font/woff2");
        MIME.put("ttf", "font/ttf");
        MIME.put("otf", "font/otf");
        MIME.put("txt", "text/plain; charset=utf-8");
        MIME.put("map", "application/json; charset=utf-8");
    }

    private final Context ctx;
    private ServerSocket socket;
    private volatile boolean running;

    HttpServer(Context context) {
        this.ctx = context.getApplicationContext();
    }

    boolean isRunning() {
        return running;
    }

    synchronized void start() throws IOException {
        if (running) return;
        ServerSocket next = new ServerSocket();
        next.setReuseAddress(true);
        next.bind(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), PORT), 32);
        socket = next;
        running = true;
        Thread thread = new Thread(this, "chip-http");
        thread.setDaemon(true);
        thread.start();
    }

    synchronized void stop() {
        running = false;
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
            socket = null;
        }
    }

    @Override
    public void run() {
        while (running) {
            ServerSocket current = socket;
            if (current == null) return;
            try {
                Socket client = current.accept();
                Thread thread = new Thread(() -> handle(client), "chip-request");
                thread.setDaemon(true);
                thread.start();
            } catch (IOException e) {
                if (!running) return;
                try {
                    Thread.sleep(150);
                } catch (InterruptedException interrupted) {
                    return;
                }
            }
        }
    }

    private void handle(Socket client) {
        try (Socket sock = client) {
            sock.setSoTimeout(20000);
            InputStream in = new BufferedInputStream(sock.getInputStream());
            OutputStream out = sock.getOutputStream();

            String requestLine = readLine(in);
            if (requestLine == null || requestLine.isEmpty()) return;
            String[] parts = requestLine.split(" ");
            if (parts.length < 2) return;
            String method = parts[0].toUpperCase(Locale.ROOT);
            String target = parts[1];

            Map<String, String> headers = new HashMap<>();
            String line;
            int headBytes = 0;
            while ((line = readLine(in)) != null && !line.isEmpty()) {
                headBytes += line.length();
                if (headBytes > 32 * 1024) return;
                int colon = line.indexOf(':');
                if (colon > 0) {
                    headers.put(line.substring(0, colon).trim().toLowerCase(Locale.ROOT),
                            line.substring(colon + 1).trim());
                }
            }
            drainBody(in, headers);

            boolean head = "HEAD".equals(method);
            if (!allowed(headers)) {
                send(out, 403, "application/json", bytes("{\"error\":\"forbidden\"}"), head);
                return;
            }

            Uri uri = Uri.parse("http://127.0.0.1" + target);
            String path = uri.getPath();
            if (path == null || path.isEmpty()) path = "/";

            if (path.startsWith("/api/")) {
                Api.Reply reply = Api.handle(ctx, method, path, uri);
                if (reply == null) {
                    send(out, 404, "application/json", bytes("{\"error\":\"not found\"}"), head);
                } else {
                    send(out, reply.status, reply.mime, reply.body, head);
                }
                return;
            }
            if (!"GET".equals(method) && !head) {
                send(out, 404, "application/json", bytes("{\"error\":\"not found\"}"), false);
                return;
            }
            serveStatic(out, path, head);
        } catch (Exception e) {
            Log.w(ChipApp.TAG, "request failed: " + e);
        }
    }

    /** Mirrors phone/server.py: loopback Host, and no Origin at all or this page's Origin. */
    private boolean allowed(Map<String, String> headers) {
        String host = headers.get("host");
        if (host == null) return false;
        String h = host.toLowerCase(Locale.ROOT);
        boolean hostOk = h.equals("127.0.0.1:" + PORT) || h.equals("localhost:" + PORT);
        if (!hostOk) return false;
        String origin = headers.get("origin");
        if (origin == null) return true;
        String o = origin.toLowerCase(Locale.ROOT);
        return o.equals("http://127.0.0.1:" + PORT) || o.equals("http://localhost:" + PORT);
    }

    private void serveStatic(OutputStream out, String path, boolean head) throws IOException {
        String rel = path.startsWith("/") ? path.substring(1) : path;
        if (rel.isEmpty()) rel = "index.html";
        if (rel.contains("..") || rel.contains("\\") || rel.startsWith(".")) {
            send(out, 404, "text/plain; charset=utf-8", bytes("not found"), head);
            return;
        }
        byte[] body;
        try {
            body = rel.equals("config.js") ? patchedConfig() : readAsset(rel);
        } catch (IOException missing) {
            send(out, 404, "text/plain; charset=utf-8", bytes("not found"), head);
            return;
        }
        send(out, 200, mimeFor(rel), body, head);
    }

    /**
     * config.js with this phone's settings swapped in: the paired laptop address, and the weather place
     * chosen in Settings. The page itself stays upstream's, so an upstream update never has to be merged.
     */
    private byte[] patchedConfig() throws IOException {
        String text = new String(readAsset("config.js"), StandardCharsets.UTF_8);
        Prefs prefs = ChipApp.get().prefs();
        String url = prefs.laptopUrl();
        if (!Prefs.DEFAULT_LAPTOP.equals(url)) {
            String escaped = url.replace("\\", "\\\\").replace("\"", "\\\"");
            text = text.replaceFirst("laptop:\\s*\"[^\"]*\"",
                    java.util.regex.Matcher.quoteReplacement("laptop: \"" + escaped + "\""));
        }
        Place.Spot place = prefs.place();
        if (place != null) {
            String name = place.name.replace("\\", "\\\\").replace("\"", "\\\"");
            text = text.replaceFirst("location:\\s*\\{[^}]*\\}",
                    java.util.regex.Matcher.quoteReplacement(String.format(Locale.ROOT,
                            "location: { name: \"%s\", lat: %.4f, lon: %.4f }", name, place.lat, place.lon)));
        }
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private byte[] readAsset(String rel) throws IOException {
        try (InputStream in = ctx.getAssets().open("www/" + rel)) {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream(Math.max(1024, in.available()));
            byte[] chunk = new byte[16 * 1024];
            int read;
            while ((read = in.read(chunk)) > 0) buffer.write(chunk, 0, read);
            return buffer.toByteArray();
        }
    }

    private static String mimeFor(String rel) {
        int dot = rel.lastIndexOf('.');
        if (dot >= 0) {
            String type = MIME.get(rel.substring(dot + 1).toLowerCase(Locale.ROOT));
            if (type != null) return type;
        }
        return "application/octet-stream";
    }

    private static void drainBody(InputStream in, Map<String, String> headers) throws IOException {
        String length = headers.get("content-length");
        if (length == null) return;
        long left;
        try {
            left = Long.parseLong(length.trim());
        } catch (NumberFormatException e) {
            return;
        }
        if (left <= 0 || left > 32L * 1024 * 1024) return;
        byte[] sink = new byte[8192];
        while (left > 0) {
            int read = in.read(sink, 0, (int) Math.min(sink.length, left));
            if (read < 0) return;
            left -= read;
        }
    }

    private static String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream(128);
        int c;
        while ((c = in.read()) != -1) {
            if (c == '\n') {
                byte[] raw = buffer.toByteArray();
                int length = raw.length;
                if (length > 0 && raw[length - 1] == '\r') length--;
                return new String(raw, 0, length, StandardCharsets.UTF_8);
            }
            buffer.write(c);
            if (buffer.size() > 64 * 1024) throw new IOException("header line too long");
        }
        return buffer.size() == 0 ? null : new String(buffer.toByteArray(), StandardCharsets.UTF_8);
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private static void send(OutputStream out, int status, String mime, byte[] body, boolean head)
            throws IOException {
        StringBuilder header = new StringBuilder(160);
        header.append("HTTP/1.1 ").append(status).append(' ').append(reason(status)).append("\r\n");
        header.append("Content-Type: ").append(mime).append("\r\n");
        header.append("Content-Length: ").append(body.length).append("\r\n");
        header.append("Cache-Control: no-cache\r\n");
        header.append("Connection: close\r\n\r\n");
        out.write(header.toString().getBytes(StandardCharsets.UTF_8));
        if (!head) out.write(body);
        out.flush();
    }

    private static String reason(int status) {
        switch (status) {
            case 200:
                return "OK";
            case 400:
                return "Bad Request";
            case 403:
                return "Forbidden";
            case 404:
                return "Not Found";
            case 500:
                return "Internal Server Error";
            default:
                return "OK";
        }
    }
}
