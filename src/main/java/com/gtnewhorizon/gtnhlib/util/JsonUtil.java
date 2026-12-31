package com.gtnewhorizon.gtnhlib.util;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

public class JsonUtil {

    public static boolean loadBool(JsonObject in, String name, boolean defaul) {
        JsonElement element = in.get(name);
        if (element != null && element.isJsonPrimitive()) return element.getAsBoolean();

        return defaul;
    }

    public static float loadFloat(JsonObject in, String name) {
        return requiredPrimitive(in, name).getAsFloat();
    }

    public static int loadInt(JsonObject in, String name, int defaul) {
        JsonElement element = in.get(name);
        if (element != null && element.isJsonPrimitive()) return element.getAsInt();

        return defaul;
    }

    public static String loadStr(JsonObject in, String name) {
        return requiredPrimitive(in, name).getAsString();
    }

    public static String loadStr(JsonObject in, String name, String defaul) {
        JsonElement element = in.get(name);
        if (element != null && element.isJsonPrimitive()) return element.getAsString();

        return defaul;
    }

    private static JsonPrimitive requiredPrimitive(JsonObject in, String name) {
        JsonElement element = in.get(name);
        if (element == null || !element.isJsonPrimitive()) {
            throw new RuntimeException("Required field " + name + " not found in JsonObject " + in);
        }

        return (JsonPrimitive) element;
    }
}
