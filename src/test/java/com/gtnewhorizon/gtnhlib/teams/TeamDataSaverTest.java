package com.gtnewhorizon.gtnhlib.teams;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.gtnewhorizon.gtnhlib.util.NBTJson;

class TeamDataSaverTest {

    @TempDir
    Path directory;

    private final List<String> registered = new ArrayList<>();

    @AfterEach
    void clearTeams() throws ReflectiveOperationException {
        TeamManager.clear();
        Field registry = TeamDataRegistry.class.getDeclaredField("TEAM_DATA_REGISTRY");
        registry.setAccessible(true);
        for (String key : registered) ((Map<?, ?>) registry.get(null)).remove(key);
    }

    private String register(Supplier<ITeamData> factory) {
        String key = UUID.randomUUID().toString();
        TeamDataRegistry.register(key, factory);
        registered.add(key);
        return key;
    }

    private static NBTTagCompound read(Path file) throws IOException {
        try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return (NBTTagCompound) NBTJson.toNbt(new Gson().fromJson(reader, JsonObject.class));
        }
    }

    private static void writeRaw(Path file, UUID id, String data) throws IOException {
        String raw = "{\"TeamName\":\"Persisted\",\"UUID\":\"" + id
                + "\",\"Owners\":[],\"Officers\":[],\"Members\":[],\"TeamData\":{" + data + "}}";
        Files.write(file, raw.getBytes(StandardCharsets.UTF_8));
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
        assertEquals(TeamSaveStatus.CLEAN, loaded.getStatus());
        assertTrue(loaded.isOwner(owner));
        assertSame(loaded, TeamManager.getOrCreateTeam("New name", owner));
        assertEquals(1, TeamManager.TEAMS.size());
    }

    @Test
    void failedDataWritePreservesTheOldFileAndRetries() throws IOException {
        TeamDataSaver saver = new TeamDataSaver(directory.toFile());
        UUID id = UUID.randomUUID();
        Team team = new Team("Team", id, false);
        AtomicBoolean fail = new AtomicBoolean();
        MutableData data = new MutableData(fail);
        String key = register(() -> new MutableData(new AtomicBoolean()));
        team.putData(key, data);
        team.markDirty();
        TeamManager.addTeamDeduplicated(team);
        saver.saveToFiles();
        Path file = directory.resolve(id + ".json");
        byte[] original = Files.readAllBytes(file);
        assertEquals(TeamSaveStatus.CLEAN, team.getStatus());

        data.value = "new";
        fail.set(true);
        team.markDirty();
        saver.saveToFiles();
        assertEquals(TeamSaveStatus.DIRTY, team.getStatus());
        assertTrue(java.util.Arrays.equals(original, Files.readAllBytes(file)));
        assertEquals("old", read(file).getCompoundTag("TeamData").getCompoundTag(key).getString("value"));

        fail.set(false);
        saver.saveToFiles();
        assertEquals(TeamSaveStatus.CLEAN, team.getStatus());
        assertEquals("new", read(file).getCompoundTag("TeamData").getCompoundTag(key).getString("value"));
    }

    @Test
    void unknownAndUnavailableDataSurviveLaterSaves() throws IOException {
        String nullKey = register(() -> null);
        String brokenKey = register(() -> new ITeamData() {

            @Override
            public void writeToNBT(NBTTagCompound tag) {}

            @Override
            public void readFromNBT(NBTTagCompound tag) {
                throw new IllegalStateException("bad data");
            }
        });
        UUID id = UUID.randomUUID();
        Path file = directory.resolve(id + ".json");
        writeRaw(file, id, "\"unknown\":{\"value\":\"keep\"},\"" + nullKey + "\":{\"value\":\"null\"},\""
                + brokenKey + "\":{\"value\":\"broken\"}");
        TeamDataSaver saver = new TeamDataSaver(directory.toFile());
        Team team = TeamManager.getTeamById(id);
        assertNotNull(team);
        assertNull(team.getData(nullKey));
        assertNull(team.getData(brokenKey));
        assertEquals(TeamSaveStatus.CLEAN, team.getStatus());
        team.addMember(UUID.randomUUID());
        saver.saveToFiles();
        NBTTagCompound data = read(file).getCompoundTag("TeamData");
        assertEquals("keep", data.getCompoundTag("unknown").getString("value"));
        assertEquals("null", data.getCompoundTag(nullKey).getString("value"));
        assertEquals("broken", data.getCompoundTag(brokenKey).getString("value"));
        assertEquals(TeamSaveStatus.CLEAN, team.getStatus());
    }

    @Test
    void failedReplacementCleansTemporaryFilesAndRetries() throws IOException {
        TeamDataSaver saver = new TeamDataSaver(directory.toFile());
        UUID id = UUID.randomUUID();
        Team team = new Team("Team", id, false);
        team.markDirty();
        TeamManager.addTeamDeduplicated(team);
        Path file = directory.resolve(id + ".json");
        Files.createDirectory(file);
        Path blocker = file.resolve("blocker");
        Files.write(blocker, new byte[] { 1 });
        saver.saveToFiles();
        assertEquals(TeamSaveStatus.DIRTY, team.getStatus());
        try (var paths = Files.list(directory)) {
            assertFalse(paths.anyMatch(path -> path.toString().endsWith(".tmp")));
        }
        Files.delete(blocker);
        Files.delete(file);
        saver.saveToFiles();
        assertEquals(TeamSaveStatus.CLEAN, team.getStatus());
        assertTrue(Files.isRegularFile(file));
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

    private static final class MutableData implements ITeamData {

        private final AtomicBoolean fail;
        private String value = "old";

        private MutableData(AtomicBoolean fail) {
            this.fail = fail;
        }

        @Override
        public void writeToNBT(NBTTagCompound tag) {
            if (fail.get()) throw new IllegalStateException("write failed");
            tag.setString("value", value);
        }

        @Override
        public void readFromNBT(NBTTagCompound tag) {
            value = tag.getString("value");
        }
    }
}
