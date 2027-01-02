package com.gtnewhorizon.gtnhlib.integration.mui2;

import java.util.Objects;
import java.util.UUID;

import javax.annotation.Nonnull;

import net.minecraft.network.PacketBuffer;

import com.github.bsideup.jabel.Desugar;

@Desugar
public record GuiView(ScreenType type, UUID currentTeam) {

    public GuiView(ScreenType type, @Nonnull UUID currentTeam) {
        this.type = type;
        this.currentTeam = currentTeam;
    }

    public static GuiView getDefaultView(@Nonnull UUID team) {
        return new GuiView(ScreenType.PLAYER_LIST, team);
    }

    public void writeToBuf(PacketBuffer buffer) {
        buffer.writeInt(type.ordinal());
        buffer.writeLong(currentTeam.getMostSignificantBits());
        buffer.writeLong(currentTeam.getLeastSignificantBits());
    }

    public static GuiView readFromBuf(PacketBuffer buffer) {
        // The ordinal comes straight off the wire; fail with a named error instead of a bare
        // ArrayIndexOutOfBoundsException from values()[...]. (Unchecked: readGuiData cannot declare IOException.)
        int ordinal = buffer.readInt();
        ScreenType[] types = ScreenType.values();
        if (ordinal < 0 || ordinal >= types.length) {
            throw new IllegalArgumentException("Invalid ScreenType ordinal: " + ordinal);
        }
        return new GuiView(types[ordinal], new UUID(buffer.readLong(), buffer.readLong()));
    }

    public static GuiView deepCopyOf(GuiView value) {
        // GuiViewSyncValue.createDeepCopyOf forwards whatever the supplier holds, null included.
        if (value == null) return null;
        return new GuiView(value.type, value.currentTeam);
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof GuiView guiView)) return false;
        return type == guiView.type && Objects.equals(currentTeam, guiView.currentTeam);
    }

    @Override
    public int hashCode() {
        // equals was overridden without hashCode (unlike sibling DisplayItem): equal views hashed by identity,
        // which breaks any hash-based collection or dedup a consumer puts them in.
        return Objects.hash(type, currentTeam);
    }

}
