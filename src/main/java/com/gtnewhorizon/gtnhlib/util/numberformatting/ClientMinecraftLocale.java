package com.gtnewhorizon.gtnhlib.util.numberformatting;

import net.minecraft.client.Minecraft;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

final class ClientMinecraftLocale {

    private ClientMinecraftLocale() {}

    @SideOnly(Side.CLIENT)
    static String currentLanguage() {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null) return null;
        var manager = minecraft.getLanguageManager();
        if (manager == null) return null;
        var language = manager.getCurrentLanguage();
        return language == null ? null : language.getLanguageCode();
    }
}
