package nl.kmc.kmccore.scoring;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import nl.kmc.core.domain.KMCTeam;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.lang.LanguageManager;
import nl.kmc.kmccore.models.PlayerData;
import nl.kmc.kmccore.scoring.PointsLedger.Entry;
import nl.kmc.kmccore.scoring.PointsLedger.GameInfo;
import nl.kmc.kmccore.tournament.EventEndSequence;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;

import java.util.*;

/**
 * The personal end-of-event book: a clickable table of contents and then YOUR tournament - final result, highlights, game by game, where the points
 * came from, your team, the standings, the awards, your track records and everything you ever did in KMC. Built from the points ledger, in the
 * reader's own language. A section that is too long for one page continues on the next, see {@link BookPages}.
 */
public final class StatsBook {

    /** The title with its line, and the empty line with the link back. */
    private static final int USED = 4;

    /** One chapter: the key of its title and its blocks of text (a block is never cut in two). */
    private record Section(String key, List<String> blocks) { }

    private StatsBook() {}

    private static org.bukkit.NamespacedKey key() {
        return new org.bukkit.NamespacedKey("kmc", "statsbook");
    }

    /** True for the personal book this class builds (tagged, or an older one: author KMC, title "KMC #n"). */
    public static boolean isStatsBook(ItemStack it) {
        if (it == null || it.getType() != Material.WRITTEN_BOOK || !it.hasItemMeta()) return false;
        if (!(it.getItemMeta() instanceof BookMeta m)) return false;
        if (m.getPersistentDataContainer().has(key(), org.bukkit.persistence.PersistentDataType.BYTE)) return true;
        String author = m.hasAuthor() ? net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(m.author()) : "";
        String title = m.hasTitle() ? net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(m.title()) : "";
        return "KMC".equals(author) && title.startsWith("KMC #");
    }

    /** Takes the statsbook out of the inventory of every online player (a new tournament starts). */
    public static int removeFromAll() {
        int n = 0;
        for (Player p : org.bukkit.Bukkit.getOnlinePlayers()) n += removeFrom(p);
        return n;
    }

