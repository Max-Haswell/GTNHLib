package com.gtnewhorizon.gtnhlib.config;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;

import cpw.mods.fml.client.config.GuiConfig;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public class SimpleGuiConfig extends GuiConfig {

    public SimpleGuiConfig(GuiScreen parent, Class<?> configClass, String modID, String modName)
            throws ConfigException {
        this(parent, modID, modName, false, configClass);
    }

    public SimpleGuiConfig(GuiScreen parent, String modID, String modName, Class<?>... configClasses)
            throws ConfigException {
        this(parent, modID, modName, false, configClasses);
    }

    public SimpleGuiConfig(GuiScreen parent, String modID, String modName) throws ConfigException {
        this(parent, modID, modName, true, ConfigurationManager.getConfigClasses(modID));
    }

    public SimpleGuiConfig(GuiScreen parent, String modID, String modName, boolean categorized,
            Class<?>... configClasses) throws ConfigException {
        super(
                parent,
                ConfigurationManager.getConfigElementsMulti(categorized, configClasses),
                modID,
                false,
                false,
                getTitle(modID, modName));
    }

    static String getTitle(String modID, String modName) {
        String key = modID + ".config.title";
        String translated = I18n.format(key, modName);
        return key.equals(translated) ? modName + " Configuration" : translated;
    }
}
