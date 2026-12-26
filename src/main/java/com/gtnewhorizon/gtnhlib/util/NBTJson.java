package com.gtnewhorizon.gtnhlib.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagByte;
import net.minecraft.nbt.NBTTagByteArray;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagDouble;
import net.minecraft.nbt.NBTTagFloat;
import net.minecraft.nbt.NBTTagInt;
import net.minecraft.nbt.NBTTagIntArray;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagLong;
import net.minecraft.nbt.NBTTagShort;
import net.minecraft.nbt.NBTTagString;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

// Taken from NEI
public class NBTJson {

    private static final String CUSTOM_TYPE = "__custom_type";
    private static final String STRING_VALUE = "value";
    private static final String STRING_TYPE = NBTTagString.class.getName();
    private static final Pattern numberPattern = Pattern
            .compile("^([-+]?(?:\\d+(?:\\.\\d+)?|\\.\\d+)(?:[eE][-+]?\\d+)?)([bBsSlLfFdD]?)$");
    private static final Pattern nonFinitePattern = Pattern.compile("^(?:NaN|[-+]?Infinity)[fFdD]$");

    public static String toJson(NBTTagCompound tag) {
        return toJson(toJsonObject(tag));
    }

    public static String toJson(JsonElement json) {
        return json.toString();
    }

    @SuppressWarnings("unchecked")
    public static JsonElement toJsonObject(NBTBase nbt) {
        if (nbt instanceof NBTTagCompound nbtTagCompound) {
            // NBTTagCompound
            final Map<String, NBTBase> tagMap = (Map<String, NBTBase>) nbtTagCompound.tagMap;
            final JsonObject root = new JsonObject();

            tagMap.entrySet().stream().sorted(Map.Entry.<String, NBTBase>comparingByKey())
                    .forEach(nbtEntry -> root.add(nbtEntry.getKey(), toJsonObject(nbtEntry.getValue())));

            return isReservedObject(root) ? wrapCompound(root) : root;
        } else if (nbt instanceof NBTTagByte) {
            // Number (byte)
            return new JsonPrimitive(Byte.toString(((NBTTagByte) nbt).func_150290_f()) + 'B');
        } else if (nbt instanceof NBTTagShort) {
            // Number (short)
            return new JsonPrimitive(Short.toString(((NBTTagShort) nbt).func_150289_e()) + 'S');
        } else if (nbt instanceof NBTTagInt) {
            // Number (int)
            return new JsonPrimitive(((NBTTagInt) nbt).func_150287_d());
        } else if (nbt instanceof NBTTagLong) {
            // Number (long)
            return new JsonPrimitive(Long.toString(((NBTTagLong) nbt).func_150291_c()) + 'L');
        } else if (nbt instanceof NBTTagFloat) {
            // Number (float)
            return new JsonPrimitive(Float.toString(((NBTTagFloat) nbt).func_150288_h()) + 'F');
        } else if (nbt instanceof NBTTagDouble) {
            // Number (double)
            return new JsonPrimitive(Double.toString(((NBTTagDouble) nbt).func_150286_g()) + 'D');
        } else if (nbt instanceof NBTBase.NBTPrimitive) {
            // Number
            return new JsonPrimitive(((NBTBase.NBTPrimitive) nbt).func_150286_g());
        } else if (nbt instanceof NBTTagString) {
            // String
            String value = ((NBTTagString) nbt).func_150285_a_();
            if (isAmbiguousString(value)) return wrapString(value);
            return new JsonPrimitive(value);
        } else if (nbt instanceof NBTTagList list) {
            // Tag List

            if (list.tagList.isEmpty()) {
                return createEmptyList(list);
            } else {
                JsonArray arr = new JsonArray();
                list.tagList.forEach(c -> arr.add(toJsonObject((NBTBase) c)));
                return arr;
            }

        } else if (nbt instanceof NBTTagIntArray list) {
            // Int Array

            if (list.func_150302_c().length == 0) {
                return createEmptyList(list);
            } else {
                JsonArray arr = new JsonArray();

                for (int i : list.func_150302_c()) {
                    arr.add(new JsonPrimitive(i));
                }

                return arr;
            }

        } else if (nbt instanceof NBTTagByteArray list) {
            // Byte Array

            if (list.func_150292_c().length == 0) {
                return createEmptyList(list);
            } else {
                JsonArray arr = new JsonArray();

                for (byte i : list.func_150292_c()) {
                    arr.add(new JsonPrimitive(Byte.toString(i) + 'B'));
                }

                return arr;
            }

        } else {
            throw new IllegalArgumentException("Unsupported NBT Tag: " + NBTBase.NBTTypes[nbt.getId()] + " - " + nbt);
        }
    }

