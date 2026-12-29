package nl.kmc.kmccore.gui;

import static nl.kmc.kmccore.lang.Texts.t;
import nl.kmc.kmccore.KMCCore;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * /tutorial — the KMC tutorial hub. A wegwijzer (signpost) over the whole
 * tournament: it explains every meta-system in plain language and links
 * straight into the real GUI for each one, rather than duplicating their
 * data. Per-game rules stay in {@link HelpGui} — this menu is about how the
 * tournament as a whole works (teams, points, votes, achievements, records).
 */
public final class TutorialGui extends Gui {

    private final KMCCore plugin;

    private record Topic(Material icon, String name, String[] lore, Consumer<Player> onClick) {}

    public TutorialGui(KMCCore plugin) {
        super(t("&1&lKMC Tutorial"), 6);
        this.plugin = plugin;
        render();
    }

    private void render() {
        set(4, item(Material.WRITABLE_BOOK, t("&6&lWelkom bij KMC!"),
                t("&7Dit is je startpunt: hier leer je hoe"),
                t("&7het toernooi, de punten en alle"),
                t("&7bijzondere systemen werken."),
                "",
                t("&eKlik op een onderwerp voor uitleg.")));

        List<Topic> topics = new ArrayList<>();
        topics.add(new Topic(Material.WHITE_BANNER, t("&e&lBasis & Teams"),
                new String[]{t("&7Hoe het toernooi werkt"), t("&7en hoe teams werken.")},
                this::openBasics));
        topics.add(new Topic(Material.GOLD_INGOT, t("&6&lPuntensysteem"),
                new String[]{t("&7Hoe je punten scoort"), t("&7voor jezelf én je team.")},
                this::openPoints));
        topics.add(new Topic(Material.NETHER_STAR, t("&d&lSpeciale momenten"),
                new String[]{t("&7Golden Hour en de"), t("&7comeback-bonus uitgelegd.")},
                this::openSpecials));
        topics.add(new Topic(Material.PAPER, t("&b&lSpellen"),
                new String[]{t("&7Elke mini-game los uitgelegd:"), t("&7doel, spelregels en tips.")},
                p -> new HelpGui(plugin).open(p)));
        topics.add(new Topic(Material.CLOCK, t("&a&lStemmen & rondes"),
                new String[]{t("&7Hoe de volgende game"), t("&7gekozen wordt.")},
                this::openVoting));
        topics.add(new Topic(Material.EXPERIENCE_BOTTLE, t("&a&lAchievements & Records"),
                new String[]{t("&7Verborgen prestaties en"), t("&7eeuwige records.")},
                this::openAchievements));
        topics.add(new Topic(Material.PLAYER_HEAD, t("&b&lJouw voortgang"),
                new String[]{t("&7Profiel, MVP en momentum"), t("&7— jouw eigen statistieken.")},
                this::openProgress));
        topics.add(new Topic(Material.BOOK, t("&f&lTaal / Language"),
                new String[]{t("&7Kies je eigen taal voor"), t("&7alle berichten en menu's.")},
                this::openLanguage));

        // Same centred 7-wide grid convention as HelpGui.
        int idx = 0;
        for (Topic t : topics) {
            int slot = (2 + idx / 7) * 9 + (1 + idx % 7);
            if (slot >= 45) break;
            List<String> lore = new ArrayList<>(List.of(t.lore()));
            lore.add("");
            lore.add(t("&eKlik voor uitleg"));
            button(slot, item(t.icon(), t.name(), lore.toArray(new String[0])), t.onClick());
            idx++;
        }

        button(49, item(Material.BARRIER, t("&c&lSluiten")), Player::closeInventory);
        fillEmpty();
    }

    // ── Topic pages ──────────────────────────────────────────────────────────

