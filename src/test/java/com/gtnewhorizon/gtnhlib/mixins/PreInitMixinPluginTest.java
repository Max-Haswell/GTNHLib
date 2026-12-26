package com.gtnewhorizon.gtnhlib.mixins;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

class PreInitMixinPluginTest {

    @Test
    void registersTheWorldConversionWarningMixin() {
        PreInitMixinPlugin plugin = new PreInitMixinPlugin();
        List<String> mixins = plugin.getMixins();
        assertEquals(Collections.singletonList("MixinGameData_WorldConversionWarning"), mixins);
        mixins.clear();
        assertEquals(Collections.singletonList("MixinGameData_WorldConversionWarning"), plugin.getMixins());
    }

    @Test
    void acceptsRegisteredMixinTargets() {
        PreInitMixinPlugin plugin = new PreInitMixinPlugin();
        assertTrue(plugin.shouldApplyMixin(
                "cpw.mods.fml.common.registry.GameData",
                "MixinGameData_WorldConversionWarning"));
    }
}
