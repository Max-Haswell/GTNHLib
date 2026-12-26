package com.gtnewhorizon.gtnhlib.teams;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import net.minecraftforge.common.MinecraftForge;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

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
    void renamingToTheSameNameIsANoOp() {
        Team team = new Team("Current", UUID.randomUUID(), false);
        assertTrue(TeamManager.addTeamDeduplicated(team));
        assertTrue(team.renameTeam("Current"));
        assertEquals(TeamSaveStatus.CLEAN, team.getStatus());
        assertFalse(team.renameTeam(""));
    }

}
