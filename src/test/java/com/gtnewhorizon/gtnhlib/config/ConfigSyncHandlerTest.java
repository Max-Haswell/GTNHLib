package com.gtnewhorizon.gtnhlib.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.concurrent.atomic.AtomicInteger;

import net.minecraft.network.PacketBuffer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import cpw.mods.fml.common.network.FMLNetworkEvent;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

class ConfigSyncHandlerTest {

    private static final FMLNetworkEvent.ClientDisconnectionFromServerEvent DISCONNECT = mock(
            FMLNetworkEvent.ClientDisconnectionFromServerEvent.class);

    @AfterEach
    void clear() throws Exception {
        new ConfigSyncHandler().onClientDisconnect(DISCONNECT);
        ConfigSyncHandler.syncedElements.remove(field("first").toString());
        ConfigSyncHandler.syncedElements.remove(field("second").toString());
        Values.first = 1;
        Values.second = 2;
    }

    private static Field field(String name) throws NoSuchFieldException {
        Field field = Values.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    @Test
    void onlySuccessfullySyncedFieldsAreRestored() throws Exception {
        Field first = field("first");
        Field second = field("second");
        AtomicInteger restoredFirst = new AtomicInteger();
        AtomicInteger restoredSecond = new AtomicInteger();
        ConfigSyncHandler.syncedElements
                .put(first.toString(), new SyncedConfigElement(null, first, restoredFirst::incrementAndGet));
        ConfigSyncHandler.syncedElements
                .put(second.toString(), new SyncedConfigElement(null, second, restoredSecond::incrementAndGet));
        PacketSyncConfig packet = new PacketSyncConfig();
        packet.syncedElements.put(first.toString(), "12");
        packet.syncedElements.put(second.toString(), "invalid");
        ConfigSyncHandler.onSync(packet);
        assertTrue(ConfigSyncHandler.hasSyncedValues());
        assertEquals(12, Values.first);
        new ConfigSyncHandler().onClientDisconnect(DISCONNECT);
        assertEquals(1, restoredFirst.get());
        assertEquals(0, restoredSecond.get());
        assertFalse(ConfigSyncHandler.hasSyncedValues());
    }

    @Test
    void failedSyncDoesNotTriggerRestorationOfLocalValues() throws Exception {
        Field field = field("first");
        AtomicInteger restored = new AtomicInteger();
        ConfigSyncHandler.syncedElements
                .put(field.toString(), new SyncedConfigElement(null, field, restored::incrementAndGet));
        PacketSyncConfig packet = new PacketSyncConfig();
        packet.syncedElements.put(field.toString(), "invalid");
        packet.syncedElements.put("unknown", "12");
        ConfigSyncHandler.onSync(packet);
        assertFalse(ConfigSyncHandler.hasSyncedValues());
        new ConfigSyncHandler().onClientDisconnect(DISCONNECT);
        assertEquals(0, restored.get());
    }

    @Test
    void aFailingRestoreDoesNotPreventOtherFieldsFromBeingRestored() throws Exception {
        Field first = field("first");
        Field second = field("second");
        AtomicInteger restored = new AtomicInteger();
        ConfigSyncHandler.syncedElements.put(first.toString(), new SyncedConfigElement(null, first, () -> {
            throw new IllegalStateException("restore failed");
        }));
        ConfigSyncHandler.syncedElements
                .put(second.toString(), new SyncedConfigElement(null, second, restored::incrementAndGet));
        PacketSyncConfig packet = new PacketSyncConfig();
        packet.syncedElements.put(first.toString(), "10");
        packet.syncedElements.put(second.toString(), "20");
        ConfigSyncHandler.onSync(packet);
        new ConfigSyncHandler().onClientDisconnect(DISCONNECT);
        assertEquals(1, restored.get());
        assertFalse(ConfigSyncHandler.syncedElements.get(first.toString()).isSynced());
        assertFalse(ConfigSyncHandler.hasSyncedValues());
    }

    @Test
    void configPacketRejectsImpossibleCountsAndRoundTripsEmptyValues() throws IOException {
        ByteBuf bytes = Unpooled.buffer();
        try {
            PacketBuffer buffer = new PacketBuffer(bytes);
            buffer.writeInt(-1);
            assertThrows(IOException.class, () -> new PacketSyncConfig().decode(buffer));
            bytes.clear();
            buffer.writeInt(Integer.MAX_VALUE);
            assertThrows(IOException.class, () -> new PacketSyncConfig().decode(buffer));
            bytes.clear();
            PacketSyncConfig original = new PacketSyncConfig();
            original.syncedElements.put("field", "");
            original.syncedElements.put("escaped", "\u0000value\nnext");
            original.encode(buffer);
            PacketSyncConfig decoded = new PacketSyncConfig();
            decoded.syncedElements.put("stale", "value");
            decoded.decode(buffer);
            assertEquals(2, decoded.syncedElements.size());
            assertEquals("", decoded.syncedElements.get("field"));
            assertEquals("\u0000value\nnext", decoded.syncedElements.get("escaped"));
        } finally {
            bytes.release();
        }
    }

    static class Values {

        static int first = 1;
        static int second = 2;
    }
}
