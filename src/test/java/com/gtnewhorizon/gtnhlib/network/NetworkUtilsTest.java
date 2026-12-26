package com.gtnewhorizon.gtnhlib.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.UUID;

import net.minecraft.network.PacketBuffer;

import org.junit.jupiter.api.Test;

import com.gtnewhorizon.gtnhlib.blockpos.BlockPos;
import com.gtnewhorizon.gtnhlib.network.base.NetworkUtils;
import com.gtnewhorizon.gtnhlib.teams.TeamRole;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

class NetworkUtilsTest {

    @Test
    void primitivesRoundTripThroughPacketBuffer() {
        ByteBuf bytes = Unpooled.buffer();
        try {
            PacketBuffer buffer = new PacketBuffer(bytes);
            UUID uuid = UUID.fromString("e6c5c5d1-a888-4bc2-988e-5e8c869f2e31");
            BlockPos position = new BlockPos(-13, 42, 123456);
            NetworkUtils.writeUUID(buffer, uuid);
            NetworkUtils.writeBlockPos(buffer, position);
            NetworkUtils.writeEnumValue(buffer, TeamRole.OFFICER);
            NetworkUtils.writeString(buffer, "Тест сети");
            assertEquals(uuid, NetworkUtils.readUUID(buffer));
            BlockPos decoded = NetworkUtils.readBlockPos(buffer);
            assertEquals(position.getX(), decoded.getX());
            assertEquals(position.getY(), decoded.getY());
            assertEquals(position.getZ(), decoded.getZ());
            assertEquals(TeamRole.OFFICER, NetworkUtils.readEnumValue(buffer, TeamRole.class));
            assertEquals("Тест сети", NetworkUtils.readString(buffer));
        } finally {
            bytes.release();
        }
    }

    @Test
    void invalidEnumOrdinalsAreRejected() {
        ByteBuf bytes = Unpooled.buffer();
        try {
            PacketBuffer buffer = new PacketBuffer(bytes);
            buffer.writeVarIntToBuffer(TeamRole.values().length);
            assertThrows(IllegalArgumentException.class, () -> NetworkUtils.readEnumValue(buffer, TeamRole.class));
            buffer.clear();
            buffer.writeVarIntToBuffer(-1);
            assertThrows(IllegalArgumentException.class, () -> NetworkUtils.readEnumValue(buffer, TeamRole.class));
        } finally {
            bytes.release();
        }
    }

    @Test
    void viewDistancePacketRoundTripsWithoutChangingTheWireFormat() {
        ByteBuf encoded = Unpooled.buffer();
        ByteBuf reencoded = Unpooled.buffer();
        try {
            new PacketViewDistance(17).toBytes(encoded);
            assertEquals(Integer.BYTES, encoded.readableBytes());
            assertEquals(17, encoded.getInt(0));
            PacketViewDistance decoded = new PacketViewDistance();
            decoded.fromBytes(encoded);
            decoded.toBytes(reencoded);
            assertEquals(17, reencoded.readInt());
        } finally {
            encoded.release();
            reencoded.release();
        }
    }
}
