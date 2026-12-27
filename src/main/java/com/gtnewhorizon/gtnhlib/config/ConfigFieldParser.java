package com.gtnewhorizon.gtnhlib.config;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import javax.annotation.Nullable;

import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;

import cpw.mods.fml.common.Loader;
import it.unimi.dsi.fastutil.objects.Object2BooleanMap;
import it.unimi.dsi.fastutil.objects.Object2BooleanOpenHashMap;
import lombok.SneakyThrows;

public class ConfigFieldParser {

    private static final Map<Class<?>, Parser> PARSERS = new HashMap<>();
    private static final Object2BooleanMap<String> detectedMods = new Object2BooleanOpenHashMap<>();

    static {
        PARSERS.put(boolean.class, new BooleanParser());
        PARSERS.put(Boolean.class, new BooleanParser());
        PARSERS.put(int.class, new IntParser());
        PARSERS.put(Integer.class, new IntParser());
        PARSERS.put(float.class, new FloatParser());
        PARSERS.put(Float.class, new FloatParser());
        PARSERS.put(double.class, new DoubleParser());
        PARSERS.put(Double.class, new DoubleParser());
        PARSERS.put(String.class, new StringParser());
        PARSERS.put(String[].class, new StringArrayParser());
        PARSERS.put(double[].class, new DoubleArrayParser());
        PARSERS.put(int[].class, new IntArrayParser());
        PARSERS.put(Enum.class, new EnumParser());
    }

    public static void loadField(Object instance, Field field, Configuration config, String category, String key)
            throws ConfigException {
        try {
            Parser parser = getParser(field);
            var comment = Optional.ofNullable(field.getAnnotation(Config.Comment.class)).map(Config.Comment::value)
                    .map((lines) -> String.join("\n", lines)).orElse("");
            final var name = getFieldName(field);
            final var defValueString = getModDefault(field);
            parser.load(instance, defValueString, field, config, category, name, comment, key);
        } catch (Exception e) {
            throw new ConfigException(
                    "Failed to load field " + field.getName()
                            + " of type "
                            + field.getType().getSimpleName()
                            + " in class "
                            + field.getDeclaringClass().getName()
                            + ". Caused by: "
                            + e);
        }
    }

    public static void saveField(Object instance, Field field, Configuration config, String category)
            throws ConfigException {
        try {
            final var name = getFieldName(field);
            Parser parser = getParser(field);
            parser.save(instance, field, config, category, name);
        } catch (Exception e) {
            throw new ConfigException(
                    "Failed to save field " + field.getName()
                            + " of type "
                            + field.getType().getSimpleName()
                            + " in class "
                            + field.getDeclaringClass().getName()
                            + ". Caused by: "
                            + e);
        }
    }

    private static Parser getParser(Field field) throws ConfigException {
        Class<?> fieldClass = field.getType();
        Parser parser = PARSERS.get(fieldClass);
        if (Enum.class.isAssignableFrom(fieldClass)) {
            parser = PARSERS.get(Enum.class);
        }

        if (parser == null) {
            throw new ConfigException("No parser found for field");
        }

        return parser;
    }

    @SuppressWarnings("BooleanMethodIsAlwaysInverted")
    public static boolean canParse(Field field) {
        Class<?> fieldClass = field.getType();
        return PARSERS.containsKey(fieldClass) || Enum.class.isAssignableFrom(fieldClass);
    }

    public static String getFieldName(Field field) {
        if (field.isAnnotationPresent(Config.Name.class)) {
            return field.getAnnotation(Config.Name.class).value();
        }
        return field.getName();
    }

    private static @Nullable String getModDefault(Field field) {
        Config.ModDetectedDefault modDefault = getModDefaultAnnotation(field);
        if (modDefault == null) return null;
        return modDefault.values().length != 0 ? String.join(",", modDefault.values()) : modDefault.value().trim();
    }

