package com.gmail.nossr50.commands.party;

import static java.util.logging.Logger.getLogger;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.gmail.nossr50.MMOTestEnvironment;
import com.gmail.nossr50.datatypes.party.Party;
import com.gmail.nossr50.datatypes.player.McMMOPlayer;
import com.gmail.nossr50.mcMMO;
import com.gmail.nossr50.party.PartyManager;
import com.gmail.nossr50.util.player.UserManager;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Logger;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PartyFullCommandTest extends MMOTestEnvironment {
    private static final Logger logger = getLogger(PartyFullCommandTest.class.getName());

    private PartyManager partyManager;
    private McMMOPlayer leader;
    private McMMOPlayer joiner;

    @BeforeEach
    void setUp() {
        mockBaseEnvironment(logger);
        when(partyConfig.isPartyEnabled()).thenReturn(true);
        partyManager = new PartyManager(mcMMO.p);
        when(mcMMO.p.getPartyManager()).thenReturn(partyManager);

        leader = mockMember("Leader");
        joiner = mockMember("Joiner");
        partyManager.createParty(leader, "Target", null);
        partyManager.createParty(joiner, "Old", null);
        partyManager.getParty("Target").setLocked(false);
    }

    @AfterEach
    void tearDown() {
        cleanUpStaticMocks();
        when(partyConfig.isPartyEnabled()).thenReturn(false);
    }

    @Test
    void joinShouldKeepCurrentPartyWhenTargetPartyIsFull() {
        // Given - the target party is full
        when(generalConfig.getPartyMaxSize()).thenReturn(1);

        // When
        join();

        // Then
        assertThat(joiner.getParty().getName()).isEqualTo("Old");
        assertThat(partyManager.getParty("Old")).isNotNull();
    }

    @Test
    void acceptShouldKeepCurrentPartyWhenInvitedPartyIsFull() {
        // Given - the invited party is full
        when(generalConfig.getPartyMaxSize()).thenReturn(1);

        // When
        accept();

        // Then
        assertThat(joiner.getParty().getName()).isEqualTo("Old");
        assertThat(partyManager.getParty("Old")).isNotNull();
    }

    @Test
    void joinShouldChangePartyWhenTargetPartyHasRoom() {
        // Given - the target party has room
        when(generalConfig.getPartyMaxSize()).thenReturn(2);

        // When
        join();

        // Then
        assertThat(joiner.getParty().getName()).isEqualTo("Target");
    }

    @Test
    void acceptShouldChangePartyWhenInvitedPartyHasRoom() {
        // Given - the invited party has room
        when(generalConfig.getPartyMaxSize()).thenReturn(2);

        // When
        accept();

        // Then
        assertThat(joiner.getParty().getName()).isEqualTo("Target");
    }

    private void join() {
        new PartyJoinCommand().onCommand(joiner.getPlayer(), mock(Command.class), "party",
                new String[]{"join", "Leader"});
    }

    private void accept() {
        final Party invite = partyManager.getParty("Target");
        when(joiner.hasPartyInvite()).thenReturn(true);
        when(joiner.getPartyInvite()).thenReturn(invite);
        new PartyAcceptCommand().onCommand(joiner.getPlayer(), mock(Command.class), "party",
                new String[]{"accept"});
    }

    private McMMOPlayer mockMember(String name) {
        final Player member = mock(Player.class);
        when(member.getName()).thenReturn(name);
        when(member.getUniqueId()).thenReturn(UUID.randomUUID());
        when(member.canSee(any(Player.class))).thenReturn(true);

        final McMMOPlayer mmoMember = mock(McMMOPlayer.class);
        final AtomicReference<Party> party = new AtomicReference<>();
        when(mmoMember.getPlayer()).thenReturn(member);
        when(mmoMember.getParty()).thenAnswer(invocation -> party.get());
        when(mmoMember.inParty()).thenAnswer(invocation -> party.get() != null);
        doAnswer(invocation -> {
            party.set(invocation.getArgument(0));
            return null;
        }).when(mmoMember).setParty(any());
        doAnswer(invocation -> {
            party.set(null);
            return null;
        }).when(mmoMember).removeParty();

        mockedUserManager.when(() -> UserManager.getPlayer(member)).thenReturn(mmoMember);
        mockedUserManager.when(() -> UserManager.getPlayer(name)).thenReturn(mmoMember);
        return mmoMember;
    }
}