    private void openBasics(Player viewer) {
        List<ItemStack> cards = new ArrayList<>();
        cards.add(cardOf(Material.WHITE_BANNER, t("&e&lWat is KMC?"),
                t("Teams strijden door meerdere mini-games heen om de meeste punten. Het team met de meeste punten aan het eind wint het hele toernooi.")));
        cards.add(cardOf(Material.LEATHER_CHESTPLATE, t("&e&lTeams"),
                t("Je zit altijd in een team. Teampunten zijn de som van alle individuele punten van jouw teamgenoten. Gebruik /kmcteam om je team te zien.")));
        cards.add(cardOf(Material.CLOCK, t("&e&lRondes"),
                t("Het toernooi bestaat uit meerdere rondes. In elke ronde wordt via stemmen een mini-game gekozen die iedereen samen speelt.")));

        List<TutorialTopicGui.Link> links = new ArrayList<>();
        links.add(new TutorialTopicGui.Link(
                item(Material.MAP, t("&a&lLive stand bekijken"), t("&7Opent /kmcstandings")),
                p -> new StandingsGui(plugin, p.getUniqueId()).open(p)));

        new TutorialTopicGui(plugin, t("&1&lBasis & Teams"), cards, links).open(viewer);
    }

    private void openPoints(Player viewer) {
        List<ItemStack> cards = new ArrayList<>();
        cards.add(cardOf(Material.GOLD_INGOT, t("&6&lPunten scoren"),
                t("Je verdient punten door een mini-game goed te spelen: hoe beter je plaatst (of hoe meer kills/doelen je haalt), hoe meer punten.")));
        cards.add(cardOf(Material.CLOCK, t("&6&lRonde-multiplier"),
                t("Latere rondes zijn zwaarder: dezelfde prestatie levert in een latere ronde meer punten op dan in de eerste ronde.")));
        cards.add(cardOf(Material.PLAYER_HEAD, t("&6&lJij én je team"),
                t("Elk punt dat jij scoort telt zowel voor jouw eigen profiel als voor de totaalscore van je team.")));

        List<TutorialTopicGui.Link> links = new ArrayList<>();
        links.add(new TutorialTopicGui.Link(
                item(Material.NETHERITE_PICKAXE, t("&a&lJouw profiel"), t("&7Opent /kmcprofile")),
                p -> new ProfileGui(plugin, p.getUniqueId(), p.getName()).open(p)));

        new TutorialTopicGui(plugin, t("&1&lPuntensysteem"), cards, links).open(viewer);
    }

    private void openSpecials(Player viewer) {
        List<ItemStack> cards = new ArrayList<>();
        cards.add(cardOf(Material.SUNFLOWER, t("&d&lGolden Hour"),
                t("Eén willekeurige ronde per toernooi is een Golden Hour: dubbele punten voor iedereen. Je komt er pas vlak voor die game achter welke ronde dit is.")));
        cards.add(cardOf(Material.TOTEM_OF_UNDYING, t("&d&lComeback-bonus"),
                t("Staat jouw team flink achter in de stand? Dan krijg je een kleine extra puntenboost om het spannend te houden.")));

        new TutorialTopicGui(plugin, t("&1&lSpeciale momenten"), cards, List.of()).open(viewer);
    }

    private void openVoting(Player viewer) {
        List<ItemStack> cards = new ArrayList<>();
        cards.add(cardOf(Material.PAPER, t("&a&lStemmen"),
                t("Vóór een game opent een stemming met een paar mini-games die dit toernooi nog niet gespeeld zijn. Stem met /kmcvote; tot het sluit kun je je stem veranderen.")));
        cards.add(cardOf(Material.CLOCK, t("&a&lGeen stem?"),
                t("Heeft niemand gestemd? Dan wordt er willekeurig een game gekozen uit wat er over is. Bij gelijkspel beslist het lot tussen de winnaars.")));
        cards.add(cardOf(Material.REPEATING_COMMAND_BLOCK, t("&a&lGeen herhaling"),
                t("Een mini-game die dit toernooi al gespeeld is, komt niet meer terug in de stemming — zo speelt iedereen een zo gevarieerd mogelijk toernooi.")));

        List<TutorialTopicGui.Link> links = new ArrayList<>();
        links.add(new TutorialTopicGui.Link(
                item(Material.ENCHANTED_BOOK, t("&a&lAlle spellen bekijken"), t("&7Opent /kmchelp")),
                p -> new HelpGui(plugin).open(p)));

        new TutorialTopicGui(plugin, t("&1&lStemmen & rondes"), cards, links).open(viewer);
    }