    private static @Nullable Config.ModDetectedDefault getModDefaultAnnotation(Field field) {
        final var modDefaultList = field.getAnnotation(Config.ModDetectedDefaultList.class);
        if (modDefaultList != null) {
            return Arrays.stream(modDefaultList.values()).filter(ConfigFieldParser::isModDetected).findFirst()
                    .orElse(null);
        }
        final var modDefault = field.getAnnotation(Config.ModDetectedDefault.class);
        return isModDetected(modDefault) ? modDefault : null;
    }

    private static String[] splitCommaList(String value) {
        return value.trim().isEmpty() ? new String[0] : value.split(",", -1);
    }

    private static boolean isModDetected(Config.ModDetectedDefault modDefault) {
        if (modDefault == null) return false;
        final var modID = modDefault.modID();
        final var coremod = modDefault.coremod();
        if (modID.isEmpty() && coremod.isEmpty()) return false;
        return detectedMods.computeIfAbsent(modID.isEmpty() ? coremod : modID, id -> {
            if (!coremod.isEmpty()) {
                try {
                    Class.forName(coremod);
                    return true;
                } catch (ClassNotFoundException ignored) {}
            }

            return !modID.isEmpty() && Loader.isModLoaded(modID);
        });
    }

    static String getValueAsString(@Nullable Object instance, Field field) throws ConfigException {
        try {
            final var parser = getParser(field);
            return parser.getAsString(instance, field);
        } catch (Exception e) {
            throw new ConfigException(
                    "Failed to get value as string for field " + field.getName()
                            + " of type "
                            + field.getType().getSimpleName()
                            + " in class "
                            + field.getDeclaringClass().getName()
                            + ". Caused by: "
                            + e);
        }
    }

    static void setValueFromString(@Nullable Object instance, Field field, String value) throws ConfigException {
        try {
            final var parser = getParser(field);
            parser.setFromString(instance, value, field);
        } catch (Exception e) {
            throw new ConfigException(
                    "Failed to set value from string for field " + field.getName()
                            + " of type "
                            + field.getType().getSimpleName()
                            + " in class "
                            + field.getDeclaringClass().getName()
                            + ". Caused by: "
                            + e);
        }

    }

    @SneakyThrows
    private static Field extractField(Class<?> clazz, String field) {
        return clazz.getDeclaredField(field);
    }

    @SneakyThrows
    private static Object extractValue(Field field) {
        return field.get(null);
    }

    public interface Parser {

        void load(@Nullable Object instance, @Nullable String defValueString, Field field, Configuration config,
                String category, String name, String comment, String langKey);

        void save(@Nullable Object instance, Field field, Configuration config, String category, String name);

        void setFromString(@Nullable Object instance, String value, Field field);

        String getAsString(@Nullable Object instance, Field field);
    }

    private static class BooleanParser implements Parser {

        @Override
        @SneakyThrows
        public void load(@Nullable Object instance, @Nullable String defValueString, Field field, Configuration config,
                String category, String name, String comment, String langKey) {
            final var defaultValue = fromStringOrDefault(instance, defValueString, field);
            field.setBoolean(instance, config.getBoolean(name, category, defaultValue, comment, langKey));
        }

        @Override
        @SneakyThrows
        public void save(@Nullable Object instance, Field field, Configuration config, String category, String name) {
            boolean boxed = field.getType().equals(Boolean.class);
            Property prop = config.getCategory(category).get(name);
            prop.set(boxed ? (Boolean) field.get(instance) : field.getBoolean(instance));
        }

        @SneakyThrows
        private boolean fromStringOrDefault(@Nullable Object instance, @Nullable String defValueString, Field field) {
            final var boxed = field.getType().equals(Boolean.class);
            if (defValueString == null) {
                return Optional.ofNullable(field.getAnnotation(Config.DefaultBoolean.class))
                        .map(Config.DefaultBoolean::value)
                        .orElse(boxed ? (Boolean) field.get(instance) : field.getBoolean(instance));
            }

            // Boolean.parseBoolean returns false for any string that is not "true" which is probably not desired here
            if (!"true".equalsIgnoreCase(defValueString) && !"false".equalsIgnoreCase(defValueString)) {
                throw new ConfigException("Invalid boolean value: " + defValueString);
            }

            return Boolean.parseBoolean(defValueString);
        }

