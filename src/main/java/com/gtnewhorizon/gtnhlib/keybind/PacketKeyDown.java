package com.gtnewhorizon.gtnhlib.keybind;

import java.io.IOException;
import java.util.HashSet;
import java.util.Set;

import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.PacketBuffer;

import com.gtnewhorizon.gtnhlib.network.base.IPacket;

import it.unimi.dsi.fastutil.ints.Int2BooleanMap;
import it.unimi.dsi.fastutil.ints.Int2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;

public class PacketKeyDown implements IPacket {

    private static final int MAX_KEYS = 4096;
    private static final int MAX_ID_LENGTH = 1024;
    private static final int ID_EXTENSION = 0x474B4231; // GKB1
    private static final int ID_VERSION = 1;

    private Int2BooleanMap updateKeys;
    private Int2ObjectMap<String> registrationIds;

    @SuppressWarnings("unused")
    public PacketKeyDown() {}

    protected PacketKeyDown(Int2BooleanMap updateKeys) {
        this.updateKeys = new Int2BooleanOpenHashMap();
        this.updateKeys.putAll(updateKeys);
        registrationIds = new Int2ObjectOpenHashMap<>();
        for (int id : updateKeys.keySet()) {
            String registrationId = SyncedKeybind.getRegistrationId(id);
            if (registrationId != null) registrationIds.put(id, registrationId);
        }
    }

    PacketKeyDown(Int2BooleanMap updateKeys, Int2ObjectMap<String> registrationIds) {
        this.updateKeys = new Int2BooleanOpenHashMap();
        this.updateKeys.putAll(updateKeys);
        this.registrationIds = new Int2ObjectOpenHashMap<>();
        this.registrationIds.putAll(registrationIds);
    }

    @Override
    public void encode(PacketBuffer buf) throws IOException {
        buf.writeInt(updateKeys.size());
        for (var entry : updateKeys.int2BooleanEntrySet()) {
            buf.writeInt(entry.getIntKey());
            buf.writeBoolean(entry.getBooleanValue());
        }

        // Old versions read only the prefix above; Forge does not require the packet buffer to be fully consumed.
        if (registrationIds != null && !registrationIds.isEmpty()) {
            buf.writeInt(ID_EXTENSION);
            buf.writeByte(ID_VERSION);
            buf.writeInt(registrationIds.size());
            for (var entry : registrationIds.int2ObjectEntrySet()) {
                buf.writeInt(entry.getIntKey());
                buf.writeStringToBuffer(entry.getValue());
            }
        }
    }

    @Override
    public void decode(PacketBuffer buf) throws IOException {
        updateKeys = new Int2BooleanOpenHashMap();
        registrationIds = null;
        int size = buf.readInt();
        if (size < 0 || size > MAX_KEYS) throw new IOException("Invalid synced keybind count: " + size);
        for (int i = 0; i < size; i++) {
            updateKeys.put(buf.readInt(), buf.readBoolean());
        }

        if (buf.readableBytes() < Integer.BYTES * 2 + 1 || buf.getInt(buf.readerIndex()) != ID_EXTENSION) return;
        buf.readInt();
        if (buf.readUnsignedByte() != ID_VERSION) return;
        int idCount = buf.readInt();
        if (idCount < 0 || idCount > size) throw new IOException("Invalid synced keybind identity count: " + idCount);
        registrationIds = new Int2ObjectOpenHashMap<>();
        for (int i = 0; i < idCount; i++) {
            int id = buf.readInt();
            String registrationId = buf.readStringFromBuffer(MAX_ID_LENGTH);
            if (updateKeys.containsKey(id)) registrationIds.put(id, registrationId);
        }
    }

    @Override
    public IPacket executeServer(NetHandlerPlayServer handler) {
        if (handler.playerEntity == null) return null;
        Set<String> activated = registrationIds == null || registrationIds.isEmpty() ? null : new HashSet<>();
        for (var entry : updateKeys.int2BooleanEntrySet()) {
            int id = entry.getIntKey();
            if (activated != null) {
                String registrationId = registrationIds.get(id);
                if (registrationId != null && activated.add(registrationId)) {
                    for (SyncedKeybind keybind : SyncedKeybind.getFromRegistrationId(registrationId)) {
                        keybind.serverActivate(entry.getBooleanValue(), handler.playerEntity);
                    }
                }
            } else {
                // Old clients only send the numeric ID. Keep compatibility, but never disconnect on an unknown ID.
                SyncedKeybind keybind = SyncedKeybind.getFromSyncId(id);
                if (keybind != null) keybind.serverActivate(entry.getBooleanValue(), handler.playerEntity);
            }
        }
        return null;
    }
}