    private void openAchievements(Player viewer) {
        List<ItemStack> cards = new ArrayList<>();
        cards.add(cardOf(Material.EXPERIENCE_BOTTLE, t("&a&lAchievements"),
                t("Verspreid over het hele toernooi zitten verborgen en zichtbare prestaties, in drie zeldzaamheden: algemeen, zeldzaam en legendarisch. Ze ontgrendelen automatisch zodra je eraan voldoet.")));
        cards.add(cardOf(Material.GOLD_INGOT, t("&a&lMedailles"),
                t("Eindig bij de top 3 van een mini-game en je verdient een medaille: goud, zilver of brons. Deze tellen op in je medaillekast.")));
        cards.add(cardOf(Material.BEACON, t("&a&lHall of Fame"),
                t("De eeuwige records van de server: meeste kills, meeste punten en meeste overwinningen — per toernooi én aller tijden.")));

        List<TutorialTopicGui.Link> links = new ArrayList<>();
        links.add(new TutorialTopicGui.Link(
                item(Material.PLAYER_HEAD, t("&a&lJouw profiel"), t("&7Opent /kmcprofile — toont je achievement-voortgang")),
                p -> new ProfileGui(plugin, p.getUniqueId(), p.getName()).open(p)));
        links.add(new TutorialTopicGui.Link(
                item(Material.BEACON, t("&a&lHall of Fame"), t("&7Opent /kmchof")),
                p -> new HallOfFameGui(plugin).open(p)));
        links.add(new TutorialTopicGui.Link(
                item(Material.GOLD_INGOT, t("&a&lMedaillekast"), t("&7Opent /kmcmedals")),
                p -> new MedalsGui(plugin, p.getUniqueId()).open(p)));

        new TutorialTopicGui(plugin, t("&1&lAchievements & Records"), cards, links).open(viewer);
    }

    private void openProgress(Player viewer) {
        List<ItemStack> cards = new ArrayList<>();
        cards.add(cardOf(Material.NETHERITE_PICKAXE, t("&b&lProfiel"),
                t("Je eigen overzicht: punten, kills/deaths, winstreak, favoriete game en speeltijd. Open met /kmcprofile.")));
        cards.add(cardOf(Material.GOLDEN_APPLE, t("&b&lMVP"),
                t("De beste speler per mini-game, zowel voor dit toernooi als aller tijden. Open met /kmcmvp.")));
        cards.add(cardOf(Material.FIREWORK_ROCKET, t("&b&lMomentum"),
                t("Wie stijgt of daalt het hardst in de stand, en welk team zit in een hot streak? Open met /kmcmomentum.")));

        List<TutorialTopicGui.Link> links = new ArrayList<>();
        links.add(new TutorialTopicGui.Link(
                item(Material.NETHERITE_PICKAXE, t("&a&lProfiel"), t("&7Opent /kmcprofile")),
                p -> new ProfileGui(plugin, p.getUniqueId(), p.getName()).open(p)));
        links.add(new TutorialTopicGui.Link(
                item(Material.GOLDEN_APPLE, t("&a&lMVP"), t("&7Opent /kmcmvp")),
                p -> new MvpGui(plugin, p.getUniqueId()).open(p)));
        links.add(new TutorialTopicGui.Link(
                item(Material.FIREWORK_ROCKET, t("&a&lMomentum"), t("&7Opent /kmcmomentum")),
                p -> new MomentumGui(plugin).open(p)));

        new TutorialTopicGui(plugin, t("&1&lJouw voortgang"), cards, links).open(viewer);
    }

    private void openLanguage(Player viewer) {
        List<ItemStack> cards = new ArrayList<>();
        cards.add(cardOf(Material.BOOK, t("&f&lJe eigen taal kiezen"),
                t("Met /kmclanguage (ook bereikbaar via /taal of /kmclang) kies je zelf in welke taal je alle KMC-berichten, scoreboard en tab-lijst te zien krijgt. Elke speler kiest zijn eigen taal — het verandert niets voor anderen.")));

        List<TutorialTopicGui.Link> links = new ArrayList<>();
        links.add(new TutorialTopicGui.Link(
                item(Material.BOOK, t("&a&lKies je taal"), t("&7Opent /kmclanguage")),
                p -> new LanguageGui(plugin, p).open(p)));

        new TutorialTopicGui(plugin, t("&1&lTaal / Language"), cards, links).open(viewer);
    }

    private ItemStack cardOf(Material icon, String title, String text) {
        List<String> lore = new ArrayList<>();
        lore.add("");
        lore.addAll(TutorialTopicGui.wrap(text, 34, "&7"));
        return item(icon, title, lore.toArray(new String[0]));
    }
}
