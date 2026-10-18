package nl.kmc.kmccore.arena;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import nl.kmc.kmccore.KMCCore;
import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.security.SecureRandom;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;

/**
 * Hands out a download link for an exported arena. The web server only exists while a link is valid: it starts when
 * the first link is made and stops when the last one has expired or has been used up. A link is a long random token,
 * works for a few minutes and a few downloads, and serves exactly the one file it was made for — nothing else on the
 * server can be reached through it. The file also stays on disk, so the link is a convenience, not the only way.
 */
public final class ArenaDownloadServer {

    private static final class Link {
        final File file;
        final long expires;
        int left;
        Link(File file, long expires, int left) { this.file = file; this.expires = expires; this.left = left; }
    }

    private static final char[] ALPHABET = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".toCharArray();

    private final KMCCore plugin;
    private final SecureRandom random = new SecureRandom();
    private final Map<String, Link> links = new ConcurrentHashMap<>();
    private HttpServer server;
    private BukkitTask janitor;
    private int port;

    public ArenaDownloadServer(KMCCore plugin) { this.plugin = plugin; }

    public boolean enabled() { return plugin.getConfig().getBoolean("arena-download.enabled", true); }

    /** The address people use: the configured public host, else the server's own address, else localhost. */
    public String publicHost() {
        String h = plugin.getConfig().getString("arena-download.public-host", "");
        if (h != null && !h.isBlank()) return h.trim();
        String ip = Bukkit.getIp();
        if (ip != null && !ip.isBlank() && !ip.equals("0.0.0.0")) return ip;
        try {
            String local = InetAddress.getLocalHost().getHostAddress();
            if (local != null && !local.startsWith("127.")) return local;
        } catch (Exception ignored) { }
        return "localhost";
    }

    /**
     * Makes a link for {@code file}.
     *
     * @return the URL
     * @throws IOException when downloads are switched off or the web server can not start (port in use ...)
     */
    public synchronized String publish(File file) throws IOException {
        if (!enabled()) throw new IOException("arena-download.enabled staat uit");
        if (!file.isFile()) throw new IOException("bestand bestaat niet");
        start();
        int ttl = Math.max(1, plugin.getConfig().getInt("arena-download.ttl-minutes", 10));
        int max = Math.max(1, plugin.getConfig().getInt("arena-download.max-downloads", 3));
        StringBuilder t = new StringBuilder();
        for (int i = 0; i < 28; i++) t.append(ALPHABET[random.nextInt(ALPHABET.length)]);
        String token = t.toString();
        links.put(token, new Link(file, System.currentTimeMillis() + ttl * 60_000L, max));
        return "http://" + publicHost() + ":" + port + "/arena/" + token + "/" + file.getName();
    }

    private void start() throws IOException {
        if (server != null) return;
        port = plugin.getConfig().getInt("arena-download.port", 8766);
        String bind = plugin.getConfig().getString("arena-download.bind", "0.0.0.0");
        server = HttpServer.create(new InetSocketAddress(bind, port), 0);
        server.createContext("/arena/", this::handle);
        server.setExecutor(Executors.newFixedThreadPool(2, r -> {
            Thread th = new Thread(r, "KMC-ArenaDownload");
            th.setDaemon(true);
            return th;
        }));
        server.start();
        janitor = Bukkit.getScheduler().runTaskTimer(plugin, this::sweep, 200L, 200L);
        plugin.getLogger().info("[Arena] download server on " + bind + ":" + port + " (only while a link is valid)");
    }

    /** Throws away expired and used-up links and stops the server when none is left. */
    private synchronized void sweep() {
        long now = System.currentTimeMillis();
        for (Iterator<Link> it = links.values().iterator(); it.hasNext(); ) {
            Link l = it.next();
            if (l.expires < now || l.left <= 0) it.remove();
        }
        if (links.isEmpty()) stop();
    }

    public synchronized void stop() {
        links.clear();
        if (janitor != null) { janitor.cancel(); janitor = null; }
        if (server != null) {
            server.stop(0);
            server = null;
            plugin.getLogger().info("[Arena] download server stopped");
        }
    }

    private void handle(HttpExchange ex) throws IOException {
        try {
            String[] parts = ex.getRequestURI().getPath().split("/");      // "", "arena", token, name
            Link link = null;
            if (parts.length >= 3 && ex.getRequestMethod().equalsIgnoreCase("GET")) {
                synchronized (this) {
                    Link l = links.get(parts[2]);
                    if (l != null && l.expires >= System.currentTimeMillis() && l.left > 0 && l.file.isFile()) { l.left--; link = l; }
                }
            }
            if (link == null) {                                          // the same answer for every reason: nothing to learn from it
                byte[] b = "not found".getBytes();
                ex.sendResponseHeaders(404, b.length);
                try (var os = ex.getResponseBody()) { os.write(b); }
                return;
            }
            ex.getResponseHeaders().set("Content-Type", "application/zip");
            ex.getResponseHeaders().set("Content-Disposition", "attachment; filename=\"" + link.file.getName() + "\"");
            ex.sendResponseHeaders(200, link.file.length());
            try (var os = ex.getResponseBody()) { Files.copy(link.file.toPath(), os); }
        } finally {
            ex.close();
        }
    }
}