        @Override
        @SneakyThrows
        public void setFromString(@Nullable Object instance, String value, Field field) {
            final var boxed = field.getType().equals(Boolean.class);
            if (boxed) {
                field.set(instance, Boolean.parseBoolean(value));
                return;
            }

            field.setBoolean(instance, Boolean.parseBoolean(value));
        }

        @Override
        @SneakyThrows
        public String getAsString(@Nullable Object instance, Field field) {
            final var boxed = field.getType().equals(Boolean.class);
            return Boolean.toString(boxed ? (Boolean) field.get(instance) : field.getBoolean(instance));
        }
    }

    private static class IntParser implements Parser {

        @Override
        @SneakyThrows
        public void load(@Nullable Object instance, @Nullable String defValueString, Field field, Configuration config,
                String category, String name, String comment, String langKey) {
            final var range = Optional.ofNullable(field.getAnnotation(Config.RangeInt.class));
            final var min = range.map(Config.RangeInt::min).orElse(Integer.MIN_VALUE);
            final var max = range.map(Config.RangeInt::max).orElse(Integer.MAX_VALUE);
            final var defaultValue = fromStringOrDefault(instance, defValueString, field);

            field.setInt(instance, config.getInt(name, category, defaultValue, min, max, comment, langKey));
        }

        @Override
        @SneakyThrows
        public void save(@Nullable Object instance, Field field, Configuration config, String category, String name) {
            boolean boxed = field.getType().equals(Integer.class);
            Property prop = config.getCategory(category).get(name);
            prop.set(boxed ? (Integer) field.get(instance) : field.getInt(instance));
        }

        @SneakyThrows
        private int fromStringOrDefault(@Nullable Object instance, @Nullable String defValueString, Field field) {
            final var boxed = field.getType().equals(Integer.class);
            if (defValueString == null) {
                return Optional.ofNullable(field.getAnnotation(Config.DefaultInt.class)).map(Config.DefaultInt::value)
                        .orElse(boxed ? (Integer) field.get(instance) : field.getInt(instance));
            }

            return Integer.parseInt(defValueString);
        }

        @Override
        @SneakyThrows
        public void setFromString(@Nullable Object instance, String value, Field field) {
            final var boxed = field.getType().equals(Integer.class);
            if (boxed) {
                field.set(instance, Integer.parseInt(value));
                return;
            }

            field.setInt(instance, Integer.parseInt(value));
        }

        @Override
        @SneakyThrows
        public String getAsString(@Nullable Object instance, Field field) {
            final var boxed = field.getType().equals(Integer.class);
            return Integer.toString(boxed ? (Integer) field.get(instance) : field.getInt(instance));
        }
    }

    private static class FloatParser implements Parser {

        @Override
        @SneakyThrows
        public void load(@Nullable Object instance, @Nullable String defValueString, Field field, Configuration config,
                String category, String name, String comment, String langKey) {
            final var range = Optional.ofNullable(field.getAnnotation(Config.RangeFloat.class));
            final var min = range.map(Config.RangeFloat::min).orElse(-Float.MAX_VALUE);
            final var max = range.map(Config.RangeFloat::max).orElse(Float.MAX_VALUE);
            final var defaultValue = fromStringOrDefault(instance, defValueString, field);
            field.setFloat(instance, config.getFloat(name, category, defaultValue, min, max, comment, langKey));
        }

        @Override
        @SneakyThrows
        public void save(@Nullable Object instance, Field field, Configuration config, String category, String name) {
            boolean boxed = field.getType().equals(Float.class);
            Property prop = config.getCategory(category).get(name);
            prop.set(boxed ? (Float) field.get(instance) : field.getFloat(instance));
        }

