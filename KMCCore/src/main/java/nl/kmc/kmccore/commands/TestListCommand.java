package nl.kmc.kmccore.commands;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.checklist.TestCases;
import nl.kmc.kmccore.util.MessageUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * {@code /kmctestlist [game] [page]}: what is still to test. Without a name a summary per game (open, failed, doubtful, passed); with a
 * name the cases that are not passed yet. The lists are those of this build (docs/TESTEN.md and TESTEN-GESLAAGD.md inside the jar);
 * a TESTEN.md / TESTEN-GESLAAGD.md in plugins/KMCCore replaces them, so a newer list can be dropped on the server without a new jar.
 */
public final class TestListCommand implements CommandExecutor, TabCompleter {

    private static final int PER_PAGE = 10, TOP = 15;

    private final KMCCore plugin;

    public TestListCommand(KMCCore plugin) { this.plugin = plugin; }

    private static void msg(CommandSender s, String text) { s.sendMessage(MessageUtil.color(text)); }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!sender.hasPermission("kmc.admin")) { msg(sender, "&cGeen toestemming."); return true; }
        TestCases cases = load();
        if (cases.sections().isEmpty()) {
            msg(sender, "&cGeen testlijst gevonden (TESTEN.md zit niet in deze jar en staat niet in plugins/KMCCore).");
            return true;
        }
        int page = 1;
        String what = null;
        for (String a : args) {
            if (a.matches("\\d{1,3}")) page = Integer.parseInt(a);
            else what = what == null ? a : what + " " + a;
        }
        if (what == null) summary(sender, cases); else detail(sender, cases, what, page);
        return true;
    }

    private void summary(CommandSender sender, TestCases cases) {
        msg(sender, "&6=== Testlijst ===");
        msg(sender, "&7Nog te doen: &f" + cases.totalTodo() + " &7(waarvan &c" + cases.totalFailed() + " &7mislukt) · geslaagd: &a" + cases.totalPassed());
        List<TestCases.Section> work = cases.withWork();
        for (int i = 0; i < Math.min(TOP, work.size()); i++) {
            var s = work.get(i);
            msg(sender, " &e" + s.title() + " &7— &f" + s.todo() + " &7open"
                    + (s.failed() > 0 ? " · &c" + s.failed() + " mislukt" : "") + (s.doubtful() > 0 ? " &7· &6" + s.doubtful() + " twijfel" : "")
                    + (s.passed() > 0 ? " &7· &a" + s.passed() + " geslaagd" : ""));
        }
        if (work.size() > TOP) msg(sender, "&8… en " + (work.size() - TOP) + " koppen meer. &7Per game: &e/kmctestlist <game>");
        else msg(sender, "&7Per game: &e/kmctestlist <game> [pagina]");
    }

    private void detail(CommandSender sender, TestCases cases, String what, int page) {
        List<TestCases.Section> found = cases.find(what);
        if (found.isEmpty()) { msg(sender, "&cGeen kop gevonden voor '" + what + "'. Zonder naam zie je ze allemaal."); return; }
        List<String> lines = new ArrayList<>();
        for (var s : found) {
            if (s.todo() == 0) { lines.add("&a" + s.title() + ": alles geslaagd (" + s.passed() + ")"); continue; }
            lines.add("&e" + s.title() + " &7(" + s.todo() + " open)");
            for (String item : s.items()) lines.add(item.startsWith("[X]") ? "  &c✘ " + item.substring(4) : item.startsWith("[") ? "  &6? " + item.substring(4) : "  &f☐ " + item);
        }
        int pages = Math.max(1, (lines.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.max(1, Math.min(page, pages));
        msg(sender, "&6=== " + what + " — pagina " + page + "/" + pages + " ===");
        for (int i = (page - 1) * PER_PAGE; i < Math.min(lines.size(), page * PER_PAGE); i++) msg(sender, lines.get(i));
        if (page < pages) msg(sender, "&8Volgende: &7/kmctestlist " + what + " " + (page + 1));
    }

    private TestCases load() {
        TestCases cases = new TestCases();
        for (String name : new String[]{"TESTEN.md", "TESTEN-GESLAAGD.md"}) cases.add(read(name));
        return cases;
    }

    private String read(String name) {
        try {
            File override = new File(plugin.getDataFolder(), name);
            if (override.isFile()) return Files.readString(override.toPath(), StandardCharsets.UTF_8);
            try (InputStream in = plugin.getResource("testen/" + name)) {
                return in == null ? null : new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            plugin.getLogger().warning("Testlijst " + name + " lezen mislukt: " + e.getMessage());
            return null;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] args) {
        if (args.length != 1) return List.of();
        String p = args[0].toLowerCase();
        List<String> out = new ArrayList<>();
        for (var sec : load().withWork()) {
            String name = sec.title().toLowerCase().replace(' ', '_');
            if (name.startsWith(p)) out.add(name);
            if (out.size() >= 30) break;
        }
        return out;
    }
}
