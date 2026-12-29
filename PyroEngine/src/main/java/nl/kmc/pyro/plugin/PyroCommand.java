package nl.kmc.pyro.plugin;

import nl.kmc.pyro.engine.*;
import nl.kmc.pyro.show.*;
import org.bukkit.Location;
import org.bukkit.command.*;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.stream.Stream;

/** /pyro: everything the menus can do, and the exact version of it. */
final class PyroCommand implements TabExecutor {

    private static final List<String> SUBS = List.of("menu", "arena", "test", "sequence", "compare", "sound", "choreo", "again", "stop", "info", "list", "preset", "show", "edit", "rate", "results", "profile", "status", "reload", "help");
    private static final List<String> SHOW = List.of("list", "new", "copy", "delete", "check", "play", "replay", "where");
    private static final List<String> EDIT = List.of("add", "set", "unset", "del", "dup", "launcher", "bpm", "offset", "music", "test", "undo");

    private final PyroEngine plugin;
    private final Map<UUID, Runnable> replay = new HashMap<>();

    PyroCommand(PyroEngine plugin) { this.plugin = plugin; }

    static void info(CommandSender s, String t) { s.sendMessage("§6[Pyro] §7" + t); }
    static void err(CommandSender s, String t) { s.sendMessage("§6[Pyro] §c" + t); }

