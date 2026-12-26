package com.gtnewhorizon.gtnhlib;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

class LocalizationTest {

    private static final Pattern PLACEHOLDERS = Pattern.compile("%(?:[0-9]+\\$)?[a-zA-Z]");
    private static final Pattern COLORS = Pattern.compile("§[0-9a-fk-or]", Pattern.CASE_INSENSITIVE);

    @Test
    void russianContainsEveryEnglishKeyWithoutDuplicates() throws IOException {
        Map<String, String> english = read("en_US");
        Map<String, String> russian = read("ru_RU");
        assertFalse(english.isEmpty());
        assertEquals(english.keySet(), russian.keySet());
        for (Map.Entry<String, String> entry : english.entrySet()) {
            String key = entry.getKey();
            String translated = russian.get(key);
            assertNotNull(translated, key);
            assertFalse(translated.isEmpty(), key);
            assertEquals(matches(PLACEHOLDERS, entry.getValue()), matches(PLACEHOLDERS, translated), key);
            assertEquals(matches(COLORS, entry.getValue()), matches(COLORS, translated), key);
        }
    }

    private static Map<String, String> read(String locale) throws IOException {
        Map<String, String> entries = new LinkedHashMap<>();
        String resource = "/assets/gtnhlib/lang/" + locale + ".lang";
        try (InputStream stream = LocalizationTest.class.getResourceAsStream(resource)) {
            assertNotNull(stream, resource);
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.trim().isEmpty() || line.startsWith("#")) continue;
                    int separator = line.indexOf('=');
                    assertTrue(separator > 0, line);
                    String key = line.substring(0, separator);
                    assertFalse(entries.containsKey(key), key);
                    entries.put(key, line.substring(separator + 1));
                }
            }
        }
        return entries;
    }

    private static List<String> matches(Pattern pattern, String value) {
        List<String> matches = new ArrayList<>();
        Matcher matcher = pattern.matcher(value);
        while (matcher.find()) matches.add(matcher.group());
        return matches;
    }
}