    public static int removeFrom(Player p) {
        int n = 0;
        var inv = p.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            if (isStatsBook(inv.getItem(i))) { inv.setItem(i, null); n++; }
        }
        if (isStatsBook(p.getItemOnCursor())) { p.setItemOnCursor(null); n++; }
        return n;
    }

    public static ItemStack build(KMCCore plugin, Player viewer, int edition) {
        ItemStack book = new ItemStack(Material.WRITTEN_BOOK);
        BookMeta meta = (BookMeta) book.getItemMeta();
        if (meta == null) return book;
        LanguageManager lm = plugin.getLanguageManager();
        UUID me = viewer.getUniqueId();

        meta.getPersistentDataContainer().set(key(), org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);
        meta.author(Component.text("KMC", NamedTextColor.GOLD, TextDecoration.BOLD));
        meta.title(Component.text("KMC #" + edition, NamedTextColor.GOLD));

        var ledger = plugin.getPointsLedger();
        List<Entry> mine = ledger.forPlayer(me);
        List<GameInfo> played = new ArrayList<>();
        for (GameInfo g : ledger.games()) if (!ledger.forGame(g.seq()).isEmpty()) played.add(g);

        List<Section> sections = new ArrayList<>(List.of(
                new Section("result", result(plugin, lm, viewer, mine)),
                new Section("best", best(plugin, lm, viewer, played)),
                new Section("games", gameLines(plugin, lm, viewer, played)),
                new Section("reasons", reasons(lm, viewer, mine)),
                new Section("team", team(plugin, lm, viewer)),
                new Section("standings", standings(plugin, lm, viewer)),
                new Section("awards", awards(plugin, lm, viewer)),
                new Section("records", records(plugin, lm, viewer)),
                new Section("ever", ever(plugin, lm, viewer))));

        // the text first, then the page numbers: the contents on the cover link to them
        List<Component> pages = new ArrayList<>();
        Map<String, Integer> at = new LinkedHashMap<>();
        for (Section s : sections) {
            if (s.blocks().isEmpty()) continue;
            String title = "§4§l" + lm.tr(viewer, "book.p." + s.key());
            var parts = BookPages.split(s.blocks(), USED + BookPages.lines(title + " §89/9") - 1);       // a long title takes two lines
            at.put(s.key(), pages.size() + 2);
            for (int i = 0; i < parts.size(); i++) {
                String more = parts.size() > 1 ? " §8" + (i + 1) + "/" + parts.size() : "";
                pages.add(ld(title + more + "\n§8━━━━━━━━━━━━\n" + String.join("\n", parts.get(i))).append(back(lm, viewer)));
            }
        }
        pages.add(0, cover(plugin, lm, viewer, edition, at));

        meta.addPages(pages.toArray(new Component[0]));
        book.setItemMeta(meta);
        return book;
    }

    // ── Pages ─────────────────────────────────────────────────────────────────

    private static Component cover(KMCCore plugin, LanguageManager lm, Player v, int edition, Map<String, Integer> at) {
        KMCTeam team = plugin.getTeamManager().getTeamByPlayer(v.getUniqueId());
        KMCTeam champ = plugin.getTournamentManager().getFinalStandings().stream().findFirst().orElse(null);
        StringBuilder head = new StringBuilder();
        head.append("§4§lKMC #").append(edition).append("\n§0").append(v.getName()).append("\n");
        if (team != null) head.append("§0").append(strip(team.getDisplayName())).append("\n");
        if (champ != null) {
            String line = "§6★ §0" + lm.tr(v, "book.champion", strip(champ.getDisplayName()));
            head.append(BookPages.lines(line) == 1 ? line : "§6★ §0" + strip(champ.getDisplayName())).append("\n");
        }
        if (BookPages.lines(head.toString()) + at.size() < BookPages.LINES) head.append("\n");       // an empty line, when there is room for one

        Component page = ld(head.toString());
        for (var e : at.entrySet()) page = page.append(link(lm.tr(v, "book.p." + e.getKey()), e.getValue()));
        return page;
    }

    private static List<String> result(KMCCore plugin, LanguageManager lm, Player v, List<Entry> mine) {
        UUID me = v.getUniqueId();
        var board = plugin.getPlayerDataManager().getLeaderboard();
        int rank = 0;
        for (int i = 0; i < board.size(); i++) if (board.get(i).getUuid().equals(me)) { rank = i + 1; break; }
        PlayerData pd = plugin.getPlayerDataManager().get(me);
        int points = pd != null ? pd.getPoints() : sum(mine);
        KMCTeam team = plugin.getTeamManager().getTeamByPlayer(me);
        int teamRank = 0;
        var teams = plugin.getTournamentManager().getFinalStandings();
        for (int i = 0; i < teams.size(); i++) if (team != null && teams.get(i).getId().equals(team.getId())) teamRank = i + 1;
        int[] medals = plugin.getTournamentDataStore().getMedals(me);

        List<String> l = new ArrayList<>();
        l.add("§0" + lm.tr(v, "book.points") + ": §4§l" + points);
        if (rank > 0) l.add("§0" + lm.tr(v, "book.rank") + ": §4#" + rank + "§8/" + board.size());
        if (team != null && teamRank > 0) l.add("§0" + lm.tr(v, "book.team-rank") + ": §4#" + teamRank + "§8/" + teams.size());
        if (pd != null) {
            l.add("§0" + lm.tr(v, "book.kills") + ": §4" + pd.getKills());
            l.add("§0" + lm.tr(v, "book.out") + ": §4" + pd.getDeaths());
            l.add("§0" + lm.tr(v, "book.games-won") + ": §4" + pd.getWins() + "§8/" + pd.getGamesPlayed());
        }
        l.add("§0" + lm.tr(v, "book.medals") + ": §6" + medals[0] + "§8/§7" + medals[1] + "§8/§c" + medals[2]);
        return l;
    }

    /** One player's result in one game, compared without the multiplier. */
    private record Played(String name, int points, int base, int place, int players) { }

    private static List<Played> played(KMCCore plugin, UUID me, List<GameInfo> games) {
        List<Played> out = new ArrayList<>();
        for (GameInfo g : games) {
            var es = plugin.getPointsLedger().forGame(g.seq());
            var byPlayer = PointsLedger.byPlayer(es);
            int pts = byPlayer.getOrDefault(me, 0), base = 0;
            for (Entry e : es) if (me.equals(e.player())) base += e.base();
            int place = pts == 0 ? 0 : 1 + (int) byPlayer.values().stream().filter(p -> p > pts).count();
            var game = plugin.getGameManager().getGame(g.gameId());
            out.add(new Played(strip(game != null ? game.getDisplayName() : String.valueOf(g.gameId())), pts, base, place, byPlayer.size()));
        }
        return out;
    }

    private static List<String> best(KMCCore plugin, LanguageManager lm, Player v, List<GameInfo> games) {
        UUID me = v.getUniqueId();
        List<String> l = new ArrayList<>();
        List<Played> mine = played(plugin, me, games).stream().filter(p -> p.points() > 0).toList();
        if (mine.isEmpty()) return List.of("§8" + lm.tr(v, "book.none"));
        Played top = mine.stream().max(Comparator.comparingInt(Played::base)).orElseThrow();
        Played high = mine.stream().min(Comparator.comparingInt(Played::place)).orElseThrow();
        l.add("§0" + lm.tr(v, "book.best-game") + "\n §4" + top.name() + " §8+" + top.base());
        l.add("§0" + lm.tr(v, "book.best-place") + "\n §4#" + high.place() + " §8" + high.name());
        l.add("§0" + lm.tr(v, "book.average-place") + ": §4" + String.format(Locale.ROOT, "%.1f", mine.stream().mapToInt(Played::place).average().orElse(0)));
        int most = 0;
        String where = "";
        Map<String, Integer> times = new HashMap<>();
        for (var h : plugin.getPointsLedger().highlights()) if (me.equals(h.player())) times.merge(h.category(), h.value(), Integer::sum);
        for (GameInfo g : games) {
            int k = plugin.getStatsHub() == null ? 0 : plugin.getStatsHub().count(g.seq(), "kill").getOrDefault(me, 0);
            var game = plugin.getGameManager().getGame(g.gameId());
            if (k > most) { most = k; where = strip(game != null ? game.getDisplayName() : g.gameId()); }
        }
        if (most > 0) l.add("§0" + lm.tr(v, "book.most-kills") + "\n §4" + most + " §8" + where);
        if (times.getOrDefault("clutch", 0) > 0) l.add("§0" + lm.tr(v, "book.clutches") + ": §4" + times.get("clutch"));
        if (times.getOrDefault("game_mvp", 0) > 0) l.add("§0" + lm.tr(v, "book.game-mvp") + ": §4" + times.get("game_mvp") + "x");
        return l;
    }

    private static List<String> gameLines(KMCCore plugin, LanguageManager lm, Player v, List<GameInfo> games) {
        List<String> l = new ArrayList<>();
        int i = 0;
        for (Played p : played(plugin, v.getUniqueId(), games))
            l.add("§0" + ++i + ". §4" + p.name() + "\n  §0+" + p.points() + (p.place() > 0 ? " §8· #" + p.place() + "/" + p.players() : ""));
        return l.isEmpty() ? List.of("§8" + lm.tr(v, "book.none")) : l;
    }

    private static List<String> reasons(LanguageManager lm, Player v, List<Entry> mine) {
        var by = PointsLedger.byKind(mine);                          // per game there are many different actions: here only the kinds
        if (by.isEmpty()) return List.of("§8" + lm.tr(v, "book.none"));
        int total = sum(mine);
        List<String> l = new ArrayList<>();
        for (var e : by.entrySet())
            l.add("§0" + ScoreReport.reasonLabel(lm, v, e.getKey()) + ": §4+" + e.getValue() + " §8" + (total > 0 ? Math.round(100f * e.getValue() / total) : 0) + "%");
        l.add("§0" + lm.tr(v, "book.total") + ": §4§l" + total);
        return l;
    }

    private static List<String> team(KMCCore plugin, LanguageManager lm, Player v) {
        KMCTeam team = plugin.getTeamManager().getTeamByPlayer(v.getUniqueId());
        if (team == null) return List.of("§8" + lm.tr(v, "book.no-team"));
        List<PlayerData> members = new ArrayList<>();
        for (UUID u : team.getMembers()) {
            PlayerData pd = plugin.getPlayerDataManager().get(u);
            if (pd != null) members.add(pd);
        }
        members.sort((a, b) -> Integer.compare(b.getPoints(), a.getPoints()));
        int own = members.stream().mapToInt(PlayerData::getPoints).sum();
        List<String> l = new ArrayList<>(List.of("§0§l" + strip(team.getDisplayName())));
        for (PlayerData pd : members)
            l.add((pd.getUuid().equals(v.getUniqueId()) ? "§4§l" : "§0") + pd.getName() + "\n  §0" + pd.getPoints() + " §8" + Math.round(100f * pd.getPoints() / Math.max(1, team.getPoints())) + "%");
        if (team.getPoints() > own) l.add("§0" + lm.tr(v, "book.team-bonus") + ": §4" + (team.getPoints() - own));
        l.add("§0" + lm.tr(v, "book.total") + ": §4§l" + team.getPoints());
        return l;
    }

    private static List<String> standings(KMCCore plugin, LanguageManager lm, Player v) {
        List<String> l = new ArrayList<>();
        var teams = plugin.getTournamentManager().getFinalStandings();
        for (int i = 0; i < teams.size(); i++)
            l.add((i == 0 ? "§6★ " : "§8" + (i + 1) + ". ") + "§0" + strip(teams.get(i).getDisplayName()) + " §8" + teams.get(i).getPoints());
        var board = plugin.getPlayerDataManager().getLeaderboard();
        for (int i = 0; i < Math.min(10, board.size()); i++) {
            boolean you = board.get(i).getUuid().equals(v.getUniqueId());
            l.add((i == 0 ? "\n§4" + lm.tr(v, "book.top-players") + "\n" : "") + (you ? "§4§l" : "§0") + (i + 1) + ". " + board.get(i).getName() + " §8" + board.get(i).getPoints());
        }
        return l.isEmpty() ? List.of("§8" + lm.tr(v, "book.none")) : l;
    }

    private static List<String> awards(KMCCore plugin, LanguageManager lm, Player v) {
        KMCTeam mine = plugin.getTeamManager().getTeamByPlayer(v.getUniqueId());
        List<String> yours = new ArrayList<>(), others = new ArrayList<>();
        for (var a : EventEndSequence.lastAwards()) {
            boolean you = a.teamAward() ? mine != null && mine.getId().equals(a.teamId()) : v.getUniqueId().equals(a.player());
            KMCTeam t = a.teamId() != null ? plugin.getTeamManager().getTeam(a.teamId()) : null;
            String who = a.teamAward() ? (t != null ? strip(t.getDisplayName()) : "?") : String.valueOf(a.name());
            // without the symbol in front: the font of a book does not have all of them
            String name = strip(lm.tr(v, "awards." + a.id() + ".name")).replaceFirst("^[^\\p{L}\\p{N}]+", "");
            (you ? yours : others).add((you ? "§6★ " : "§8• ") + "§0" + name + "\n  " + (you ? "§4§l" : "§0") + who);
        }
        yours.addAll(others);                                             // your own prizes first
        return yours.isEmpty() ? List.of("§8" + lm.tr(v, "book.none")) : yours;
    }

    private static List<String> records(KMCCore plugin, LanguageManager lm, Player v) {
        List<String> l = new ArrayList<>();
        var tr = plugin.getTrackRecords();
        for (String[] t : tr.tracks()) {
            long best = tr.best(t[0], t[1], 0, v.getUniqueId());
            if (best < 0) continue;
            var rec = tr.record(t[0], t[1], 0);
            l.add("§0" + t[1] + "\n  §4" + TrackRecords.format(best)
                    + (rec != null && rec.millis() > 0 && rec.millis() != best ? " §8(+" + TrackRecords.format(best - rec.millis()) + ")" : ""));
        }
        return l;                                                         // no races, no page
    }

    /** Everything this player ever did in KMC, this tournament included. */
    private static List<String> ever(KMCCore plugin, LanguageManager lm, Player v) {
        var t = plugin.getStatsHub() == null ? null : plugin.getStatsHub().log.total(v.getUniqueId());
        if (t == null) return List.of();
        var best = plugin.getGameManager().getGame(t.bestGameId());
        return List.of("§0" + lm.tr(v, "book.tournaments") + ": §4" + t.tournaments(),
                "§0" + lm.tr(v, "book.games-played") + ": §4" + t.games(),
                "§0" + lm.tr(v, "book.games-won") + ": §4" + t.wins(),
                "§0" + lm.tr(v, "book.podiums") + ": §4" + t.podiums(),
                "§0" + lm.tr(v, "book.average-place") + ": §4" + String.format(Locale.ROOT, "%.1f", t.averagePlace()),
                "§0" + lm.tr(v, "book.kills") + ": §4" + t.kills(),
                "§0" + lm.tr(v, "book.best-game") + "\n §4" + strip(best != null ? best.getDisplayName() : t.bestGameId()) + " §8+" + t.bestGame());
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private static Component ld(String legacy) {
        return LegacyComponentSerializer.legacySection().deserialize(legacy);
    }

    private static Component link(String label, int page) {
        return LegacyComponentSerializer.legacySection().deserialize("§1» §0" + label + "\n")
                .clickEvent(ClickEvent.changePage(page))
                .hoverEvent(HoverEvent.showText(Component.text("→ " + page)));
    }

    private static Component back(LanguageManager lm, Player v) {
        return LegacyComponentSerializer.legacySection().deserialize("\n\n§1« " + lm.tr(v, "book.contents"))
                .clickEvent(ClickEvent.changePage(1));
    }

    private static int sum(List<Entry> es) {
        int s = 0;
        for (Entry e : es) s += e.points();
        return s;
    }

    private static String strip(String s) {
        return s == null ? "" : org.bukkit.ChatColor.stripColor(org.bukkit.ChatColor.translateAlternateColorCodes('&', s));
    }
}