        @SneakyThrows
        private float fromStringOrDefault(@Nullable Object instance, @Nullable String defValueString, Field field) {
            final var boxed = field.getType().equals(Float.class);
            if (defValueString == null) {
                return Optional.ofNullable(field.getAnnotation(Config.DefaultFloat.class))
                        .map(Config.DefaultFloat::value)
                        .orElse(boxed ? (Float) field.get(instance) : field.getFloat(instance));
            }

            return Float.parseFloat(defValueString);
        }

        @Override
        @SneakyThrows
        public void setFromString(@org.jetbrains.annotations.Nullable Object instance, String value, Field field) {
            final var boxed = field.getType().equals(Float.class);
            if (boxed) {
                field.set(instance, Float.parseFloat(value));
                return;
            }

            field.setFloat(instance, Float.parseFloat(value));
        }

        @Override
        @SneakyThrows
        public String getAsString(@Nullable Object instance, Field field) {
            final var boxed = field.getType().equals(Float.class);
            return Float.toString(boxed ? (Float) field.get(instance) : field.getFloat(instance));
        }
    }

    private static class DoubleParser implements Parser {

        @Override
        @SneakyThrows
        public void load(@Nullable Object instance, @Nullable String defValueString, Field field, Configuration config,
                String category, String name, String comment, String langKey) {
            final var range = Optional.ofNullable(field.getAnnotation(Config.RangeDouble.class));
            final var min = range.map(Config.RangeDouble::min).orElse(-Double.MAX_VALUE);
            final var max = range.map(Config.RangeDouble::max).orElse(Double.MAX_VALUE);
            final var defaultValue = fromStringOrDefault(instance, defValueString, field);

            final var defaultValueComment = comment + " [range: "
                    + min
                    + " ~ "
                    + max
                    + ", default: "
                    + defaultValue
                    + "]";
            double value = config.get(category, name, defaultValue, defaultValueComment, min, max)
                    .setLanguageKey(langKey).getDouble();
            field.setDouble(instance, Math.max(min, Math.min(max, value)));
        }

        @Override
        @SneakyThrows
        public void save(@Nullable Object instance, Field field, Configuration config, String category, String name) {
            boolean boxed = field.getType().equals(Double.class);
            Property prop = config.getCategory(category).get(name);
            prop.set(boxed ? (Double) field.get(instance) : field.getDouble(instance));
        }

        @SneakyThrows
        private double fromStringOrDefault(@Nullable Object instance, @Nullable String defValueString, Field field) {
            final var boxed = field.getType().equals(Double.class);
            if (defValueString == null) {
                return Optional.ofNullable(field.getAnnotation(Config.DefaultDouble.class))
                        .map(Config.DefaultDouble::value)
                        .orElse(boxed ? (Double) field.get(instance) : field.getDouble(instance));
            }

            return Double.parseDouble(defValueString);
        }

        @Override
        @SneakyThrows
        public void setFromString(@Nullable Object instance, String value, Field field) {
            final var boxed = field.getType().equals(Double.class);
            if (boxed) {
                field.set(instance, Double.parseDouble(value));
                return;
            }

            field.setDouble(instance, Double.parseDouble(value));
        }

        @Override
        @SneakyThrows
        public String getAsString(@Nullable Object instance, Field field) {
            final var boxed = field.getType().equals(Double.class);
            return Double.toString(boxed ? (Double) field.get(instance) : field.getDouble(instance));
        }
    }

    private static class StringParser implements Parser {

        @Override
        @SneakyThrows
        public void load(@Nullable Object instance, @Nullable String defValueString, Field field, Configuration config,
                String category, String name, String comment, String langKey) {
            final var defaultValue = fromStringOrDefault(instance, defValueString, field);
            final var pattern = Optional.ofNullable(field.getAnnotation(Config.Pattern.class))
                    .map(Config.Pattern::value).map(Pattern::compile).orElse(null);
            field.set(instance, config.getString(name, category, defaultValue, comment, langKey, pattern));
        }

