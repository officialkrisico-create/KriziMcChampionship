package nl.kmc.pyro.plugin;

import nl.kmc.kmccore.gui.Gui;
import nl.kmc.pyro.engine.*;
import nl.kmc.pyro.show.*;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.function.BiConsumer;

/** The menus of /pyro. They do nothing by themselves: every button is a command or a change by {@link ShowEditor}. */
final class Menus {

    private final PyroEngine plugin;

    Menus(PyroEngine plugin) { this.plugin = plugin; }

    /** A page of buttons that know left from right. */
    private static final class Page extends Gui {
        private final Map<Integer, BiConsumer<Player, Boolean>> clicks = new HashMap<>();
        Page(String title, int rows) { super(title, rows); }
        Page put(int slot, Material m, String name, BiConsumer<Player, Boolean> click, String... lore) {
            set(slot, item(m, name, lore));
            if (click != null) clicks.put(slot, click);
            return this;
        }
        @Override public void handleClick(Player p, int slot, boolean right) {
            var c = clicks.get(slot);
            if (c == null) return;
            try { c.accept(p, right); } catch (IllegalArgumentException e) { PyroCommand.err(p, e.getMessage()); }
        }
        void show(Player p) { fillEmpty(); open(p); }
    }

    private static Material icon(EffectInfo.Group g) {
        return switch (g) {
            case BOUQUET -> Material.FIREWORK_STAR; case HANGING -> Material.WEEPING_VINES; case MOTION -> Material.FEATHER; case DETAIL -> Material.GLOWSTONE_DUST;
            case SHAPE -> Material.HEART_OF_THE_SEA; case GROUND -> Material.BLAZE_POWDER; case SOUND -> Material.NOTE_BLOCK; case PATTERN -> Material.FIREWORK_ROCKET;
        };
    }

    void main(Player p) {
        Page g = new Page("&8Pyro Engine", 4);
        int slot = 9;
        for (EffectInfo.Group x : EffectInfo.Group.values()) g.put(slot++, icon(x), "&6" + x.title, (q, r) -> group(q, x, 0), "&7" + plugin.library().in(x).size() + " effecten");
        g.put(17, Material.COMPASS, "&bChoreografieën", (q, r) -> choreos(q), "&7Patronen over meerdere launchers");
        g.put(20, Material.WRITABLE_BOOK, "&dShows", (q, r) -> shows(q, 0), "&7Maken, bewerken en afspelen");
        g.put(22, Material.REPEATER, "&aLaatste test opnieuw", (q, r) -> { q.closeInventory(); if (!plugin.arena().again(q)) PyroCommand.err(q, "Je hebt nog niets getest."); });
        g.put(24, Material.BARRIER, "&cAlles stoppen", (q, r) -> plugin.stopAll());
        g.put(30, Material.ENDER_PEARL, "&eNaar de testarena", (q, r) -> q.performCommand("pyro arena " + (plugin.arena().middle() == null ? "create" : "tp")));
        g.put(32, Material.COMPARATOR, "&eProfiel: &f" + plugin.getConfig().getString("profile"), (q, r) -> {
            List<String> all = List.of("low", "balanced", "high");
            plugin.setProfile(all.get((all.indexOf(plugin.getConfig().getString("profile")) + 1) % 3));
            main(q);
        }, "&7Klik voor het volgende", "&7low = lichtst, high = mooist");
        g.show(p);
    }

    private void group(Player p, EffectInfo.Group x, int page) {
        Page g = new Page("&8" + x.title, 3);
        int slot = 0;
        for (Effect e : plugin.library().in(x)) {
            EffectInfo i = e.info();
            if (slot >= 18) break;
            g.put(slot++, icon(x), "&6" + i.name, (q, r) -> { if (r) effect(q, e, new LinkedHashMap<>()); else { q.closeInventory(); plugin.arena().test(q, List.of(new TestArena.Subject(e, Map.of())), -1); } }, lore(i.real, "&8" + plugin.results().status(e).title, "&eLinks: afvuren", "&eRechts: instellen"));
        }
        g.put(22, Material.ARROW, "&7Terug", (q, r) -> main(q));
        g.show(p);
    }

