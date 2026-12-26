package com.gtnewhorizon.gtnhlib.teams;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import net.minecraftforge.common.MinecraftForge;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

class TeamManagerTest {

    @AfterEach
    void clearTeams() {
        TeamManager.clear();
    }

    @Test
    void createEventSeesRegisteredTeamAndOwner() {
        CreateListener listener = new CreateListener();
        MinecraftForge.EVENT_BUS.register(listener);
        try {
            UUID owner = UUID.randomUUID();
            Team team = TeamManager.createTeam("Player", owner);
            assertTrue(listener.registered);
            assertSame(team, listener.team);
            assertSame(team, TeamManager.getTeamByPlayer(owner));
        } finally {
            MinecraftForge.EVENT_BUS.unregister(listener);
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

    public static final class CreateListener {

        boolean registered;
        Team team;

        @SubscribeEvent
        public void onCreate(TeamEvents.TeamCreateEvent event) {
            team = event.team;
            registered = TeamManager.getTeamById(team.getTeamId()) == team
                    && TeamManager.getTeamByPlayer(event.owner) == team;
        }
    }
}
