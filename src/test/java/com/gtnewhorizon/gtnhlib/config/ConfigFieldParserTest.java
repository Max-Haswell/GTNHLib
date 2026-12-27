package com.gtnewhorizon.gtnhlib.config;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.Field;
import java.nio.file.Path;

import net.minecraftforge.common.config.Configuration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigFieldParserTest {

    @TempDir
    Path directory;

    private static Field field(String name) throws NoSuchFieldException {
        Field field = Values.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static Configuration config(Path directory) {
        return new Configuration(directory.resolve("arrays.cfg").toFile());
    }

    @Test
    void numericArraysRoundTripEmptyAndPopulatedValues() throws Exception {
        Field ints = field("ints");
        Field doubles = field("doubles");
        Values.ints = new int[0];
        Values.doubles = new double[0];
        assertEquals("", ConfigFieldParser.getValueAsString(null, ints));
        assertEquals("", ConfigFieldParser.getValueAsString(null, doubles));
        ConfigFieldParser.setValueFromString(null, ints, "");
        ConfigFieldParser.setValueFromString(null, doubles, "");
        assertArrayEquals(new int[0], Values.ints);
        assertArrayEquals(new double[0], Values.doubles);

        Values.ints = new int[] { -1, 0, 5 };
        Values.doubles = new double[] { -1.5, 0, 2.25 };
        ConfigFieldParser.setValueFromString(null, ints, ConfigFieldParser.getValueAsString(null, ints));
        ConfigFieldParser.setValueFromString(null, doubles, ConfigFieldParser.getValueAsString(null, doubles));
        assertArrayEquals(new int[] { -1, 0, 5 }, Values.ints);
        assertArrayEquals(new double[] { -1.5, 0, 2.25 }, Values.doubles);
        assertThrows(ConfigException.class, () -> ConfigFieldParser.setValueFromString(null, ints, "1,,2"));
        ConfigFieldParser.setValueFromString(null, ints, " 1, 2 ");
        assertArrayEquals(new int[] { 1, 2 }, Values.ints);
    }

    @Test
    void stringArraysDistinguishEmptyListsEntriesAndEmbeddedNewlines() throws Exception {
        Field field = field("strings");
        String[][] examples = { {}, { "" }, { "", "" }, { "", "a", "" }, { "a\nb", "x\\n", "" },
                { "\u0000value", "tail" } };
        for (String[] example : examples) {
            Values.strings = example;
            String wire = ConfigFieldParser.getValueAsString(null, field);
            Values.strings = null;
            ConfigFieldParser.setValueFromString(null, field, wire);
            assertArrayEquals(example, Values.strings);
        }
        Values.strings = new String[] { "one", "two" };
        assertEquals("one\ntwo", ConfigFieldParser.getValueAsString(null, field));
        ConfigFieldParser.setValueFromString(null, field, "one\ntwo\n");
        assertArrayEquals(new String[] { "one", "two", "" }, Values.strings);
    }

    @Test
    void modDefaultsAllowEmptyArraysAndPreserveExplicitStringEntries() throws Exception {
        Configuration config = config(directory);
        ConfigFieldParser.loadField(null, field("emptyInts"), config, "arrays", "emptyInts");
        ConfigFieldParser.loadField(null, field("emptyDoubles"), config, "arrays", "emptyDoubles");
        ConfigFieldParser.loadField(null, field("emptyStrings"), config, "arrays", "emptyStrings");
        ConfigFieldParser.loadField(null, field("singleEmpty"), config, "arrays", "singleEmpty");
        ConfigFieldParser.loadField(null, field("literalStrings"), config, "arrays", "literalStrings");
        assertArrayEquals(new int[0], Values.emptyInts);
        assertArrayEquals(new double[0], Values.emptyDoubles);
        assertArrayEquals(new String[0], Values.emptyStrings);
        assertArrayEquals(new String[] { "" }, Values.singleEmpty);
        assertArrayEquals(new String[] { "a,b", "", "tail" }, Values.literalStrings);
    }

    @Test
    void floatingPointDefaultsAllowNegativeValuesAndRespectExplicitRanges() throws Exception {
        Configuration config = config(directory);
        config.get("ranges", "negativeFloat", "1.0").set(-12.5f);
        config.get("ranges", "negativeDouble", "1.0").set(-12.5d);
        config.get("ranges", "boundedDouble", "1.0").set(-2.0d);
        ConfigFieldParser.loadField(null, field("negativeFloat"), config, "ranges", "negativeFloat");
        ConfigFieldParser.loadField(null, field("negativeDouble"), config, "ranges", "negativeDouble");
        ConfigFieldParser.loadField(null, field("boundedDouble"), config, "ranges", "boundedDouble");
        assertEquals(-12.5f, Values.negativeFloat);
        assertEquals(-12.5d, Values.negativeDouble);
        assertEquals(-1.0d, Values.boundedDouble);
        config.getCategory("ranges").get("boundedDouble").set(20.0d);
        ConfigFieldParser.loadField(null, field("boundedDouble"), config, "ranges", "boundedDouble");
        assertEquals(2.0d, Values.boundedDouble);
    }

    static class Values {

        static int[] ints = {};
        static double[] doubles = {};
        static String[] strings = {};

        @Config.DefaultIntList({ 1 })
        @Config.ModDetectedDefault(coremod = "java.lang.String")
        static int[] emptyInts = { 1 };

        @Config.DefaultDoubleList({ 1.0 })
        @Config.ModDetectedDefault(coremod = "java.lang.String")
        static double[] emptyDoubles = { 1.0 };

        @Config.DefaultStringList({ "fallback" })
        @Config.ModDetectedDefault(coremod = "java.lang.String")
        static String[] emptyStrings = { "fallback" };

        @Config.DefaultStringList({ "fallback" })
        @Config.ModDetectedDefault(coremod = "java.lang.String", values = { "" })
        static String[] singleEmpty = { "fallback" };

        @Config.DefaultStringList({ "fallback" })
        @Config.ModDetectedDefaultList(values = {
                @Config.ModDetectedDefault(coremod = "java.lang.String", values = { "a,b", "", "tail" }) })
        static String[] literalStrings = { "fallback" };

        static float negativeFloat = 1.0f;
        static double negativeDouble = 1.0d;

        @Config.RangeDouble(min = -1.0d, max = 2.0d)
        static double boundedDouble = 1.0d;
    }
}
