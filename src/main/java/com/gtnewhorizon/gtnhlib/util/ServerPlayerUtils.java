package com.gtnewhorizon.gtnhlib.util;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import javax.annotation.Nullable;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraftforge.common.UsernameCache;

public class ServerPlayerUtils {

    public static String getPlayerName(EntityPlayer player) {
        return player.getCommandSenderName();
    }

    public static String getPlayerName(UUID player) {
        String name = UsernameCache.getLastKnownUsername(player);
        return name == null ? player.toString() : name;
    }

    public static EntityPlayer getPlayerByUUID(World world, UUID playerId) {
        return world.func_152378_a(playerId);
    }

    public static void forAllOnlinePlayers(Consumer<EntityPlayerMP> consumer) {
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null) return;
        // Snapshot first: the consumer may add or remove players (e.g. kick on some condition), which would
        // otherwise throw ConcurrentModificationException on the live list.
        for (EntityPlayerMP playerEntity : new ArrayList<>(server.getConfigurationManager().playerEntityList)) {
            consumer.accept(playerEntity);
        }
    }

    public static Map<UUID, EntityPlayerMP> getOnlinePlayers() {
        Map<UUID, EntityPlayerMP> playerMap = new HashMap<>();
        forAllOnlinePlayers(player -> playerMap.put(player.getUniqueID(), player));
        return playerMap;
    }

    @Nullable
    public static UUID getPlayerUUID(String name) {
        for (Map.Entry<UUID, String> entry : UsernameCache.getMap().entrySet()) {
            if (entry.getValue().equals(name)) {
                return entry.getKey();
            }
        }
        return null;
    }
}
