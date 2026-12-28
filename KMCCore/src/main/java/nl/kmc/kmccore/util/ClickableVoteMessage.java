package nl.kmc.kmccore.util;

import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.models.KMCGame;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** The chat messages around a vote, in everybody's own language: the clickable invitation and the result. */
public final class ClickableVoteMessage {

    private static final String LINE = "§6━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━";

    private ClickableVoteMessage() { }

    public static void sendGuiPrompt(KMCCore plugin, int options, int seconds) {
        var lm = plugin.getLanguageManager();
        for (Player p : Bukkit.getOnlinePlayers()) {
            String text = "\n" + LINE + "\n  " + lm.tr(p, "vote.prompt.title") + "\n  " + lm.tr(p, "vote.prompt.click")
                    + "\n  " + lm.tr(p, "vote.prompt.info", options, seconds) + "\n" + LINE;
            p.sendMessage(LegacyComponentSerializer.legacySection().deserialize(text).clickEvent(ClickEvent.runCommand("/kmcvote open")));
        }
    }

    /** @param hidden a surprise game is announced as "???" */
    public static void sendResult(KMCCore plugin, KMCGame game, int votes, int total, boolean tie, boolean hidden) {
        var lm = plugin.getLanguageManager();
        for (Player p : Bukkit.getOnlinePlayers()) {
            String name = hidden ? lm.tr(p, "vote.menu.surprise") : game.getDisplayName();
            p.sendMessage(lm.tr(p, total == 0 ? "vote.result-none" : tie ? "vote.result-tie" : "vote.result", name, votes, total));
        }
    }
}