    /** Long text over several lines, then the fixed lines. */
    private static String[] lore(String text, String... more) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String w : text.split(" ")) { if (line.length() + w.length() > 38) { out.add("&7" + line); line.setLength(0); } line.append(line.isEmpty() ? "" : " ").append(w); }
        if (!line.isEmpty()) out.add("&7" + line);
        out.addAll(List.of(more));
        return out.toArray(String[]::new);
    }

    static double step(ParamSpec p) {
        double range = p.max() - p.min();
        if (range <= 0.3) return 0.004;
        if (range <= 1) return 0.05;
        if (range <= 5) return 0.25;
        if (range <= 60) return 1;
        return range <= 200 ? 5 : 10;
    }

    /** Buttons for every setting: left up, right down, colours and names through the chat. */
    private void settings(Page g, Effect e, Map<String, Object> now, java.util.function.Consumer<Player> again, BiConsumer<Player, Map<String, Object>> set) {
        int slot = 0;
        for (ParamSpec s : e.info().params().values()) {
            if (slot >= 27) break;
            Object v = now.getOrDefault(s.name(), s.def());
            boolean own = now.containsKey(s.name());
            String shown = v instanceof Number n ? ParamSpec.fmt(n.doubleValue()) : String.valueOf(v).isEmpty() ? "geen" : String.valueOf(v);
            if (s.type() == ParamSpec.Type.NUMBER) {
                g.put(slot++, own ? Material.LIME_DYE : Material.GRAY_DYE, "&e" + s.name() + ": &f" + shown, (p, right) -> {
                    double d = Double.parseDouble(String.valueOf(now.getOrDefault(s.name(), s.def()))) + (right ? -1 : 1) * step(s);
                    set.accept(p, Map.of(s.name(), Math.max(s.min(), Math.min(s.max(), Math.round(d * 1000) / 1000.0))));
                    again.accept(p);
                }, lore(s.help(), "&8" + ParamSpec.fmt(s.min()) + " tot " + ParamSpec.fmt(s.max()), "&eLinks: omhoog, rechts: omlaag"));
            } else g.put(slot++, s.type() == ParamSpec.Type.COLORS ? Material.CYAN_DYE : Material.NAME_TAG, "&e" + s.name() + ": &f" + shown, (p, right) ->
                    ask(p, s.name() + " (" + s.help() + "; 'none' = geen)", t -> { set.accept(p, Map.of(s.name(), t.equals("none") ? "" : t)); again.accept(p); }, again), lore(s.help(), "&eKlik: typen in de chat"));
        }
    }

    private void ask(Player p, String what, java.util.function.Consumer<String> then, java.util.function.Consumer<Player> onError) {
        plugin.core().getChatInput().await(p, what, t -> {
            try { then.accept(t.trim()); }
            catch (IllegalArgumentException e) { PyroCommand.err(p, e.getMessage()); if (onError != null) onError.accept(p); }
        });
    }

    private void effect(Player p, Effect e, Map<String, Object> now) {
        Page g = new Page("&8" + e.info().name, 5);
        settings(g, e, now, q -> effect(q, e, now), (q, change) -> {
            Map<String, Object> next = new LinkedHashMap<>(now);
            next.putAll(change);
            List<String> wrong = new ArrayList<>();
            e.info().read(next, plugin.library(), wrong);
            if (!wrong.isEmpty()) throw new IllegalArgumentException(String.join("; ", wrong));
            now.putAll(change);
        });
        g.put(36, Material.ARROW, "&7Terug", (q, r) -> group(q, e.info().group, 0));
        g.put(38, Material.FIREWORK_ROCKET, "&aAfvuren", (q, r) -> { q.closeInventory(); plugin.arena().test(q, List.of(new TestArena.Subject(e, new LinkedHashMap<>(now))), -1); });
        g.put(39, Material.SPYGLASS, "&bVergelijken met standaard", (q, r) -> { q.closeInventory(); plugin.arena().test(q, List.of(new TestArena.Subject(e, Map.of()), new TestArena.Subject(e, new LinkedHashMap<>(now))), -1); }, "&7Links standaard, rechts jouw versie");
        g.put(40, Material.WRITABLE_BOOK, "&dBewaren als preset", (q, r) -> ask(q, "Naam van de preset", t -> { new PyroCommand(plugin).savePreset(t.toLowerCase(Locale.ROOT), new TestArena.Subject(e, now)); PyroCommand.info(q, "Preset bewaard."); }, null));
        g.put(41, Material.BOOK, "&eUitleg", (q, r) -> { q.closeInventory(); new PyroCommand(plugin).info(q, e); });
        Results.Status st = plugin.results().status(e);
        g.put(42, Material.GOLD_INGOT, "&6Oordeel: &f" + st.title, (q, r) -> {
            Results.Status[] all = Results.Status.values();
            plugin.results().rate(e, all[Math.floorMod(st.ordinal() + (r ? -1 : 1), all.length)], plugin.results().note(e), q.getName());
            effect(q, e, now);
        }, "&7Links volgende, rechts vorige");
        g.put(44, Material.LAVA_BUCKET, "&cAlles standaard", (q, r) -> effect(q, e, new LinkedHashMap<>()));
        g.show(p);
    }

    private void choreos(Player p) {
        Page g = new Page("&8Choreografieën", 3);
        int slot = 0;
        for (Choreography.Kind k : Choreography.all().values()) g.put(slot++, Material.COMPASS, "&b" + k.name(), (q, r) -> { q.closeInventory(); plugin.arena().choreo(q, k.id(), Map.of()); }, lore(k.help(), "&8effect: " + k.effect(), "&eKlik: op vijf launchers"));
        g.put(22, Material.ARROW, "&7Terug", (q, r) -> main(q));
        g.show(p);
    }

    // ── Shows ─────────────────────────────────────────────────────────────────

    private void shows(Player p, int page) {
        Page g = new Page("&8Shows", 6);
        List<String> all = plugin.shows().names();
        for (int i = 0; i < 45 && page * 45 + i < all.size(); i++) {
            String n = all.get(page * 45 + i);
            g.put(i, Material.FILLED_MAP, "&d" + n, (q, r) -> { if (r) { q.closeInventory(); new PyroCommand(plugin).play(q, n, "0"); } else show(q, n, 0); }, "&eLinks: bewerken", "&eRechts: afspelen");
        }
        if (page > 0) g.put(48, Material.ARROW, "&7Vorige", (q, r) -> shows(q, page - 1));
        if ((page + 1) * 45 < all.size()) g.put(50, Material.ARROW, "&7Volgende", (q, r) -> shows(q, page + 1));
        g.put(45, Material.ARROW, "&7Terug", (q, r) -> main(q));
        g.put(49, Material.WRITABLE_BOOK, "&aNieuwe show", (q, r) -> ask(q, "Naam van de show", t -> { q.performCommand("pyro show new " + t.toLowerCase(Locale.ROOT).replace(' ', '-')); shows(q, page); }, null));
        g.show(p);
    }

    private static String time(int ticks) { return ticks / 1200 + ":" + String.format(Locale.ROOT, "%05.2f", ticks % 1200 / 20.0); }

    void show(Player p, String name, int page) {
        Show s = plugin.editor().load(name);
        ShowCompiler.Result c = plugin.compile(s, List.of());
        Page g = new Page("&8Show: " + name, 6);
        for (int i = 0; i < 36 && page * 36 + i < s.timeline.size(); i++) {
            int nr = page * 36 + i + 1;
            Map<String, Object> l = s.timeline.get(nr - 1);
            String what = l.containsKey("choreo") ? "choreo" : l.containsKey("part") ? "part" : "effect";
            List<String> lore = new ArrayList<>();
            l.forEach((k, v) -> { if (!k.equals(what)) lore.add("&7" + k + ": &f" + v); });
            boolean bad = c.errors().stream().anyMatch(e -> e.startsWith("timeline regel " + nr + ":"));
            if (bad) lore.add("&cHier zit een fout in: /pyro show check " + name);
            lore.add("&eLinks: bewerken, rechts: testen");
            Effect e = plugin.library().get(String.valueOf(l.get("effect")));
            g.put(i, bad ? Material.RED_CONCRETE : what.equals("choreo") ? Material.COMPASS : what.equals("part") ? Material.PAPER : e == null ? Material.BARRIER : icon(e.info().group),
                    "&f" + time(ShowEditor.at(s, l)) + " &6" + l.get(what), (q, r) -> { if (r) { q.closeInventory(); new PyroCommand(plugin).testLine(q, name, nr); } else line(q, name, nr); }, lore.toArray(String[]::new));
        }
        if (page > 0) g.put(36, Material.ARROW, "&7Vorige", (q, r) -> show(q, name, page - 1));
        if ((page + 1) * 36 < s.timeline.size()) g.put(44, Material.ARROW, "&7Volgende", (q, r) -> show(q, name, page + 1));
        g.put(45, Material.ARROW, "&7Terug", (q, r) -> shows(q, 0));
        g.put(46, Material.LIME_CONCRETE, "&aAfspelen", (q, r) -> { q.closeInventory(); new PyroCommand(plugin).play(q, name, "0"); });
        g.put(47, Material.CLOCK, "&aAfspelen vanaf...", (q, r) -> ask(q, "Vanaf welk moment? (40, 2s, 1:30 of 16b)", t -> new PyroCommand(plugin).play(q, name, t), null));
        g.put(48, Material.EMERALD, "&aRegel toevoegen", (q, r) -> ask(q, "Regel, bijvoorbeeld: at=2s effect=ring launchers=all height=30", t -> { PyroCommand.info(q, plugin.editor().add(name, PyroCommand.settings(t.split("\\s+"), 0))); show(q, name, page); }, x -> show(x, name, page)));
        g.put(49, Material.DISPENSER, "&bLaunchers &7(" + s.launchers.size() + ")", (q, r) -> launchers(q, name));
        g.put(50, Material.JUKEBOX, "&bMuziek: &f" + (s.music.isBlank() ? "geen" : s.music), (q, r) -> ask(q, r ? "bpm (tellen per minuut, 0 = geen)" : "Naam van het geluid, of none", t -> { PyroCommand.info(q, plugin.editor().head(name, r ? "bpm" : "music", t)); show(q, name, page); }, x -> show(x, name, page)),
                "&7bpm: &f" + ParamSpec.fmt(s.bpm) + "&7, eerste tel op &f" + ParamSpec.fmt(s.offset) + "s", "&eLinks: muziek, rechts: bpm");
        g.put(51, Material.SPIDER_EYE, "&eOngedaan maken", (q, r) -> { PyroCommand.info(q, plugin.editor().undo(name)); show(q, name, page); });
        g.put(52, c.ok() ? Material.LIME_DYE : Material.RED_DYE, c.ok() ? "&aGeen fouten" : "&c" + c.errors().size() + " fout(en)", (q, r) -> { q.closeInventory(); new PyroCommand(plugin).check(q, name); }, "&7" + c.shots().size() + " schoten, " + time(c.length()));
        g.put(53, Material.BARRIER, "&cStop", (q, r) -> plugin.stopAll());
        g.show(p);
    }

    private void line(Player p, String name, int nr) {
        Show s = plugin.editor().load(name);
        Map<String, Object> l = plugin.editor().line(s, nr);
        Effect e = l.containsKey("choreo") ? null : plugin.library().get(String.valueOf(l.get("effect")));
        Page g = new Page("&8" + name + " regel " + nr, 6);
        java.util.function.Consumer<Player> again = q -> {
            Show now = plugin.editor().load(name);
            if (nr <= now.timeline.size() && now.timeline.get(nr - 1).equals(l)) line(q, name, nr); else show(q, name, (nr - 1) / 36);
        };
        if (e != null) settings(g, e, l, q -> line(q, name, nr), (q, change) -> plugin.editor().set(name, nr, change));
        g.put(36, Material.CLOCK, "&eTijd: &f" + l.get("at"), (q, r) -> ask(q, "Nieuwe tijd (40, 2s, 1:30 of 16b)", t -> { PyroCommand.info(q, plugin.editor().set(name, nr, Map.of("at", t))); show(q, name, (nr - 1) / 36); }, again));
        g.put(37, Material.FIREWORK_ROCKET, "&eAnder effect", (q, r) -> ask(q, "Naam van het effect (zie /pyro list)", t -> { plugin.editor().set(name, nr, Map.of("effect", t.toLowerCase(Locale.ROOT))); line(q, name, nr); }, again), "&7De andere instellingen worden standaard");
        g.put(38, Material.DISPENSER, "&eLaunchers: &f" + l.getOrDefault("launchers", l.getOrDefault("launcher", "all")), (q, r) -> ask(q, "Launchers met komma's, of all (" + String.join(", ", s.launchers.keySet()) + ")", t -> { plugin.editor().set(name, nr, Map.of("launchers", t.replace(" ", ""))); line(q, name, nr); }, again));
        g.put(39, Material.NAME_TAG, "&eIets anders instellen", (q, r) -> ask(q, "naam=waarde, bijvoorbeeld lean=20 repeat=3 every=1s", t -> { plugin.editor().set(name, nr, PyroCommand.settings(t.split("\\s+"), 0)); show(q, name, (nr - 1) / 36); }, again), "&7lean, repeat, every, mirror, shots, gap ...");
        g.put(45, Material.ARROW, "&7Terug", (q, r) -> show(q, name, (nr - 1) / 36));
        g.put(47, Material.LIME_CONCRETE, "&aDeze regel testen", (q, r) -> { q.closeInventory(); new PyroCommand(plugin).testLine(q, name, nr); });
        g.put(49, Material.PAPER, "&bKopiëren", (q, r) -> { PyroCommand.info(q, plugin.editor().duplicate(name, nr, null)); show(q, name, (nr - 1) / 36); }, "&7Een seconde later");
        g.put(51, Material.SPIDER_EYE, "&eOngedaan maken", (q, r) -> { PyroCommand.info(q, plugin.editor().undo(name)); show(q, name, (nr - 1) / 36); });
        g.put(53, Material.LAVA_BUCKET, "&cVerwijderen", (q, r) -> { PyroCommand.info(q, plugin.editor().delete(name, nr)); show(q, name, 0); }, "&7Met ongedaan maken krijg je hem terug");
        g.show(p);
    }

    private void launchers(Player p, String name) {
        Show s = plugin.editor().load(name);
        Page g = new Page("&8" + name + " launchers", 6);
        int slot = 0;
        for (var e : s.launchers.entrySet()) {
            if (slot >= 45) break;
            String n = e.getKey();
            List<String> lore = new ArrayList<>();
            for (String k : List.of("x", "y", "z", "lean", "forward")) lore.add("&7" + k + ": &f" + e.getValue().getOrDefault(k, 0));
            lore.add("&eLinks: aanpassen, rechts: verwijderen");
            g.put(slot++, Material.DISPENSER, "&b" + n, (q, r) -> {
                if (r) { PyroCommand.info(q, plugin.editor().launcher(name, n, null)); launchers(q, name); }
                else ask(q, "Instellingen, bijvoorbeeld: x=-10 z=0 lean=5", t -> { plugin.editor().launcher(name, n, PyroCommand.settings(t.split("\\s+"), 0)); launchers(q, name); }, x -> launchers(x, name));
            }, lore.toArray(String[]::new));
        }
        g.put(45, Material.ARROW, "&7Terug", (q, r) -> show(q, name, 0));
        g.put(49, Material.EMERALD, "&aLauncher toevoegen", (q, r) -> ask(q, "Naam en plek, bijvoorbeeld: achter x=0 z=-10", t -> {
            String[] w = t.split("\\s+");
            plugin.editor().launcher(name, w[0].toLowerCase(Locale.ROOT), PyroCommand.settings(w, 1));
            launchers(q, name);
        }, x -> launchers(x, name)), "&7x = rechts, y = omhoog, z = naar het publiek", "&7lean = graden opzij, forward = naar het publiek");
        g.show(p);
    }
}
