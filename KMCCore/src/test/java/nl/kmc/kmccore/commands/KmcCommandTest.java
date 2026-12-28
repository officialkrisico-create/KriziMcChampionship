package nl.kmc.kmccore.commands;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class KmcCommandTest {

    private final TabExecutor host = mock(TabExecutor.class);
    private final CommandExecutor auto = mock(CommandExecutor.class), tournament = mock(CommandExecutor.class);
    private final CommandSender sender = mock(CommandSender.class);
    private final Command cmd = mock(Command.class);
    private final KmcCommand kmc = new KmcCommand(host, auto, tournament);

    private void run(String... args) { kmc.onCommand(sender, cmd, "kmc", args); }

    @Test void everySubcommandGoesToTheCommandItIsShortFor() {
        when(sender.hasPermission("kmc.tournament.admin")).thenReturn(true);
        for (String s : KmcCommand.AUTOMATION) {
            run(s);
            verify(auto).onCommand(sender, cmd, "kmc", new String[]{s});
        }
        run("host", "info");
        verify(host).onCommand(sender, cmd, "kmc", new String[]{"host", "info"});
        run("END");
        verify(tournament).onCommand(sender, cmd, "kmc", new String[]{"END"});
    }

    @Test void endNeedsThePermissionOfKmctournament() {
        try { run("end"); } catch (Throwable messagesNotLoadedInATest) { }
        verify(tournament, never()).onCommand(any(), any(), any(), any());
    }

    @Test void completionOnlyOffersWhatTheSenderMayDo() {
        assertEquals(List.of(), kmc.onTabComplete(sender, cmd, "kmc", new String[]{""}));
        when(sender.hasPermission("kmc.automation.admin")).thenReturn(true);
        assertEquals(List.of("start", "stop", "skip", "status"), kmc.onTabComplete(sender, cmd, "kmc", new String[]{"s"}));
    }
}
