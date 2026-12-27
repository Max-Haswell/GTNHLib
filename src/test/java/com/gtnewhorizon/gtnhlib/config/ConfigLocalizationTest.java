package com.gtnewhorizon.gtnhlib.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import net.minecraftforge.common.config.ConfigCategory;

import org.junit.jupiter.api.Test;

import com.gtnewhorizon.gtnhlib.GTNHLibConfig;
import com.gtnewhorizon.gtnhlib.util.numberformatting.NumberFormatConfig;

class ConfigLocalizationTest {

    @Test
    void ownConfigCategoriesAndFieldsHaveEnglishAndRussianTranslations() throws Exception {
        Map<String, String> english = read("en_US");
        Map<String, String> russian = read("ru_RU");
        assertTranslations(english, russian, "gtnhlib.config.title");
        assertEquals("GTNH Lib Configuration", String.format(english.get("gtnhlib.config.title"), "GTNH Lib"));
        assertEquals("Настройки GTNH Lib", String.format(russian.get("gtnhlib.config.title"), "GTNH Lib"));
        assertTranslations(english, russian, LocalizedConfigEntries.booleanValueKey(true));
        assertTranslations(english, russian, LocalizedConfigEntries.booleanValueKey(false));

        assertConfig(GTNHLibConfig.class, "general", english, russian);
        assertConfig(NumberFormatConfig.class, "number_formatting", english, russian);
        for (NumberFormatConfig.LocaleOption option : NumberFormatConfig.LocaleOption.values()) {
            String key = LocalizedConfigEntries.cycleValueKey(
                    "gtnhlib.config.number_formatting.numberFormatLocale",
                    option.name());
            assertTranslations(english, russian, key);
        }
        for (String key : new String[] { "fml.configgui.applyGlobally", "fml.configgui.tooltip.applyGlobally",
                "fml.configgui.tooltip.resetToDefault", "fml.configgui.tooltip.resetAll",
                "fml.configgui.tooltip.undoChanges", "fml.configgui.tooltip.undoAll", "fml.configgui.gameRestartTitle",
                "fml.configgui.gameRestartRequired", "fml.configgui.confirmRestartMessage" }) {
            assertTranslations(english, russian, key);
        }
    }

    @Test
    void generatedKeysAreIndependentOfTheJvmLocale() throws Exception {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(new Locale("tr", "TR"));
            assertEquals(
                    "gtnhlib.config.general.ignoreneiversion",
                    fieldKey(GTNHLibConfig.class, GTNHLibConfig.class.getDeclaredField("ignoreNEIVersion"), "general"));
            assertEquals(
                    "gtnhlib.config.general.inventoryscaninterval",
                    fieldKey(
                            GTNHLibConfig.class,
                            GTNHLibConfig.class.getDeclaredField("inventoryScanInterval"),
                            "general"));
        } finally {
            Locale.setDefault(previous);
        }
    }

    @Test
    void genericGuiRetainsItsTitleFallback() {
        assertEquals("Another Mod Configuration", SimpleGuiConfig.getTitle("missingmod", "Another Mod", key -> {
            assertEquals("missingmod.config.title", key);
            return key;
        }));
        assertEquals("Another Mod Configuration", SimpleGuiConfig.getTitle("missingmod", "Another Mod", key -> null));
        assertEquals("Настройки GTNH Lib", SimpleGuiConfig.getTitle("gtnhlib", "GTNH Lib", key -> {
            assertEquals("gtnhlib.config.title", key);
            return "Настройки GTNH Lib";
        }));
    }

    private static void assertConfig(Class<?> configClass, String category, Map<String, String> english,
            Map<String, String> russian) throws Exception {
        String categoryKey = "gtnhlib.config." + category;
        assertEquals(categoryKey, languageKey(configClass, null, null, category));
        assertTranslations(english, russian, categoryKey);
        assertTranslations(english, russian, categoryKey + ".tooltip");
        for (Field field : configClass.getDeclaredFields()) {
            if (field.isSynthetic() || !Modifier.isStatic(field.getModifiers())
                    || field.isAnnotationPresent(Config.Ignore.class)) continue;
            String key = fieldKey(configClass, field, category);
            assertTrue(key.startsWith(categoryKey + "."), key);
            assertTranslations(english, russian, key);
            assertTranslations(english, russian, key + ".tooltip");
            if (field.getType() == boolean.class) {
                assertNotNull(field.getAnnotation(Config.Entry.class), field.getName());
                assertEquals(LocalizedConfigEntries.BooleanEntry.class, field.getAnnotation(Config.Entry.class).value());
            } else if (field.getType().isEnum()) {
                assertNotNull(field.getAnnotation(Config.Entry.class), field.getName());
                assertEquals(LocalizedConfigEntries.CycleEntry.class, field.getAnnotation(Config.Entry.class).value());
            }
        }
    }

    private static String fieldKey(Class<?> configClass, Field field, String category) throws Exception {
        return languageKey(configClass, field.getAnnotation(Config.LangKey.class), field.getName(), category);
    }

    private static String languageKey(Class<?> configClass, Config.LangKey annotation, String fieldName,
            String category) throws Exception {
        Method method = ConfigurationManager.class.getDeclaredMethod(
                "getLangKey",
                Class.class,
                Config.LangKey.class,
                String.class,
                ConfigCategory.class);
        method.setAccessible(true);
        return (String) method.invoke(null, configClass, annotation, fieldName, new ConfigCategory(category));
    }

    private static void assertTranslations(Map<String, String> english, Map<String, String> russian, String key) {
        assertNotNull(english.get(key), key + " (English)");
        assertNotNull(russian.get(key), key + " (Russian)");
        assertFalse(english.get(key).isEmpty(), key + " (English)");
        assertFalse(russian.get(key).isEmpty(), key + " (Russian)");
    }

    private static Map<String, String> read(String locale) throws IOException {
        Map<String, String> result = new HashMap<>();
        String path = "/assets/gtnhlib/lang/" + locale + ".lang";
        try (InputStream stream = ConfigLocalizationTest.class.getResourceAsStream(path)) {
            assertNotNull(stream, path);
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.isEmpty() || line.startsWith("#")) continue;
                    int separator = line.indexOf('=');
                    assertTrue(separator > 0, line);
                    result.put(line.substring(0, separator), line.substring(separator + 1));
                }
            }
        }
        return result;
    }
}