        @Override
        @SneakyThrows
        public void save(@Nullable Object instance, Field field, Configuration config, String category, String name) {
            Property prop = config.getCategory(category).get(name);
            prop.set((String) field.get(instance));
        }

        @SneakyThrows
        private String fromStringOrDefault(@Nullable Object instance, @Nullable String defValueString, Field field) {
            if (defValueString == null) {
                return Optional.ofNullable(field.getAnnotation(Config.DefaultString.class))
                        .map(Config.DefaultString::value).orElse((String) field.get(instance));
            }

            return defValueString;
        }

        @Override
        @SneakyThrows
        public void setFromString(@Nullable Object instance, String value, Field field) {
            field.set(instance, value);
        }

        @Override
        @SneakyThrows
        public String getAsString(@Nullable Object instance, Field field) {
            return (String) field.get(instance);
        }
    }

    private static class EnumParser implements Parser {

        @Override
        @SneakyThrows
        public void load(@Nullable Object instance, @Nullable String defValueString, Field field, Configuration config,
                String category, String name, String comment, String langKey) {
            Class<?> fieldClass = field.getType();
            final var enumValues = Arrays.stream((Object[]) fieldClass.getDeclaredMethod("values").invoke(instance))
                    .map((obj) -> (Enum<?>) obj).collect(Collectors.toList());
            final var defaultValue = fromStringOrDefault(instance, defValueString, field, enumValues);
            final var possibleValues = enumValues.stream().map(Enum::name).toArray(String[]::new);
            String value = config.getString(
                    name,
                    category,
                    defaultValue.name(),
                    comment + "\nPossible values: " + Arrays.toString(possibleValues) + "\n",
                    possibleValues,
                    langKey);

            try {
                boolean saveOnExit = false;
                if (!Arrays.asList(possibleValues).contains(value)) {
                    value = Optional.ofNullable(getEnumIgnoredCase(value, possibleValues))
                            .orElseThrow(NoSuchFieldException::new);
                    saveOnExit = true;
                }
                Field enumField = fieldClass.getDeclaredField(value);
                if (!enumField.isEnumConstant()) {
                    throw new NoSuchFieldException();
                }
                field.set(instance, enumField.get(instance));
                if (saveOnExit) {
                    save(instance, field, config, category, name);
                }
            } catch (NoSuchFieldException e) {
                ConfigurationManager.LOGGER.warn(
                        "Invalid value {} for enum configuration field {} of type {} in config class {}! Using default value of {}!",
                        value,
                        field.getName(),
                        fieldClass.getName(),
                        field.getDeclaringClass().getName(),
                        defaultValue);
                field.set(instance, defaultValue);
                save(instance, field, config, category, name);
            }
        }

        @Override
        @SneakyThrows
        public void save(@Nullable Object instance, Field field, Configuration config, String category, String name) {
            Property prop = config.getCategory(category).get(name);
            prop.set(((Enum<?>) field.get(instance)).name());
        }

        @SneakyThrows
        private Enum<?> fromStringOrDefault(@Nullable Object instance, @Nullable String defValueString, Field field,
                List<? extends Enum<?>> validValues) {
            Enum<?> value;
            if (defValueString == null) {
                value = (Enum<?>) Optional.ofNullable(field.getAnnotation(Config.DefaultEnum.class))
                        .map(Config.DefaultEnum::value).map((defName) -> extractField(field.getType(), defName))
                        .map(ConfigFieldParser::extractValue).orElse(field.get(instance));
            } else {
                final var modDefaultField = extractField(field.getType(), defValueString);
                value = (Enum<?>) extractValue(modDefaultField);
            }

            if (value == null) {
                throw new ConfigException("Invalid default value for enum field! Valid values are " + validValues);
            }

            return value;
        }

        private @Nullable String getEnumIgnoredCase(String value, String[] validValues) {
            for (String valid : validValues) {
                if (valid.equalsIgnoreCase(value)) {
                    return valid;
                }
            }
            return null;
        }

