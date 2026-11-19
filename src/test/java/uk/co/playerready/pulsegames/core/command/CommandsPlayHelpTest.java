package uk.co.playerready.pulsegames.core.command;

import org.bukkit.command.Command;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import uk.co.playerready.pulsegames.PulseGamesPlugin;
import uk.co.playerready.pulsegames.games.christmas.PresentGuidance;
import static org.mockito.Mockito.*;

class CommandsPlayHelpTest {
    @Test void helpShowsInstructionsWithoutJoiningAQueue() {
        var plugin = mock(PulseGamesPlugin.class, RETURNS_DEEP_STUBS);
        var commands = new Commands(plugin);
        var player = mock(Player.class);
        var command = mock(Command.class);
        when(command.getName()).thenReturn("play");
        try (var guidance = mockStatic(PresentGuidance.class)) {
            commands.onCommand(player, command, "play", new String[]{"help"});
            commands.onCommand(player, command, "play", new String[]{"presentpanic", "help"});
            guidance.verify(() -> PresentGuidance.howToPlay(player), times(2));
            verify(plugin, never()).playService();
        }
    }
}