    public static NBTBase toNbt(JsonElement jsonElement) {
        if (jsonElement instanceof JsonPrimitive jsonPrimitive) {
            // Number or String
            try {
                return parsePrimitive(jsonPrimitive);
            } catch (NumberFormatException e) {
                // Looks like a number but doesn't fit its type, so keep it as text
                return new NBTTagString(jsonPrimitive.getAsString());
            }
        } else if (jsonElement instanceof JsonArray jsonArray) {
            // NBTTagIntArray or NBTTagList
            final List<NBTBase> nbtList = new ArrayList<>();

            for (JsonElement element : jsonArray) {
                nbtList.add(toNbt(element));
            }

            if (nbtList.stream().allMatch(n -> n instanceof NBTTagInt)) {
                return new NBTTagIntArray(nbtList.stream().mapToInt(i -> ((NBTTagInt) i).func_150287_d()).toArray());
            } else if (nbtList.stream().allMatch(n -> n instanceof NBTTagByte)) {
                final byte[] abyte = new byte[nbtList.size()];

                for (int i = 0; i < nbtList.size(); i++) {
                    abyte[i] = ((NBTTagByte) nbtList.get(i)).func_150290_f();
                }

                return new NBTTagByteArray(abyte);
            } else {
                NBTTagList nbtTagList = new NBTTagList();
                nbtList.forEach(nbtTagList::appendTag);

                return nbtTagList;
            }
        } else if (jsonElement instanceof JsonObject jsonObject) {
            // NBTTagCompound
            final NBTBase custom = restoreEmptyList(jsonObject);

            return custom == null ? toCompound(jsonObject) : custom;
        }

        throw new IllegalArgumentException("Unhandled element " + jsonElement);
    }

    private static NBTBase parsePrimitive(JsonPrimitive jsonPrimitive) {
        final String jsonString = jsonPrimitive.getAsString();
        if (jsonPrimitive.isString() && nonFinitePattern.matcher(jsonString).matches()) {
            char suffix = jsonString.charAt(jsonString.length() - 1);
            String value = jsonString.substring(0, jsonString.length() - 1);
            if (value.startsWith("+")) value = value.substring(1);
            return suffix == 'f' || suffix == 'F' ? new NBTTagFloat(Float.parseFloat(value))
                    : new NBTTagDouble(Double.parseDouble(value));
        }
        final Matcher m = numberPattern.matcher(jsonString);
        if (!m.matches()) return new NBTTagString(jsonString);

        final String numberString = m.group(1);
        if (!m.group(2).isEmpty()) {
            switch (m.group(2).charAt(0)) {
                case 'b':
                case 'B':
                    return new NBTTagByte(Byte.parseByte(numberString));
                case 's':
                case 'S':
                    return new NBTTagShort(Short.parseShort(numberString));
                case 'l':
                case 'L':
                    return new NBTTagLong(Long.parseLong(numberString));
                case 'f':
                case 'F':
                    return new NBTTagFloat(Float.parseFloat(numberString));
                case 'd':
                case 'D':
                    return new NBTTagDouble(Double.parseDouble(numberString));
            }
        }

        // toJsonObject writes ints as bare JSON numbers and every other number with a suffix, so a quoted number
        // without one was a string tag.
        if (jsonPrimitive.isString()) return new NBTTagString(jsonString);

        if (numberString.indexOf('.') >= 0 || numberString.indexOf('e') >= 0 || numberString.indexOf('E') >= 0) {
            return new NBTTagDouble(Double.parseDouble(numberString));
        }
        return new NBTTagInt(Integer.parseInt(numberString));
    }