        @Override
        @SneakyThrows
        public void setFromString(@Nullable Object instance, String value, Field field) {
            Field enumField = field.getType().getDeclaredField(value);
            if (!enumField.isEnumConstant()) {
                throw new NoSuchFieldException();
            }
            field.set(instance, enumField.get(instance));
        }

        @Override
        @SneakyThrows
        public String getAsString(@org.jetbrains.annotations.Nullable Object instance, Field field) {
            return ((Enum<?>) field.get(instance)).name();
        }
    }

    private static class StringArrayParser implements Parser {

        // Keep the legacy newline format for ordinary values, but disambiguate empty entries and embedded newlines.
        private static final String ARRAY_PREFIX = "\u0000";

        @Override
        @SneakyThrows
        public void load(@Nullable Object instance, @Nullable String defValueString, Field field, Configuration config,
                String category, String name, String comment, String langKey) {
            final var defaultValue = fromStringOrDefault(instance, defValueString, field);
            final var value = config.getStringList(name, category, defaultValue, comment, null, langKey);
            field.set(instance, value);
        }

        @Override
        @SneakyThrows
        public void save(@Nullable Object instance, Field field, Configuration config, String category, String name) {
            final var prop = config.getCategory(category).get(name);
            prop.set((String[]) field.get(instance));
        }

        @SneakyThrows
        private String[] fromStringOrDefault(@Nullable Object instance, @Nullable String defValueString, Field field) {
            String[] value;
            if (defValueString == null) {
                value = Optional.ofNullable(field.getAnnotation(Config.DefaultStringList.class))
                        .map(Config.DefaultStringList::value).orElse((String[]) field.get(instance));
            } else {
                Config.ModDetectedDefault modDefault = getModDefaultAnnotation(field);
                value = modDefault != null && modDefault.values().length != 0 ? modDefault.values()
                        : splitCommaList(defValueString);
            }
            return value == null ? new String[0] : value;
        }

        @Override
        @SneakyThrows
        public void setFromString(@Nullable Object instance, String value, Field field) {
            if (value.isEmpty()) {
                field.set(instance, new String[0]);
                return;
            }
            if (!value.startsWith(ARRAY_PREFIX)) {
                field.set(instance, value.split("\n", -1));
                return;
            }
            String[] values = value.substring(ARRAY_PREFIX.length()).split("\n", -1);
            for (int i = 0; i < values.length; i++) {
                StringBuilder decoded = new StringBuilder();
                for (int j = 0; j < values[i].length(); j++) {
                    char c = values[i].charAt(j);
                    if (c == '\\' && j + 1 < values[i].length()) {
                        char next = values[i].charAt(j + 1);
                        if (next == '\\' || next == 'n') {
                            decoded.append(next == 'n' ? '\n' : '\\');
                            j++;
                            continue;
                        }
                    }
                    decoded.append(c);
                }
                values[i] = decoded.toString();
            }
            field.set(instance, values);
        }

        @Override
        @SneakyThrows
        public String getAsString(@Nullable Object instance, Field field) {
            String[] values = (String[]) field.get(instance);
            if (values == null || values.length == 0) return "";
            boolean escape = values[0] != null && values[0].startsWith(ARRAY_PREFIX);
            for (String value : values) {
                if (value == null || value.isEmpty() || value.indexOf('\n') >= 0) escape = true;
            }
            if (!escape) return String.join("\n", values);
            String[] escaped = new String[values.length];
            for (int i = 0; i < values.length; i++) {
                escaped[i] = values[i] == null ? "" : values[i].replace("\\", "\\\\").replace("\n", "\\n");
            }
            return ARRAY_PREFIX + String.join("\n", escaped);
        }
    }

    private static class DoubleArrayParser implements Parser {

