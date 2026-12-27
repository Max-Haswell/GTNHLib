package com.gtnewhorizon.gtnhlib.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.Collections;
import java.util.UUID;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;

import org.apache.commons.lang3.tuple.Pair;
import org.junit.jupiter.api.Test;

import com.gtnewhorizon.gtnhlib.network.base.NetworkUtils;
import com.gtnewhorizon.gtnhlib.network.teams.TeamDataSync;
import com.gtnewhorizon.gtnhlib.network.teams.TeamInfoSync;
import com.gtnewhorizon.gtnhlib.teams.TeamRole;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

class TeamPacketsTest {

    @Test
    void teamInfoRejectsInvalidRoleOrdinals() throws IOException {
        ByteBuf bytes = Unpooled.buffer();
        try {
            PacketBuffer buffer = new PacketBuffer(bytes);
            UUID id = UUID.randomUUID();
            new TeamInfoSync(id, "Команда", TeamRole.OFFICER).encode(buffer);
            TeamInfoSync decoded = new TeamInfoSync();
            decoded.decode(buffer);
            assertEquals(id, decoded.uuid);
            assertEquals("Команда", decoded.name);
            assertEquals(TeamRole.OFFICER, decoded.role);
            bytes.clear();
            NetworkUtils.writeUUID(buffer, id);
            buffer.writeStringToBuffer("Team");
            buffer.writeShort(-1);
            assertThrows(IOException.class, () -> new TeamInfoSync().decode(buffer));
        } finally {
            bytes.release();
        }
    }

    @Test
    void teamDataRejectsImpossibleCountsAndRoundTripsEmptyTags() throws IOException {
        ByteBuf bytes = Unpooled.buffer();
        try {
            PacketBuffer buffer = new PacketBuffer(bytes);
            buffer.writeBoolean(true);
            buffer.writeShort(-1);
            assertThrows(IOException.class, () -> new TeamDataSync().decode(buffer));
            bytes.clear();
            new TeamDataSync(Collections.singletonList(Pair.of("key", new NBTTagCompound()))).encode(buffer);
            TeamDataSync decoded = new TeamDataSync();
            decoded.decode(buffer);
            assertTrue(decoded.complete);
            assertEquals(1, decoded.data.size());
            assertEquals("key", decoded.data.get(0).getLeft());
            assertTrue(decoded.data.get(0).getRight().hasNoTags());
        } finally {
            bytes.release();
        }
    }
}