    private static boolean isAmbiguousString(String value) {
        Matcher matcher = numberPattern.matcher(value);
        return matcher.matches() && !matcher.group(2).isEmpty() || nonFinitePattern.matcher(value).matches();
    }

    // Keep strings that look like typed numbers distinct without changing legacy numeric JSON.
    private static JsonObject wrapString(String value) {
        JsonObject result = new JsonObject();
        result.add(CUSTOM_TYPE, new JsonPrimitive(STRING_TYPE));
        result.add(STRING_VALUE, new JsonPrimitive(value));
        return result;
    }

    private static JsonObject wrapCompound(JsonObject value) {
        JsonObject result = new JsonObject();
        result.add(CUSTOM_TYPE, new JsonPrimitive(NBTTagCompound.class.getName()));
        result.add(STRING_VALUE, value);
        return result;
    }

    private static String customType(JsonObject obj) {
        if (!obj.has(CUSTOM_TYPE) || !obj.get(CUSTOM_TYPE).isJsonPrimitive()) return null;
        JsonPrimitive type = obj.getAsJsonPrimitive(CUSTOM_TYPE);
        return type.isString() ? type.getAsString() : null;
    }

    private static boolean isReservedObject(JsonObject obj) {
        String type = customType(obj);
        if (type == null) return false;
        if (obj.entrySet().size() == 1) return isEmptyType(type);
        if (obj.entrySet().size() != 2 || !obj.has(STRING_VALUE)) return false;
        if (STRING_TYPE.equals(type)) {
            return obj.get(STRING_VALUE).isJsonPrimitive() && obj.getAsJsonPrimitive(STRING_VALUE).isString();
        }
        return NBTTagCompound.class.getName().equals(type) && obj.get(STRING_VALUE).isJsonObject();
    }

    private static boolean isEmptyType(String type) {
        return NBTTagList.class.getName().equals(type) || NBTTagByteArray.class.getName().equals(type)
                || NBTTagIntArray.class.getName().equals(type);
    }

    private static NBTTagCompound toCompound(JsonObject obj) {
        NBTTagCompound result = new NBTTagCompound();
        for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
            result.setTag(entry.getKey(), toNbt(entry.getValue()));
        }
        return result;
    }

    protected static JsonObject createEmptyList(Object obj) {
        String type = obj instanceof NBTTagList ? NBTTagList.class.getName()
                : obj instanceof NBTTagByteArray ? NBTTagByteArray.class.getName()
                        : obj instanceof NBTTagIntArray ? NBTTagIntArray.class.getName() : obj.getClass().getName();
        JsonObject empty = new JsonObject();
        empty.add(CUSTOM_TYPE, new JsonPrimitive(type));
        return empty;
    }

    // Accept only known NBT markers; JSON must never instantiate arbitrary classes by name.
    protected static NBTBase restoreEmptyList(JsonObject obj) {
        String type = customType(obj);
        if (type == null) return null;
        if (obj.entrySet().size() == 1) {
            if (NBTTagList.class.getName().equals(type)) return new NBTTagList();
            if (NBTTagByteArray.class.getName().equals(type)) return new NBTTagByteArray(new byte[0]);
            if (NBTTagIntArray.class.getName().equals(type)) return new NBTTagIntArray(new int[0]);
        } else if (obj.entrySet().size() == 2 && obj.has(STRING_VALUE)) {
            if (STRING_TYPE.equals(type) && obj.get(STRING_VALUE).isJsonPrimitive()
                    && obj.getAsJsonPrimitive(STRING_VALUE).isString()) {
                return new NBTTagString(obj.getAsJsonPrimitive(STRING_VALUE).getAsString());
            }
            if (NBTTagCompound.class.getName().equals(type) && obj.get(STRING_VALUE).isJsonObject()) {
                return toCompound(obj.getAsJsonObject(STRING_VALUE));
            }
        }
        return null;
    }
}
