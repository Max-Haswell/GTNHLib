package com.gtnewhorizon.gtnhlib.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import net.minecraftforge.common.config.Configuration;

import org.junit.jupiter.api.Test;

import cpw.mods.fml.relauncher.FMLInjectionData;

class ConfigurationManagerTest {

    @Test
    void configNodeIgnoresSyntheticOuterReferenceFields() {
        ConfigurationManager.ConfigNode root = assertDoesNotThrow(
                () -> new ConfigurationManager.ConfigNode(Outer.class));

        assertTrue(root.children.containsKey("nested"));
    }

    @Test
    void savingChangedFieldsPersistsValuesAndKeepsComments() throws Exception {
        Field home = FMLInjectionData.class.getDeclaredField("minecraftHome");
        home.setAccessible(true);
        Object previous = home.get(null);
        if (previous == null) home.set(null, new File("."));
        try {
            ConfigurationManager.registerConfig(Persisted.class);
            Configuration config = ConfigurationManager.getConfig(Persisted.class);
            assertNotNull(config);
            File file = config.getConfigFile();
            assertTrue(file.isFile());
            try {
                Persisted.value = 42;
                ConfigurationManager.save(Persisted.class);
                String content = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
                assertTrue(content.contains("I:value=42"));
                assertTrue(content.contains("A comment that must survive a programmatic save"));
                assertEquals(
                        "A comment that must survive a programmatic save",
                        config.getCategory("save_test").get("value").comment);

                Persisted.value = -1;
                config.load();
                ConfigurationManager.registerConfig(Persisted.class);
                assertEquals(42, Persisted.value);
            } finally {
                Files.deleteIfExists(file.toPath());
            }
        } finally {
            if (previous == null) home.set(null, null);
        }
    }

    @Test
    void savingAnUnregisteredClassDoesNotThrow() {
        assertDoesNotThrow(() -> ConfigurationManager.save(Unregistered.class));
        assertDoesNotThrow(() -> ConfigurationManager.save());
    }

    private static class Outer {

        Nested nested = new Nested();

        private class Nested {

            boolean enabled = true;
        }
    }

    @Config(modid = "gtnhlib-test", category = "save_test", filename = "gtnhlib-test-save", configSubDirectory = "gtnhlib-tests")
    @Config.ExcludeFromAutoGui
    private static class Persisted {

        @Config.Comment("A comment that must survive a programmatic save")
        @Config.DefaultInt(1)
        public static int value = 1;
    }

    @Config(modid = "gtnhlib-test", category = "unregistered", filename = "gtnhlib-test-unregistered")
    private static class Unregistered {

        public static int value = 1;
    }
}
