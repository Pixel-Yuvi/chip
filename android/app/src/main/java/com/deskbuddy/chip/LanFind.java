package com.deskbuddy.chip;

import java.net.HttpURLConnection;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.net.URI;
import java.net.URL;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Finds the paired PC again after its Wi-Fi address changes, so the phone never needs a second QR scan.
 * <p>
 * The link the QR code carries is <c>http://&lt;pc-ip&gt;:&lt;port&gt;/&lt;code&gt;</c>. The port and the code do not change
 * when the PC's lease renews, so the only unknown is the address: this asks every address on the phone's own
 * network for <c>/&lt;code&gt;/stats</c> and keeps the first one that answers 200. A PC that answers 403 is a
 * different Chip with another code, so it is left alone.
 */
final class LanFind {

    /** A LAN address is silent, not slow: anything further away than this is not worth waiting for. */
    private static final int CONNECT_MS = 400;
    private static final int READ_MS = 700;
    private static final int THREADS = 32;
    private static final long SWEEP_MS = 8000;

    private LanFind() {
    }

    /** The address, port and code in a saved laptop URL. */
    static final class Target {
        final String host;
        final int port;
        final String code;

        Target(String host, int port, String code) {
            this.host = host;
            this.port = port;
            this.code = code;
        }

        String url(String host) {
            return "http://" + host + ":" + port + "/" + code;
        }
    }

    /**
     * What a stored laptop URL says, or null when there is nothing to look for: standalone Chip (loopback), a
     * pasted address with no code, or rubbish.
     */
    static Target parse(String url) {
        if (url == null) return null;
        try {
            URI uri = new URI(url.trim());
            String host = uri.getHost();
            if (host == null || host.isEmpty()) return null;
            if (host.equals("127.0.0.1") || host.equalsIgnoreCase("localhost")) return null;
            int port = uri.getPort() > 0 ? uri.getPort() : 80;
            String code = uri.getPath() == null ? "" : uri.getPath();
            while (code.startsWith("/")) code = code.substring(1);
            while (code.endsWith("/")) code = code.substring(0, code.length() - 1);
            if (code.isEmpty() || code.contains("/")) return null;
            return new Target(host, port, code);
        } catch (Exception bad) {
            return null;
        }
    }

    /** Is the saved address still there? One TCP connection tells us more cheaply than an HTTP request. */
    static boolean alive(Target target) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(target.host, target.port), 700);
            return true;
        } catch (Exception gone) {
            return false;
        }
    }

    /** The PC at its current address, or null when nothing on this phone's network answers with that code. */
    static String find(Target target) {
        return find(target, candidates(target.host));
    }

    /**
     * The old address first — a PC that only moved one octet is found in milliseconds — then the 254 addresses
     * around each of the phone's own. A home Wi-Fi is a /24, and sweeping a wider range would keep the radio busy
     * for minutes to gain nothing.
     */
    static List<String> candidates(String oldHost) {
        Set<String> hosts = new LinkedHashSet<>();
        if (oldHost != null && !oldHost.isEmpty()) hosts.add(oldHost);
        for (String base : ownSubnets()) {
            for (int last = 1; last < 255; last++) hosts.add(base + "." + last);
        }
        hosts.remove("127.0.0.1");
        return new ArrayList<>(hosts);
    }

    /** Every /24 this phone has an address in (Wi-Fi, and anything else that is up). */
    private static List<String> ownSubnets() {
        List<String> bases = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces != null && interfaces.hasMoreElements()) {
                NetworkInterface nic = interfaces.nextElement();
                if (!nic.isUp() || nic.isLoopback()) continue;
                for (InterfaceAddress info : nic.getInterfaceAddresses()) {
                    InetAddress address = info.getAddress();
                    if (!(address instanceof Inet4Address)) continue;
                    if (address.isLoopbackAddress() || address.isLinkLocalAddress()) continue;
                    byte[] raw = address.getAddress();
                    String base = (raw[0] & 0xff) + "." + (raw[1] & 0xff) + "." + (raw[2] & 0xff);
                    if (!bases.contains(base)) bases.add(base);
                }
            }
        } catch (Exception unreadable) {
            // no readable adapters: an empty list means "nothing to search", never a crash
        }
        return bases;
    }

    private static boolean answers(String host, Target target) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(target.url(host) + "/stats").openConnection();
            connection.setConnectTimeout(CONNECT_MS);
            connection.setReadTimeout(READ_MS);
            connection.setUseCaches(false);
            connection.setRequestProperty("Accept", "application/json");
            return connection.getResponseCode() == 200;
        } catch (Exception silent) {
            return false;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    /** The sweep itself, over a given list, so it can be tested without touching a real network. */
    static String find(Target target, List<String> hosts) {
        if (hosts == null || hosts.isEmpty()) return null;
        ExecutorService pool = Executors.newFixedThreadPool(THREADS, task -> {
            Thread thread = new Thread(task, "chip-find");
            thread.setDaemon(true);
            return thread;
        });
        AtomicReference<String> found = new AtomicReference<>();
        try {
            for (String host : hosts) {
                pool.execute(() -> {
                    if (found.get() == null && answers(host, target)) {
                        found.compareAndSet(null, target.url(host));
                    }
                });
            }
            long deadline = System.currentTimeMillis() + SWEEP_MS;
            while (found.get() == null && System.currentTimeMillis() < deadline) {
                try {
                    Thread.sleep(50);
                } catch (InterruptedException stopped) {
                    return found.get();
                }
            }
            return found.get();
        } finally {
            pool.shutdownNow();
        }
    }
}
