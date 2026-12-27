package com.gtnewhorizon.gtnhlib.teams;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.MinecraftForge;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.core.Appender;
import org.apache.logging.log4j.core.Logger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.gtnewhorizon.gtnhlib.GTNHLib;

import cpw.mods.fml.common.eventhandler.EventBus;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.IEventListener;
import cpw.mods.fml.common.eventhandler.ListenerList;

class TeamManagerTest {

    @AfterEach
    void clearTeams() {
        TeamManager.clear();
    }

    @Test
    void createEventSeesRegisteredTeamAndOwner() throws ReflectiveOperationException {
        Field busId = EventBus.class.getDeclaredField("busID");
        busId.setAccessible(true);
        int id = busId.getInt(MinecraftForge.EVENT_BUS);
        Team dummy = new Team("Dummy", UUID.randomUUID(), false);
        ListenerList listeners = new TeamEvents.TeamCreateEvent(dummy, UUID.randomUUID()).getListenerList();
        AtomicBoolean registered = new AtomicBoolean();
        AtomicReference<Team> observed = new AtomicReference<>();
        IEventListener listener = event -> {
            if (event instanceof TeamEvents.TeamCreateEvent created) {
                observed.set(created.team);
                registered.set(TeamManager.getTeamById(created.team.getTeamId()) == created.team
                        && TeamManager.getTeamByPlayer(created.owner) == created.team);
            }
        };
        listeners.register(id, EventPriority.NORMAL, listener);
        try {
            UUID owner = UUID.randomUUID();
            Team team = TeamManager.createTeam("Player", owner);
            assertTrue(registered.get());
            assertSame(team, observed.get());
            assertSame(team, TeamManager.getTeamByPlayer(owner));
        } finally {
            listeners.unregister(id, listener);
        }
    }

    @Test
    void firstLoginCreatesASoloTeamWithoutLoggingAMissingTeamError() {
        UUID player = UUID.randomUUID();
        Logger logger = (Logger) GTNHLib.LOG;
        Level previousLevel = logger.getLevel();
        Appender appender = mock(Appender.class);
        when(appender.getName()).thenReturn("team-manager-test");
        when(appender.isStarted()).thenReturn(true);
        logger.addAppender(appender);
        logger.setLevel(Level.ERROR);
        try {
            assertNull(TeamManager.getTeamByPlayer(player));
            Team team = TeamManager.getOrCreateTeam("Max_Haswell", player);

            assertEquals("Max_Haswell's Team", team.getTeamName());
            assertTrue(team.isOwner(player));
            assertSame(team, TeamManager.getOrCreateTeam("Max_Haswell", player));
            assertSame(team, TeamManager.getTeamByPlayer(player));
            assertEquals(1, TeamManager.TEAMS.size());
            verify(appender, never()).append(argThat(event -> event != null && event.getLevel() == Level.ERROR
                    && event.getMessage() != null
                    && event.getMessage().getFormattedMessage().contains("Unable to find team for player")));
        } finally {
            logger.removeAppender(appender);
            logger.setLevel(previousLevel);
        }
    }

    @Test
    void lookupRebuildsTheCacheForRegisteredTeamsAndEvictsInvalidEntries() {
        UUID player = UUID.randomUUID();
        Team team = new Team("Existing", UUID.randomUUID(), false);
        team.addOwner(player);
        assertTrue(TeamManager.addTeamDeduplicated(team));
        TeamManager.PLAYER_TEAM_CACHE.put(player, new Team("Stale", UUID.randomUUID(), false));

        assertSame(team, TeamManager.getTeamByPlayer(player));
        assertSame(team, TeamManager.PLAYER_TEAM_CACHE.get(player));
        assertSame(team, TeamManager.getOrCreateTeam("Another name", player));

        team.removeMember(player);
        assertNull(TeamManager.getTeamByPlayer(player));
        assertFalse(TeamManager.PLAYER_TEAM_CACHE.containsKey(player));
    }

    @Test
    void sameIdCannotCreateTwoDifferentTeams() {
        UUID id = UUID.randomUUID();
        Team first = new Team("First", id, false);
        Team duplicate = new Team("Second", id, false);
        assertTrue(TeamManager.addTeamDeduplicated(first));
        assertFalse(TeamManager.addTeamDeduplicated(duplicate));
        assertEquals(1, TeamManager.TEAMS.size());
        assertSame(first, TeamManager.getTeamById(id));
    }

    @Test
    void transferSkipsUnavailablePreviousData() {
        Team previous = new Team("Previous", UUID.randomUUID(), false);
        Team next = new Team("Next", UUID.randomUUID(), false);
        AtomicBoolean transferred = new AtomicBoolean();
        ITeamData data = new ITeamData() {

            @Override
            public void writeToNBT(NBTTagCompound tag) {}

            @Override
            public void readFromNBT(NBTTagCompound tag) {}

            @Override
            public void transferData(Team prevTeam, Team newTeam, UUID playerId, ITeamData prevTeamData,
                    TeamDataTransferReason reason) {
                transferred.set(true);
            }
        };
        next.putData("key", data);
        TeamManager.transferTeamData(previous, next, UUID.randomUUID(), TeamDataTransferReason.JoinedNewTeam);
        assertFalse(transferred.get());
        previous.putData("key", ITeamData.UNIMPLEMENTED);
        TeamManager.transferTeamData(previous, next, UUID.randomUUID(), TeamDataTransferReason.JoinedNewTeam);
        assertTrue(transferred.get());
    }

    @Test
    void renamingToTheSameNameIsANoOp() {
        Team team = new Team("Current", UUID.randomUUID(), false);
        assertTrue(TeamManager.addTeamDeduplicated(team));
        assertTrue(team.renameTeam("Current"));
        assertEquals(TeamSaveStatus.CLEAN, team.getStatus());
        assertFalse(team.renameTeam(""));
    }

}
