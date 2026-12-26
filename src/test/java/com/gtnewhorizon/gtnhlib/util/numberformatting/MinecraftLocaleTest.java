package com.gtnewhorizon.gtnhlib.util.numberformatting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

class MinecraftLocaleTest {

    @Test
    void minecraftLanguageCodesAreConvertedToJavaLocales() {
        assertEquals(new Locale("ru", "RU"), MinecraftLocale.resolve("ru_RU", Locale.US));
        assertEquals(Locale.US, MinecraftLocale.resolve("en_US", Locale.FRANCE));
        assertEquals(Locale.CHINA, MinecraftLocale.resolve("zh_CN", Locale.US));
        assertEquals(Locale.forLanguageTag("zh-Hant-TW"), MinecraftLocale.resolve("zh-Hant-TW", Locale.US));
    }

    @Test
    void unavailableOrInvalidGameLanguageFallsBackToJvmLocale() {
        assertEquals(Locale.FRANCE, MinecraftLocale.resolve(null, Locale.FRANCE));
        assertEquals(Locale.FRANCE, MinecraftLocale.resolve("", Locale.FRANCE));
        assertEquals(Locale.FRANCE, MinecraftLocale.resolve("not a locale", Locale.FRANCE));
    }

    @Test
    void languageChangesAreObservedWithoutATickOrCachedValue() {
        AtomicReference<String> language = new AtomicReference<>("en_US");
        assertEquals(Locale.US, MinecraftLocale.current(language::get, Locale.FRANCE));
        language.set("ru_RU");
        assertEquals(new Locale("ru", "RU"), MinecraftLocale.current(language::get, Locale.FRANCE));
        language.set(null);
        assertEquals(Locale.FRANCE, MinecraftLocale.current(language::get, Locale.FRANCE));
    }

    @Test
    void uninitializedGameUsesTheJvmFormatLocale() {
        Locale original = Locale.getDefault(Locale.Category.FORMAT);
        try {
            Locale.setDefault(Locale.Category.FORMAT, Locale.FRANCE);
            assertEquals(Locale.FRANCE, MinecraftLocale.current());
        } finally {
            Locale.setDefault(Locale.Category.FORMAT, original);
        }
    }

    @Test
    void explicitJvmAndLanguageOverridesRemainAvailable() {
        Locale original = Locale.getDefault(Locale.Category.FORMAT);
        try {
            Locale.setDefault(Locale.Category.FORMAT, Locale.FRANCE);
            assertEquals(Locale.FRANCE, NumberFormatConfig.LocaleOption.JVM_DEFAULT.getLocale());
            assertEquals(new Locale("ru", "RU"), NumberFormatConfig.LocaleOption.RUSSIAN.getLocale());
        } finally {
            Locale.setDefault(Locale.Category.FORMAT, original);
        }
    }

    @Test
    void legacySystemDefaultRemainsAnAutomaticAlias() {
        NumberFormatConfig.LocaleOption original = NumberFormatConfig.numberFormatLocale;
        try {
            NumberFormatConfig.numberFormatLocale = NumberFormatConfig.LocaleOption.MINECRAFT;
            assertFalse(NumberFormatConfig.hasCustomLocale());
            NumberFormatConfig.numberFormatLocale = NumberFormatConfig.LocaleOption.SYSTEM_DEFAULT;
            assertFalse(NumberFormatConfig.hasCustomLocale());
            assertEquals(
                    NumberFormatConfig.LocaleOption.MINECRAFT.getLocale(),
                    NumberFormatConfig.LocaleOption.SYSTEM_DEFAULT.getLocale());
            NumberFormatConfig.numberFormatLocale = NumberFormatConfig.LocaleOption.JVM_DEFAULT;
            assertTrue(NumberFormatConfig.hasCustomLocale());
        } finally {
            NumberFormatConfig.numberFormatLocale = original;
        }
    }

    @Test
    void russianFormattingUsesSpaceAndComma() {
        NumberFormatConfig.LocaleOption original = NumberFormatConfig.numberFormatLocale;
        try {
            NumberFormatConfig.numberFormatLocale = NumberFormatConfig.LocaleOption.RUSSIAN;
            assertEquals("1 024", NumberFormatUtil.formatNumber(1024));
            assertEquals("1 234,56", NumberFormatUtil.formatNumber(1234.56));
        } finally {
            NumberFormatConfig.numberFormatLocale = original;
        }
    }
}
