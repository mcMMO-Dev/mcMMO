package com.gmail.nossr50.commands.player;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.gmail.nossr50.MMOTestEnvironment;
import com.gmail.nossr50.api.exceptions.InvalidSkillException;
import com.gmail.nossr50.database.DatabaseManager;
import com.gmail.nossr50.datatypes.database.PlayerStat;
import com.gmail.nossr50.datatypes.skills.PrimarySkillType;
import com.gmail.nossr50.mcMMO;
import com.gmail.nossr50.util.Permissions;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;
import org.bukkit.command.Command;
import org.bukkit.command.RemoteConsoleCommandSender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * Verifies that /mctop and /mcrank answer RCON senders before the command handler returns.
 * Paper collects RCON output when the handler returns, so the leaderboard lookup must not be
 * deferred to an async task for {@link RemoteConsoleCommandSender}.
 */
class RconLeaderboardCommandsTest extends MMOTestEnvironment {
    private static final Logger logger =
            Logger.getLogger(RconLeaderboardCommandsTest.class.getName());

    private DatabaseManager databaseManager;
    private RemoteConsoleCommandSender rcon;
    private Command command;

    @BeforeEach
    void setUp() throws InvalidSkillException {
        mockBaseEnvironment(logger);

        databaseManager = mock(DatabaseManager.class);
        mockedMcMMO.when(mcMMO::getDatabaseManager).thenReturn(databaseManager);

        rcon = mock(RemoteConsoleCommandSender.class);
        command = mock(Command.class);
    }

    @AfterEach
    void tearDown() {
        cleanUpStaticMocks();
    }

    @Test
    void mctopShouldSendLeaderboardToRconBeforeReturning() {
        // Given - a database leaderboard with two players
        when(databaseManager.readLeaderboard(null, 1, 10)).thenReturn(List.of(
                new PlayerStat("Alice", 120), new PlayerStat("Bob", 80)));

        // When - RCON runs /mctop
        final boolean handled = new McTopCommand()
                .onCommand(rcon, command, "mctop", new String[0]);

        // Then - the leaderboard is read and sent while the command is still running
        assertThat(handled).isTrue();
        verify(databaseManager).readLeaderboard(null, 1, 10);
        final List<String> messages = capturedMessages();
        assertThat(messages).anyMatch(message -> message.contains("Alice - 120"));
        assertThat(messages).anyMatch(message -> message.contains("Bob - 80"));
    }

    @Test
    void mcRankShouldSendRanksToRconBeforeReturning() {
        // Given - RCON may query other players and the database knows Alice's ranks
        mockedPermissions.when(() -> Permissions.mcrankOthers(rcon)).thenReturn(true);
        final Map<PrimarySkillType, Integer> ranks = new HashMap<>();
        ranks.put(PrimarySkillType.MINING, 3);
        ranks.put(null, 7);
        when(databaseManager.readRank("Alice")).thenReturn(ranks);

        // When - RCON runs /mcrank Alice
        final boolean handled = new McRankCommand()
                .onCommand(rcon, command, "mcrank", new String[]{"Alice"});

        // Then - the ranks are read and sent while the command is still running
        assertThat(handled).isTrue();
        verify(databaseManager).readRank("Alice");
        final List<String> messages = capturedMessages();
        assertThat(messages).anyMatch(message -> message.contains("Alice"));
        assertThat(messages).anyMatch(message -> message.contains("Rank #") || message.contains("Rank \u00a7f#"));
    }

    private List<String> capturedMessages() {
        final ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(rcon, atLeastOnce()).sendMessage(captor.capture());
        return captor.getAllValues();
    }
}
