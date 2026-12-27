package com.gtnewhorizon.gtnhlib.teams;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TeamDataSaverTest {

    @TempDir
    Path directory;

    @AfterEach
    void clearTeams() {
        TeamManager.clear();
    }

    @Test
    void savesAndLoadsUtf8TeamNames() throws IOException {
        UUID id = UUID.randomUUID();
        UUID owner = UUID.randomUUID();
        Team team = new Team("Команда 日本語", id, false);
        team.addOwner(owner);
        TeamDataSaver saver = new TeamDataSaver(directory.toFile());
        TeamManager.addTeamDeduplicated(team);
        saver.saveToFiles();
        Path file = directory.resolve(id + ".json");
        assertTrue(Files.exists(file));
        String raw = "{\"TeamName\":\"Команда 日本語\",\"UUID\":\"" + id + "\",\"Owners\":[\"" + owner
                + "\"],\"Officers\":[],\"Members\":[\"" + owner + "\"],\"TeamData\":{}}";
        Files.write(file, raw.getBytes(StandardCharsets.UTF_8));
        TeamManager.clear();
        new TeamDataSaver(directory.toFile());
        Team loaded = TeamManager.getTeamById(id);
        assertNotNull(loaded);
        assertEquals("Команда 日本語", loaded.getTeamName());
        assertTrue(loaded.isOwner(owner));
        assertSame(loaded, TeamManager.getOrCreateTeam("New name", owner));
        assertEquals(1, TeamManager.TEAMS.size());
    }

    @Test
    void failedDeletionIsRetriedInsteadOfResurrectingTeam() throws IOException {
        UUID id = UUID.randomUUID();
        Path file = directory.resolve(id + ".json");
        Files.createDirectory(file);
        Path child = file.resolve("blocker");
        Files.write(child, new byte[] { 1 });
        TeamManager.REMOVED_TEAMS.add(id);
        TeamDataSaver.deleteRemovedTeams(directory.toFile());
        assertTrue(TeamManager.REMOVED_TEAMS.contains(id));
        Files.delete(child);
        TeamDataSaver.deleteRemovedTeams(directory.toFile());
        assertFalse(Files.exists(file));
        assertFalse(TeamManager.REMOVED_TEAMS.contains(id));
    }
}
