package com.gtnewhorizon.gtnhlib.teams;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.junit.jupiter.api.Test;

class TeamTest {

    @Test
    void rolesAreInheritedAndRemovedInOrder() {
        Team team = new Team("Test", UUID.randomUUID(), false);
        UUID owner = UUID.randomUUID();
        UUID officer = UUID.randomUUID();
        UUID member = UUID.randomUUID();

        team.addOwner(owner);
        team.addOfficer(officer);
        team.addMember(member);
        assertTrue(team.isMember(owner));
        assertTrue(team.isOfficer(owner));
        assertEquals(TeamRole.OWNER, team.getRole(owner));
        assertEquals(TeamRole.OFFICER, team.getRole(officer));
        assertEquals(TeamRole.MEMBER, team.getRole(member));
        assertTrue(team.canBeDisbanded());
        assertTrue(team.playerCannotAcceptInvites(owner));
        assertEquals(TeamSaveStatus.DIRTY, team.getStatus());

        team.removeOfficer(owner);
        assertTrue(team.isMember(owner));
        assertFalse(team.isOfficer(owner));
        assertFalse(team.isOwner(owner));
        assertEquals(TeamRole.MEMBER, team.getRole(owner));
        assertFalse(team.playerCannotAcceptInvites(owner));

        team.removeMember(officer);
        assertFalse(team.isMember(officer));
        assertFalse(team.isOfficer(officer));
        assertTrue(team.isMember(member));
        assertTrue(team.canBeDisbanded());
        team.removeMember(member);
        assertFalse(team.isMember(member));
        assertFalse(team.canBeDisbanded());
    }

    @Test
    void clientTeamsDoNotBecomeDirtyAndExposeReadOnlyMembership() {
        Team team = new Team("Client", UUID.randomUUID(), true);
        UUID player = UUID.randomUUID();
        team.addOwner(player);
        assertTrue(team.renameTeam("Renamed"));
        assertEquals("Renamed", team.getTeamName());
        assertEquals(TeamSaveStatus.CLEAN, team.getStatus());
        assertThrows(UnsupportedOperationException.class, () -> team.getMembers().add(UUID.randomUUID()));
        assertThrows(UnsupportedOperationException.class, () -> team.getOwners().clear());
        assertThrows(UnsupportedOperationException.class, () -> team.getOfficers().clear());
    }
}