    @Override public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        String sub = a.length == 0 ? (s instanceof Player ? "menu" : "help") : a[0].toLowerCase(Locale.ROOT);
        String[] rest = a.length == 0 ? a : Arrays.copyOfRange(a, 1, a.length);
        try { run(s, sub, rest); }
        catch (IllegalArgumentException e) { err(s, e.getMessage()); }
        return true;
    }

    private void run(CommandSender s, String sub, String[] a) {
        switch (sub) {
            case "menu", "gui" -> new Menus(plugin).main(player(s));
            case "arena" -> arena(s, a);
            case "test" -> plugin.arena().test(s, List.of(subject(a, 0)), -1);
            case "sequence" -> { Split p = split(a); plugin.arena().test(s, p.subjects, p.gap); }
            case "compare" -> plugin.arena().test(s, split(a).subjects, -1);
            case "sound" -> sound(s, a);
            case "choreo" -> {
                need(a, 1, "/pyro choreo <naam> [effect=.. shots=.. gap=.. angle=.. height=.. colors=..]");
                plugin.arena().choreo(s, a[0], settings(a, 1));
            }
            case "again" -> { if (!plugin.arena().again(s)) err(s, "Je hebt nog niets getest."); }
            case "stop" -> { int n = plugin.runs().size(); plugin.stopAll(); info(s, n == 0 ? "Er speelde niets." : "Alles gestopt (" + n + ")."); }
            case "info" -> info(s, effect(a.length == 0 ? "" : a[0]));
            case "list" -> list(s);
            case "preset" -> preset(s, a);
            case "show" -> show(s, a);
            case "edit" -> edit(s, a);
            case "rate" -> rate(s, a);
            case "results" -> results(s, a);
            case "profile" -> {
                if (a.length == 0) info(s, "Profiel: §f" + plugin.getConfig().getString("profile") + "§7. Keuze: low, balanced, high.");
                else if (plugin.setProfile(a[0].toLowerCase(Locale.ROOT))) info(s, "Profiel is nu §f" + a[0]);
                else err(s, "Profiel '" + a[0] + "' bestaat niet.");
            }
            case "status" -> status(s);
            case "reload" -> { plugin.stopAll(); List<String> p = plugin.load(); p.forEach(l -> err(s, l)); info(s, p.isEmpty() ? "Config herladen." : "Config herladen, met " + p.size() + " probleem/problemen."); }
            default -> help(s);
        }
    }

    // ── Reading arguments ─────────────────────────────────────────────────────

    private static Player player(CommandSender s) {
        if (s instanceof Player p) return p;
        throw new IllegalArgumentException("Dit kan alleen een speler.");
    }

    private static void need(String[] a, int n, String usage) { if (a.length < n) throw new IllegalArgumentException("Gebruik: " + usage); }

    private Effect effect(String id) {
        Effect e = plugin.library().get(id);
        if (e == null) throw new IllegalArgumentException("Effect '" + id + "' bestaat niet. Zie /pyro list");
        return e;
    }

    static Map<String, Object> settings(String[] a, int from) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = from; i < a.length; i++) {
            int eq = a[i].indexOf('=');
            if (eq < 1) throw new IllegalArgumentException("'" + a[i] + "': verwacht naam=waarde");
            m.put(a[i].substring(0, eq).toLowerCase(Locale.ROOT), a[i].substring(eq + 1).replace('_', ' '));
        }
        return m;
    }

    private TestArena.Subject subject(String[] a, int from) {
        need(a, from + 1, "/pyro test <effect of preset> [naam=waarde ...]");
        String id = a[from].toLowerCase(Locale.ROOT);
        Map<String, Object> m = new LinkedHashMap<>();
        var preset = plugin.getConfig().getConfigurationSection("presets." + id);
        if (plugin.library().get(id) == null && preset != null) {
            for (String k : preset.getKeys(false)) m.put(k, preset.get(k));
            id = String.valueOf(m.remove("effect"));
        }
        m.putAll(settings(a, from + 1));
        return new TestArena.Subject(effect(id), m);
    }

    private record Split(List<TestArena.Subject> subjects, int gap) { }

    /** Several subjects: words without = start a new effect; a loose | may be used too. gap=ticks counts for all. */
    private Split split(String[] a) {
        need(a, 2, "/pyro compare <effect> [naam=waarde] <effect> [naam=waarde] ...");
        List<TestArena.Subject> out = new ArrayList<>();
        List<String> now = new ArrayList<>();
        int gap = 50;
        for (String w : a) {
            if (w.equals("|")) continue;
            if (w.startsWith("gap=") && w.substring(4).matches("\\d{1,4}")) { gap = Integer.parseInt(w.substring(4)); continue; }
            if (!w.contains("=") && !now.isEmpty()) { out.add(subject(now.toArray(String[]::new), 0)); now.clear(); }
            now.add(w);
        }
        if (!now.isEmpty()) out.add(subject(now.toArray(String[]::new), 0));
        if (out.size() > 12) throw new IllegalArgumentException("Hoogstens 12 tegelijk.");
        return new Split(out, gap);
    }

    // ── Subcommands ───────────────────────────────────────────────────────────

    private void help(CommandSender s) {
        s.sendMessage("§6§lPyro Engine");
        for (String l : new String[]{"menu|alles via menu's", "arena create|here|tp|fly|leave|testarena maken, hier neerzetten, erheen, cameravlucht, terug", "test <effect> [naam=waarde]|één effect", "sequence <effect> <effect> [gap=50]|na elkaar",
                "compare <effect> [..] <effect> [..]|naast elkaar", "sound <geluid of effect>|alleen het geluid", "choreo <naam> [..]|een choreografie op vijf launchers", "again|laatste test opnieuw", "stop|alles meteen uit",
                "info <effect>|uitleg en parameters", "preset save|delete|list|eigen instellingen bewaren", "show list|new|copy|delete|check|play|replay|shows", "edit <show> [..]|show bewerken", "rate <effect> <status> [notitie]|je oordeel", "results [aantal]|laatste metingen",
                "profile [low|balanced|high]|prestaties", "status|wat er nu speelt", "reload|config opnieuw lezen"}) {
            int i = l.lastIndexOf('|');
            s.sendMessage("§e/pyro " + l.substring(0, i) + " §8- §7" + l.substring(i + 1));
        }
    }

    private void arena(CommandSender s, String[] a) {
        switch (a.length == 0 ? "tp" : a[0].toLowerCase(Locale.ROOT)) {
            case "create" -> { plugin.arena().create(); info(s, "Testarena gemaakt in een eigen wereld."); if (s instanceof Player p) plugin.arena().enter(p); }
            case "here" -> { Location l = player(s).getLocation(); l.setYaw(Math.round(l.getYaw() / 45f) * 45f); plugin.arena().set(l); info(s, "Het vuurwerk komt hier vandaan, met het publiek waar je nu heen kijkt."); }
            case "tp" -> { if (!plugin.arena().enter(player(s))) err(s, "Er is nog geen testarena: /pyro arena create"); }
            case "fly" -> { if (!plugin.arena().fly(player(s))) err(s, "Er is nog geen testarena: /pyro arena create"); }
            case "leave" -> { if (!plugin.arena().leave(player(s))) err(s, "Ik weet niet waar je vandaan kwam."); }
            default -> throw new IllegalArgumentException("Gebruik: /pyro arena <create|here|tp|fly|leave>");
        }
    }

    private void sound(CommandSender s, String[] a) {
        need(a, 1, "/pyro sound <" + String.join("|", Arrays.stream(Canvas.Cue.values()).map(c -> c.name().toLowerCase(Locale.ROOT)).toList()) + "> [toonhoogte]");
        Location at = s instanceof Player p ? p.getLocation() : plugin.arena().place(s);
        if (at == null) throw new IllegalArgumentException("Er is nog geen testarena.");
        double pitch = 1;
        if (a.length > 1) try { pitch = Double.parseDouble(a[1]); } catch (NumberFormatException e) { throw new IllegalArgumentException("'" + a[1] + "' is geen getal"); }
        for (Canvas.Cue c : Canvas.Cue.values()) if (c.name().equalsIgnoreCase(a[0])) { plugin.playCue(c, at, pitch); info(s, "Geluid " + c.name()); return; }
        throw new IllegalArgumentException("Geluid '" + a[0] + "' bestaat niet.");
    }

    void info(CommandSender s, Effect e) {
        EffectInfo i = e.info();
        s.sendMessage("§6§l" + i.name + " §8(" + i.id + ", " + e.kind() + ", " + i.group.title + ")");
        s.sendMessage("§7Echt: §f" + i.real);
        s.sendMessage("§7Hier: §f" + i.how);
        if (!i.limits.isEmpty()) s.sendMessage("§7Beperking: §f" + i.limits);
        s.sendMessage("§7Status: §f" + plugin.results().status(e).title + (plugin.results().note(e).isEmpty() ? "" : " §8- §f" + plugin.results().note(e)));
        StringBuilder b = new StringBuilder("§7Parameters: ");
        for (ParamSpec p : i.params().values()) b.append("§e").append(p.name()).append("§8=§f").append(p.type() == ParamSpec.Type.NUMBER ? ParamSpec.fmt((Double) p.def()) : String.valueOf(p.def()).isEmpty() ? "-" : p.def()).append("  ");
        s.sendMessage(b.toString());
    }

    private void list(CommandSender s) {
        for (EffectInfo.Group g : EffectInfo.Group.values()) s.sendMessage("§6" + g.title + ": §f" + String.join("§8, §f", plugin.library().in(g).stream().map(e -> e.info().id).toList()));
        s.sendMessage("§6Choreografie: §f" + String.join("§8, §f", Choreography.all().keySet()));
    }

    private Set<String> presets() { var c = plugin.getConfig().getConfigurationSection("presets"); return c == null ? Set.of() : c.getKeys(false); }

    private void preset(CommandSender s, String[] a) {
        String what = a.length == 0 ? "list" : a[0].toLowerCase(Locale.ROOT);
        switch (what) {
            case "list" -> info(s, presets().isEmpty() ? "Nog geen presets." : "Presets: §f" + String.join("§8, §f", presets()));
            case "save" -> {
                need(a, 3, "/pyro preset save <naam> <effect> [naam=waarde ...]");
                savePreset(a[1].toLowerCase(Locale.ROOT), subject(a, 2));
                info(s, "Preset §f" + a[1] + "§7 bewaard. Testen: /pyro test " + a[1]);
            }
            case "delete" -> {
                need(a, 2, "/pyro preset delete <naam>");
                if (!presets().contains(a[1])) throw new IllegalArgumentException("Preset '" + a[1] + "' bestaat niet.");
                plugin.getConfig().set("presets." + a[1], null);
                plugin.saveConfig();
                info(s, "Preset verwijderd.");
            }
            default -> throw new IllegalArgumentException("Gebruik: /pyro preset <list|save|delete>");
        }
    }

    void savePreset(String name, TestArena.Subject q) {
        if (!ShowFiles.goodName(name)) throw new IllegalArgumentException("Naam mag alleen a-z, 0-9, - en _ hebben.");
        if (plugin.library().get(name) != null) throw new IllegalArgumentException("'" + name + "' is al de naam van een effect.");
        List<String> wrong = new ArrayList<>();
        q.effect().info().read(q.settings(), plugin.library(), wrong);
        if (!wrong.isEmpty()) throw new IllegalArgumentException(String.join("; ", wrong));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("effect", q.effect().info().id);
        m.putAll(q.settings());
        plugin.getConfig().set("presets." + name, null);
        plugin.getConfig().createSection("presets." + name, m);
        plugin.saveConfig();
    }

    private void rate(CommandSender s, String[] a) {
        need(a, 2, "/pyro rate <effect> <status> [notitie]");
        Results.Status st = Results.Status.of(a[1]);
        if (st == null) throw new IllegalArgumentException("Status is een van: " + String.join(", ", Arrays.stream(Results.Status.values()).map(x -> x.name().toLowerCase(Locale.ROOT)).toList()));
        Effect e = effect(a[0]);
        plugin.results().rate(e, st, String.join(" ", Arrays.copyOfRange(a, 2, a.length)), s.getName());
        info(s, e.info().name + ": §f" + st.title);
    }

    private void results(CommandSender s, String[] a) {
        List<Map<?, ?>> t = plugin.results().tests();
        int n = a.length > 0 && a[0].matches("\\d{1,3}") ? Integer.parseInt(a[0]) : 8;
        if (t.isEmpty()) info(s, "Nog geen metingen.");
        for (Map<?, ?> m : t.subList(Math.max(0, t.size() - n), t.size()))
            s.sendMessage("§8" + m.get("when") + " §f" + m.get("test") + " §7piek " + m.get("peak-per-tick") + "/tick, weg " + m.get("dropped") + ", " + m.get("ms-average") + " ms (max " + m.get("ms-worst") + "), fouten " + ((List<?>) m.get("errors")).size());
        Map<Results.Status, Integer> count = new EnumMap<>(Results.Status.class);
        for (Effect e : plugin.library().all()) count.merge(plugin.results().status(e), 1, Integer::sum);
        count.forEach((k, v) -> s.sendMessage("§7" + k.title + ": §f" + v));
    }

    private void status(CommandSender s) {
        List<PyroEngine.Run> r = plugin.runs();
        info(s, "Profiel §f" + plugin.getConfig().getString("profile") + "§7, server §f" + Math.round(org.bukkit.Bukkit.getAverageTickTime() * 10) / 10.0 + "§7 ms per tick, er spelen §f" + r.size() + "§7 dingen.");
        for (PyroEngine.Run x : r) s.sendMessage("§f" + x.show.name + " §7tick " + x.show.tick() + ", " + x.show.sky.stars() + " sterren, " + Math.round(x.averageMs() * 100) / 100.0 + " ms per tick");
    }

    // ── Shows ─────────────────────────────────────────────────────────────────

    private void show(CommandSender s, String[] a) {
        String what = a.length == 0 ? "list" : a[0].toLowerCase(Locale.ROOT);
        if (what.equals("list")) { info(s, "Shows: §f" + String.join("§8, §f", plugin.shows().names())); return; }
        if (what.equals("replay")) { Runnable r = replay.get(id(s)); if (r == null) err(s, "Je hebt nog geen show gespeeld."); else r.run(); return; }
        need(a, 2, "/pyro show <" + String.join("|", SHOW) + "> <naam>");
        String name = a[1].toLowerCase(Locale.ROOT);
        switch (what) {
            case "new" -> {
                if (plugin.shows().exists(name)) throw new IllegalArgumentException("Show '" + name + "' bestaat al.");
                Show n = new Show(name);
                n.launchers.put("links", new LinkedHashMap<>(Map.of("x", -10)));
                n.launchers.put("midden", new LinkedHashMap<>(Map.of("x", 0)));
                n.launchers.put("rechts", new LinkedHashMap<>(Map.of("x", 10)));
                saved(s, n, "Show gemaakt met drie launchers. Bewerken: /pyro edit " + name);
            }
            case "copy" -> {
                need(a, 3, "/pyro show copy <van> <naar>");
                if (plugin.shows().exists(a[2])) throw new IllegalArgumentException("Show '" + a[2] + "' bestaat al.");
                saved(s, load(name).copy(a[2].toLowerCase(Locale.ROOT)), "Gekopieerd naar " + a[2]);
            }
            case "delete" -> { String e = plugin.shows().delete(name); if (e != null) throw new IllegalArgumentException(e); info(s, "Verwijderd. De laatste versie staat nog in shows/" + name + ".yml.bak"); }
            case "check" -> check(s, name);
            case "play" -> play(s, name, a.length > 2 ? a[2] : "0");
            case "where" -> {
                Location l = plugin.arena().place(s);
                info(s, l == null ? "Nog geen testarena." : "Speelt in " + l.getWorld().getName() + " op " + l.getBlockX() + ", " + l.getBlockY() + ", " + l.getBlockZ());
            }
            default -> throw new IllegalArgumentException("Gebruik: /pyro show <" + String.join("|", SHOW) + ">");
        }
    }

    private static UUID id(CommandSender s) { return s instanceof Player p ? p.getUniqueId() : new UUID(0, 0); }

    Show load(String name) {
        List<String> wrong = new ArrayList<>();
        Show s = plugin.shows().load(name, wrong);
        if (s == null) throw new IllegalArgumentException(String.join("; ", wrong));
        return s;
    }

    private void saved(CommandSender s, Show n, String ok) {
        String e = plugin.shows().save(n);
        if (e != null) throw new IllegalArgumentException(e);
        info(s, ok);
    }

    void check(CommandSender s, String name) {
        List<String> wrong = new ArrayList<>();
        Show show = plugin.shows().load(name, wrong);
        if (show == null) { wrong.forEach(w -> err(s, w)); return; }
        ShowCompiler.Result r = plugin.compile(show, wrong);
        r.errors().forEach(e -> err(s, e));
        r.warnings().forEach(w -> s.sendMessage("§6[Pyro] §e" + w));
        info(s, r.shots().size() + " schoten in " + Math.round(r.length() / 2.0) / 10.0 + " seconden, " + r.errors().size() + " fouten, " + r.warnings().size() + " waarschuwingen.");
    }

    void play(CommandSender s, String name, String from) {
        List<String> wrong = new ArrayList<>();
        Show show = plugin.shows().load(name, wrong);
        if (show == null) { wrong.forEach(w -> err(s, w)); return; }
        int start = show.ticks(from, true);
        ShowCompiler.Result r = plugin.compile(show, wrong);
        if (!r.ok()) err(s, r.errors().size() + " regel(s) met een fout worden overgeslagen. Zie /pyro show check " + name);
        if (r.shots().isEmpty()) { err(s, "Er is niets om af te spelen."); return; }
        Location at = plugin.arena().place(s);
        if (at == null) throw new IllegalArgumentException("Er is nog geen testarena: /pyro arena create");
        plugin.stopAll();
        replay.put(id(s), () -> play(s, name, from));
        if (start > 0 && !r.music().isEmpty()) info(s, "Zonder muziek: Minecraft kan muziek niet halverwege starten.");
        plugin.play("show " + name, r.shots(), at, start, r.music(), r.musicAt(), run -> plugin.arena().report(s, "show " + name, run));
        info(s, "Show §f" + name + "§7 speelt. Stoppen: /pyro stop");
    }

    private void edit(CommandSender s, String[] a) {
        need(a, 1, "/pyro edit <show> [" + String.join("|", EDIT) + "]");
        String name = a[0].toLowerCase(Locale.ROOT);
        ShowEditor ed = plugin.editor();
        if (a.length == 1) { load(name); new Menus(plugin).show(player(s), name, 0); return; }
        String[] v = Arrays.copyOfRange(a, 2, a.length);
        String done = switch (a[1].toLowerCase(Locale.ROOT)) {
            case "add" -> { need(v, 1, "/pyro edit <show> add at=2s effect=ring launcher=midden height=30"); yield ed.add(name, settings(v, 0)); }
            case "set" -> { need(v, 2, "/pyro edit <show> set <regel> naam=waarde"); yield ed.set(name, nr(v[0]), settings(v, 1)); }
            case "unset" -> { need(v, 2, "/pyro edit <show> unset <regel> <naam>"); yield ed.unset(name, nr(v[0]), v[1]); }
            case "del" -> { need(v, 1, "/pyro edit <show> del <regel>"); yield ed.delete(name, nr(v[0])); }
            case "dup" -> { need(v, 1, "/pyro edit <show> dup <regel> [tijd]"); yield ed.duplicate(name, nr(v[0]), v.length > 1 ? v[1] : null); }
            case "launcher" -> { need(v, 2, "/pyro edit <show> launcher <naam> x=0 y=0 z=0 lean=0 forward=0 (of: delete)"); yield ed.launcher(name, v[0], v[1].equals("delete") ? null : settings(v, 1)); }
            case "bpm", "offset", "music" -> { need(v, 1, "/pyro edit <show> " + a[1] + " <waarde>"); yield ed.head(name, a[1].toLowerCase(Locale.ROOT), v[0]); }
            case "undo" -> ed.undo(name);
            case "test" -> { need(v, 1, "/pyro edit <show> test <regel>"); testLine(s, name, nr(v[0])); yield null; }
            default -> throw new IllegalArgumentException("Gebruik: /pyro edit <show> <" + String.join("|", EDIT) + ">");
        };
        if (done != null) info(s, done);
    }

    /** Plays one line of the timeline, from its own moment. */
    void testLine(CommandSender s, String name, int line) {
        Show show = load(name);
        Map<String, Object> l = new LinkedHashMap<>(plugin.editor().line(show, line));
        l.put("at", 0);
        show.timeline.clear();
        show.timeline.add(l);
        ShowCompiler.Result r = plugin.compile(show, List.of());
        r.errors().forEach(e -> err(s, e));
        Location at = plugin.arena().place(s);
        if (at == null) throw new IllegalArgumentException("Er is nog geen testarena: /pyro arena create");
        if (r.shots().isEmpty()) return;
        plugin.stopAll();
        plugin.arena().remember(s, () -> testLine(s, name, line));
        String text = "show " + name + " regel " + line;
        plugin.play(text, r.shots(), at, 0, "", 0, run -> plugin.arena().report(s, text, run));
    }

    private static int nr(String s) {
        if (!s.matches("\\d{1,4}")) throw new IllegalArgumentException("'" + s + "' is geen regelnummer");
        return Integer.parseInt(s);
    }

    // ── Tab completion ────────────────────────────────────────────────────────

    @Override public List<String> onTabComplete(CommandSender s, Command c, String label, String[] a) {
        String last = a[a.length - 1].toLowerCase(Locale.ROOT);
        return options(a, last).filter(o -> o.toLowerCase(Locale.ROOT).startsWith(last)).limit(100).toList();
    }

    private Stream<String> options(String[] a, String last) {
        if (a.length == 1) return SUBS.stream();
        Stream<String> effects = plugin.library().all().stream().map(e -> e.info().id);
        String sub = a[0].toLowerCase(Locale.ROOT);
        return switch (sub) {
            case "test", "compare", "sequence" -> {
                if (a.length == 2) yield Stream.concat(effects, presets().stream());
                Stream<String> params = params(lastEffect(a, 1), last);
                yield sub.equals("test") || last.contains("=") ? params : Stream.concat(params, effects);
            }
            case "info" -> a.length == 2 ? effects : Stream.empty();
            case "rate" -> a.length == 2 ? effects : a.length == 3 ? Arrays.stream(Results.Status.values()).map(x -> x.name().toLowerCase(Locale.ROOT)) : Stream.empty();
            case "arena" -> a.length == 2 ? Stream.of("create", "here", "tp", "fly", "leave") : Stream.empty();
            case "sound" -> a.length == 2 ? Arrays.stream(Canvas.Cue.values()).map(x -> x.name().toLowerCase(Locale.ROOT)) : Stream.empty();
            case "choreo" -> a.length == 2 ? Choreography.all().keySet().stream() : choreoParams(last);
            case "profile" -> Stream.of("low", "balanced", "high");
            case "preset" -> a.length == 2 ? Stream.of("list", "save", "delete") : a[1].equals("delete") ? presets().stream() : a.length == 4 ? effects : a.length > 4 ? params(plugin.library().get(a[3]), last) : Stream.empty();
            case "show" -> a.length == 2 ? SHOW.stream() : a.length == 3 && !a[1].equals("new") ? plugin.shows().names().stream() : Stream.empty();
            case "edit" -> a.length == 2 ? plugin.shows().names().stream() : a.length == 3 ? EDIT.stream() : editOptions(a, last);
            default -> Stream.empty();
        };
    }

    private Effect lastEffect(String[] a, int from) {
        for (int i = a.length - 2; i >= from; i--) {
            Effect e = plugin.library().get(a[i]);
            if (e == null && presets().contains(a[i])) e = plugin.library().get(plugin.getConfig().getString("presets." + a[i] + ".effect"));
            if (e != null) return e;
        }
        return null;
    }

    private Stream<String> choreoParams(String last) {
        if (last.startsWith("effect=")) return plugin.library().all().stream().map(e -> "effect=" + e.info().id);
        if (last.startsWith("colors=")) return Palette.names().stream().map(n -> "colors=" + n);
        return Stream.of("effect=", "shots=", "gap=", "angle=", "height=", "colors=");
    }

    private Stream<String> params(Effect e, String last) {
        if (e == null) return Stream.empty();
        for (ParamSpec p : e.info().params().values()) if (last.startsWith(p.name() + "=")) return switch (p.type()) {
            case NUMBER -> Stream.of(p.name() + "=" + ParamSpec.fmt((Double) p.def()));
            case COLORS -> Palette.names().stream().map(n -> p.name() + "=" + n);
            case EFFECT -> plugin.library().all().stream().map(x -> p.name() + "=" + x.info().id);
            case DETAIL -> plugin.library().all().stream().filter(x -> x instanceof Effect.Detail).map(x -> p.name() + "=" + x.info().id);
            case TEXT -> Stream.of(p.name() + "=" + p.def());
        };
        return e.info().params().keySet().stream().map(k -> k + "=");
    }

    private Stream<String> editOptions(String[] a, String last) {
        Show s = plugin.shows().load(a[1], new ArrayList<>());
        if (s == null) return Stream.empty();
        String what = a[2].toLowerCase(Locale.ROOT);
        if (what.equals("launcher")) return a.length == 4 ? s.launchers.keySet().stream() : Stream.of("x=", "y=", "z=", "lean=", "forward=", "delete");
        if (!what.equals("add") && a.length == 4) return java.util.stream.IntStream.rangeClosed(1, s.timeline.size()).mapToObj(String::valueOf);
        if (!what.equals("add") && !what.equals("set")) return Stream.empty();
        if (last.startsWith("effect=")) return plugin.library().all().stream().map(e -> "effect=" + e.info().id);
        if (last.startsWith("choreo=")) return Choreography.all().keySet().stream().map(e -> "choreo=" + e);
        if (last.startsWith("part=")) return s.parts.keySet().stream().map(e -> "part=" + e);
        if (last.startsWith("launchers=")) return Stream.concat(Stream.of("launchers=all"), s.launchers.keySet().stream().map(e -> "launchers=" + e));
        Effect e = null;
        for (String w : a) if (w.startsWith("effect=")) e = plugin.library().get(w.substring(7));
        if (e == null && what.equals("set") && a[3].matches("\\d{1,4}") && Integer.parseInt(a[3]) >= 1 && Integer.parseInt(a[3]) <= s.timeline.size())
            e = plugin.library().get(String.valueOf(s.timeline.get(Integer.parseInt(a[3]) - 1).get("effect")));
        return Stream.concat(Stream.of("at=", "effect=", "choreo=", "part=", "launchers=", "lean=", "repeat=", "every=", "mirror="), params(e, last));
    }
}
