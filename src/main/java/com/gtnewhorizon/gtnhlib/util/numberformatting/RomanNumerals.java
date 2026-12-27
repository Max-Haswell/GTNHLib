package com.gtnewhorizon.gtnhlib.util.numberformatting;

import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/** Whole numbers as roman numerals, like enchantment and potion levels. */
public final class RomanNumerals {

    /** The biggest number roman numerals can write without special symbols. */
    public static final int MAX = 3999;

    private static final TreeMap<Integer, String> NUMERALS = new TreeMap<>();
    private static final Map<Integer, String> CACHE = new ConcurrentHashMap<>();

    static {
        NUMERALS.put(1000, "M");
        NUMERALS.put(900, "CM");
        NUMERALS.put(500, "D");
        NUMERALS.put(400, "CD");
        NUMERALS.put(100, "C");
        NUMERALS.put(90, "XC");
        NUMERALS.put(50, "L");
        NUMERALS.put(40, "XL");
        NUMERALS.put(10, "X");
        NUMERALS.put(9, "IX");
        NUMERALS.put(5, "V");
        NUMERALS.put(4, "IV");
        NUMERALS.put(1, "I");
    }

    private RomanNumerals() {}

    /**
     * The number as roman numerals, like 4 as "IV". Zero is "0", negative numbers start with "-". The minimum int is
     * returned as decimal because it cannot be negated.
     */
    public static String toRoman(int number) {
        // The minimum int cannot be negated and would require over two billion numerals.
        if (number == Integer.MIN_VALUE) return Integer.toString(number);
        if (Math.abs(number) > MAX) return toRomanUncached(number);
        return CACHE.computeIfAbsent(number, RomanNumerals::toRomanUncached);
    }

    /** Like {@link #toRoman}, but as a plain number when it is further from zero than the limit. */
    public static String toRomanLimited(int number, int limit) {
        if (Math.abs((long) number) > limit) {
            return String.valueOf(number);
        }
        return toRoman(number);
    }

    /** The biggest numeral that fits, then the rest. */
    private static String toRomanUncached(int number) {
        if (number == 0) return "0";
        StringBuilder result = new StringBuilder();
        if (number < 0) {
            result.append('-');
            number = -number;
        }
        while (number > 0) {
            int floor = NUMERALS.floorKey(number);
            result.append(NUMERALS.get(floor));
            number -= floor;
        }
        return result.toString();
    }
}
