package com.gtnewhorizon.gtnhlib.util.numberformatting;

import java.util.Locale;
import java.util.function.Supplier;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.relauncher.FMLLaunchHandler;
import cpw.mods.fml.relauncher.Side;

final class MinecraftLocale {

    private static volatile CachedLocale cached;

    private MinecraftLocale() {}

    static Locale current() {
        Locale fallback = Locale.getDefault(Locale.Category.FORMAT);
        try {
            if (FMLLaunchHandler.side() == Side.CLIENT && FMLCommonHandler.instance().getEffectiveSide().isClient()) {
                return current(ClientMinecraftLocale::currentLanguage, fallback);
            }
        } catch (RuntimeException | LinkageError ignored) {
            // The game may not be initialized yet (for example, in tests or during early startup).
        }
        return fallback;
    }

    static Locale current(Supplier<String> languageCode, Locale fallback) {
        return resolve(languageCode.get(), fallback);
    }

    static Locale resolve(String languageCode, Locale fallback) {
        if (languageCode == null) return fallback;
        String code = languageCode.trim().replace('_', '-');
        if (code.isEmpty()) return fallback;
        CachedLocale previous = cached;
        if (previous != null && previous.code.equals(code)) return previous.locale;
        Locale locale = Locale.forLanguageTag(code);
        if (locale.getLanguage().isEmpty()) return fallback;
        cached = new CachedLocale(code, locale);
        return locale;
    }

    private static final class CachedLocale {

        private final String code;
        private final Locale locale;

        private CachedLocale(String code, Locale locale) {
            this.code = code;
            this.locale = locale;
        }
    }
}
