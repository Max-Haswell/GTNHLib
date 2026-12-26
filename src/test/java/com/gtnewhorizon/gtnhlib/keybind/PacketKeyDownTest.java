package com.gtnewhorizon.gtnhlib.keybind;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.PacketBuffer;

import org.junit.jupiter.api.Test;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.ints.Int2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;

class PacketKeyDownTest {

    private static final List<IKeyPressedListener> LISTENERS = new ArrayList<>();

    private static NetHandlerPlayServer handler() {
        NetHandlerPlayServer handler = mock(NetHandlerPlayServer.class);
        handler.playerEntity = mock(EntityPlayerMP.class);
        return handler;
    }

    private static SyncedKeybind keybind(String id, AtomicBoolean activated) {
        SyncedKeybind keybind = new SyncedKeybind(id);
        IKeyPressedListener listener = (player, key, down) -> {
            if (down) activated.set(true);
        };
        LISTENERS.add(listener);
        keybind.registerGlobalListener(listener);
        return keybind;
    }

    @Test
    void namedIdentityOverridesLegacyIdWhenRegistrationOrderDiffers() throws IOException {
        AtomicBoolean wrong = new AtomicBoolean();
        AtomicBoolean correct = new AtomicBoolean();
        String id = UUID.randomUUID().toString();
        SyncedKeybind wrongKey = keybind(UUID.randomUUID().toString(), wrong);
        SyncedKeybind correctKey = keybind(id, correct);
        Int2BooleanOpenHashMap updates = new Int2BooleanOpenHashMap();
        updates.put(wrongKey.getSyncId(), true);
        Int2ObjectOpenHashMap<String> identities = new Int2ObjectOpenHashMap<>();
        identities.put(wrongKey.getSyncId(), id);

        ByteBuf bytes = Unpooled.buffer();
        try {
            new PacketKeyDown(updates, identities).encode(new PacketBuffer(bytes));
            PacketKeyDown decoded = new PacketKeyDown();
            decoded.decode(new PacketBuffer(bytes));
            assertNull(decoded.executeServer(handler()));
            assertFalse(wrong.get());
            assertTrue(correct.get());
            assertEquals(correctKey, SyncedKeybind.getFromRegistrationId(id).get(0));
        } finally {
            bytes.release();
        }
    }

    @Test
    void unknownNamedOrLegacyIdsNeverDisconnectOrActivateAnotherKey() {
        AtomicBoolean activated = new AtomicBoolean();
        SyncedKeybind key = keybind(UUID.randomUUID().toString(), activated);
        Int2BooleanOpenHashMap updates = new Int2BooleanOpenHashMap();
        updates.put(key.getSyncId(), true);
        Int2ObjectOpenHashMap<String> identities = new Int2ObjectOpenHashMap<>();
        identities.put(key.getSyncId(), "missing:" + UUID.randomUUID());

        assertNull(new PacketKeyDown(updates, identities).executeServer(handler()));
        assertFalse(activated.get());

        updates.clear();
        updates.put(Integer.MAX_VALUE, true);
        assertNull(new PacketKeyDown(updates, new Int2ObjectOpenHashMap<>()).executeServer(handler()));
        assertFalse(activated.get());
    }

    @Test
    void legacyPrefixIsStillReadableAndNewDecoderFallsBackToIt() throws IOException {
        AtomicBoolean activated = new AtomicBoolean();
        SyncedKeybind key = keybind(UUID.randomUUID().toString(), activated);
        Int2BooleanOpenHashMap updates = new Int2BooleanOpenHashMap();
        updates.put(key.getSyncId(), true);
        ByteBuf bytes = Unpooled.buffer();
        try {
            new PacketKeyDown(updates).encode(new PacketBuffer(bytes));
            assertEquals(1, bytes.readInt());
            assertEquals(key.getSyncId(), bytes.readInt());
            assertTrue(bytes.readBoolean());
            assertTrue(bytes.readableBytes() > 0);

            bytes.clear();
            bytes.writeInt(1);
            bytes.writeInt(key.getSyncId());
            bytes.writeBoolean(true);
            PacketKeyDown legacy = new PacketKeyDown();
            legacy.decode(new PacketBuffer(bytes));
            assertNull(legacy.executeServer(handler()));
            assertTrue(activated.get());
        } finally {
            bytes.release();
        }
    }

    @Test
    void multipleRegistrationsWithTheSameIdentityAreActivatedOnce() {
        AtomicInteger first = new AtomicInteger();
        AtomicInteger second = new AtomicInteger();
        String id = UUID.randomUUID().toString();
        IKeyPressedListener firstListener = (player, key, down) -> { if (down) first.incrementAndGet(); };
        IKeyPressedListener secondListener = (player, key, down) -> { if (down) second.incrementAndGet(); };
        LISTENERS.add(firstListener);
        LISTENERS.add(secondListener);
        new SyncedKeybind(id).registerGlobalListener(firstListener);
        new SyncedKeybind(id).registerGlobalListener(secondListener);
        Int2BooleanOpenHashMap updates = new Int2BooleanOpenHashMap();
        updates.put(50, true);
        updates.put(51, true);
        Int2ObjectOpenHashMap<String> identities = new Int2ObjectOpenHashMap<>();
        identities.put(50, id);
        identities.put(51, id);

        assertNull(new PacketKeyDown(updates, identities).executeServer(handler()));
        assertEquals(1, first.get());
        assertEquals(1, second.get());
    }

    @Test
    void packetCopiesTheMutableTickMap() throws IOException {
        Int2BooleanOpenHashMap updates = new Int2BooleanOpenHashMap();
        updates.put(42, true);
        PacketKeyDown packet = new PacketKeyDown(updates);
        updates.clear();
        ByteBuf bytes = Unpooled.buffer();
        try {
            packet.encode(new PacketBuffer(bytes));
            assertEquals(1, bytes.readInt());
            assertEquals(42, bytes.readInt());
            assertTrue(bytes.readBoolean());
        } finally {
            bytes.release();
        }
    }

    @Test
    void oversizedKeyCountsAreRejectedBeforeAllocation() {
        ByteBuf bytes = Unpooled.buffer();
        try {
            bytes.writeInt(4097);
            assertThrows(IOException.class, () -> new PacketKeyDown().decode(new PacketBuffer(bytes)));
            bytes.clear();
            bytes.writeInt(-1);
            assertThrows(IOException.class, () -> new PacketKeyDown().decode(new PacketBuffer(bytes)));
        } finally {
            bytes.release();
        }
    }

    @Test
    void configurableIdentityUsesNameAndCategoryNotRegistrationOrder() {
        assertEquals(
                SyncedKeybind.configurableRegistrationId("key.control", "mod.category"),
                SyncedKeybind.configurableRegistrationId("key.control", "mod.category"));
        assertFalse(SyncedKeybind.configurableRegistrationId("key.control", "mod.category")
                .equals(SyncedKeybind.configurableRegistrationId("key.other", "mod.category")));
    }
}