        @Override
        @SneakyThrows
        public void load(@Nullable Object instance, @Nullable String defValueString, Field field, Configuration config,
                String category, String name, String comment, String langKey) {
            final var defaultValue = fromStringOrDefault(instance, defValueString, field);

            String[] stringValues = new String[defaultValue.length];
            for (int i = 0; i < defaultValue.length; i++) {
                stringValues[i] = Double.toString(defaultValue[i]);
            }
            comment = comment + " [default: " + Arrays.toString(stringValues) + "]";
            double[] value = config.get(category, name, defaultValue, comment).setLanguageKey(langKey).getDoubleList();

            field.set(instance, value);
        }

        @Override
        @SneakyThrows
        public void save(@Nullable Object instance, Field field, Configuration config, String category, String name) {
            Property prop = config.getCategory(category).get(name);
            prop.set((double[]) field.get(instance));
        }

        @SneakyThrows
        private double[] fromStringOrDefault(@Nullable Object instance, @Nullable String defValueString, Field field) {
            double[] value;
            if (defValueString == null) {
                value = Optional.ofNullable(field.getAnnotation(Config.DefaultDoubleList.class))
                        .map(Config.DefaultDoubleList::value).orElse((double[]) field.get(instance));
            } else {
                value = Arrays.stream(splitCommaList(defValueString)).mapToDouble(s -> Double.parseDouble(s.trim()))
                        .toArray();
            }

            return value == null ? new double[0] : value;
        }

        @Override
        @SneakyThrows
        public void setFromString(@Nullable Object instance, String value, Field field) {
            field.set(instance,
                    Arrays.stream(splitCommaList(value)).mapToDouble(s -> Double.parseDouble(s.trim())).toArray());
        }

        @Override
        @SneakyThrows
        public String getAsString(@Nullable Object instance, Field field) {
            double[] value = (double[]) field.get(instance);
            return value == null ? ""
                    : Arrays.stream(value).mapToObj(Double::toString).collect(Collectors.joining(","));
        }
    }

    private static class IntArrayParser implements Parser {

        @Override
        @SneakyThrows
        public void load(@Nullable Object instance, @Nullable String defValueString, Field field, Configuration config,
                String category, String name, String comment, String langKey) {
            final var defaultValue = fromStringOrDefault(instance, defValueString, field);
            String[] stringValues = new String[defaultValue.length];
            for (int i = 0; i < defaultValue.length; i++) {
                stringValues[i] = Integer.toString(defaultValue[i]);
            }
            comment = comment + " [default: " + Arrays.toString(stringValues) + "]";
            int[] value = config.get(category, name, defaultValue, comment).setLanguageKey(langKey).getIntList();

            field.set(instance, value);
        }

        @Override
        @SneakyThrows
        public void save(@Nullable Object instance, Field field, Configuration config, String category, String name) {
            Property prop = config.getCategory(category).get(name);
            prop.set((int[]) field.get(instance));
        }

        @SneakyThrows
        private int[] fromStringOrDefault(@Nullable Object instance, @Nullable String defValueString, Field field) {
            int[] value;
            if (defValueString == null) {
                value = Optional.ofNullable(field.getAnnotation(Config.DefaultIntList.class))
                        .map(Config.DefaultIntList::value).orElse((int[]) field.get(instance));
            } else {
                value = Arrays.stream(splitCommaList(defValueString)).mapToInt(s -> Integer.parseInt(s.trim()))
                        .toArray();
            }

            return value == null ? new int[0] : value;
        }

        @Override
        @SneakyThrows
        public void setFromString(@Nullable Object instance, String value, Field field) {
            field.set(instance,
                    Arrays.stream(splitCommaList(value)).mapToInt(s -> Integer.parseInt(s.trim())).toArray());
        }

        @Override
        @SneakyThrows
        public String getAsString(@Nullable Object instance, Field field) {
            int[] value = (int[]) field.get(instance);
            return value == null ? ""
                    : Arrays.stream(value).mapToObj(Integer::toString).collect(Collectors.joining(","));
        }
    }
}
