package com.gtnewhorizon.gtnhlib.teams;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ChatComponentTranslation;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.gtnewhorizon.gtnhlib.network.teams.TeamInfoSync;
import com.gtnewhorizon.gtnhlib.util.ServerPlayerUtils;

class TeamCommandTest {

    @AfterEach
    void clear() throws Exception {
        TeamManager.clear();
        Field team = TeamManagerClient.class.getDeclaredField("TEAM");
        team.setAccessible(true);
        team.set(null, null);
        Field role = TeamManagerClient.class.getDeclaredField("currentRole");
        role.setAccessible(true);
        role.set(null, null);
    }

    private static Object execute(String method, ICommandSender sender, Class<?>... arguments) throws Exception {
        Method target = TeamCommand.class.getDeclaredMethod(method, arguments);
        target.setAccessible(true);
        if (arguments.length == 1) return target.invoke(null, sender);
        return target.invoke(null, sender, "");
    }

    @Test
    void disbandWithoutTeamReturnsTheNormalError() throws Exception {
        EntityPlayerMP player = mock(EntityPlayerMP.class);
        when(player.getUniqueID()).thenReturn(UUID.randomUUID());
        assertEquals(0, execute("executeDisband", player, ICommandSender.class));
        ArgumentCaptor<ChatComponentTranslation> message = ArgumentCaptor.forClass(ChatComponentTranslation.class);
        verify(player).addChatMessage(message.capture());
        assertEquals("gtnhlib.chat.teams.error.not_in_team", message.getValue().getKey());
    }

    @Test
    void acceptWithoutTeamReturnsTheNormalError() throws Exception {
        EntityPlayerMP player = mock(EntityPlayerMP.class);
        UUID id = UUID.randomUUID();
        when(player.getUniqueID()).thenReturn(id);
        Team team = new Team("Inviting", UUID.randomUUID(), false);
        TeamManager.addPendingInvite(id, team);
        assertEquals(0, execute("executeAccept", player, ICommandSender.class, String.class));
        ArgumentCaptor<ChatComponentTranslation> message = ArgumentCaptor.forClass(ChatComponentTranslation.class);
        verify(player).addChatMessage(message.capture());
        assertEquals("gtnhlib.chat.teams.error.not_in_team", message.getValue().getKey());
    }

    @Test
    void clientRoleChecksAreFalseBeforeSyncAndAfterDisconnect() throws Exception {
        assertFalse(TeamManagerClient.doesPlayerSatisfyTeamRole(TeamRole.MEMBER));
        assertFalse(TeamManagerClient.canPlayerPromote(TeamRole.MEMBER));
        assertFalse(TeamManagerClient.canPlayerDemote(TeamRole.MEMBER));
        assertFalse(TeamManagerClient.canPlayerKick(TeamRole.MEMBER));
        TeamManagerClient.onTeamInfoSyncPacket(new TeamInfoSync(UUID.randomUUID(), "Team", TeamRole.OWNER));
        assertTrue(TeamManagerClient.doesPlayerSatisfyTeamRole(TeamRole.MEMBER));
        assertTrue(TeamManagerClient.canPlayerKick(TeamRole.MEMBER));
        Method disconnect = TeamManagerClient.class.getDeclaredMethod(
                "onDisconnect",
                cpw.mods.fml.common.network.FMLNetworkEvent.ClientDisconnectionFromServerEvent.class);
        disconnect.setAccessible(true);
        disconnect.invoke(null, new Object[] { null });
        assertFalse(TeamManagerClient.doesPlayerSatisfyTeamRole(TeamRole.MEMBER));
        assertFalse(TeamManagerClient.canPlayerKick(TeamRole.MEMBER));
    }

    @Test
    void adminActionsWithoutASenderAndUnknownPlayersAreSafe() {
        Team team = new Team("Team", UUID.randomUUID(), false);
        assertDoesNotThrow(() -> TeamActions.onRename(team, "Team", "Renamed", true, null));
        UUID unknown = UUID.randomUUID();
        assertEquals(unknown.toString(), ServerPlayerUtils.getPlayerName(unknown));
    }

    @Test
    void adminKickUsesTheExistingTranslation() throws Exception {
        String key = "gtnhlib.chat.teams.admin.message.kicked";
        assertTrue(contains("en_US", key + "="));
        assertTrue(contains("ru_RU", key + "="));
        assertEquals(key, TeamActions.ADMIN_KICK_MESSAGE);
    }

    private static boolean contains(String locale, String needle) throws IOException {
        String path = "/assets/gtnhlib/lang/" + locale + ".lang";
        try (InputStream stream = TeamCommandTest.class.getResourceAsStream(path)) {
            if (stream == null) return false;
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) if (line.contains(needle)) return true;
            }
        }
        return false;
    }
}
