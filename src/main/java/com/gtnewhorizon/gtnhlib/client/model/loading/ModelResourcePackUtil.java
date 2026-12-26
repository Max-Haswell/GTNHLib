package com.gtnewhorizon.gtnhlib.client.model.loading;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

import org.jetbrains.annotations.Nullable;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public final class ModelResourcePackUtil {

    public static final int MIN_MODEL_PACK_FORMAT = 4;
    public static final String METADATA_FILE = "pack.mcmeta";

    private ModelResourcePackUtil() {}

    public static boolean isModelResource(String path) {
        String[] parts = resourceParts(path);
        return parts != null && ("models".equals(parts[2]) || "blockstates".equals(parts[2]));
    }

    @Nullable
    public static String getModeledBlock(String path) {
        String[] parts = resourceParts(path);
        if (parts == null || !"blockstates".equals(parts[2])) return null;
        return parts[1] + ":" + parts[3].substring(0, parts[3].length() - ".json".length());
    }

    public static int readPackFormat(@Nullable InputStream stream) {
        if (stream == null) return 1;
        try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            JsonElement root = new JsonParser().parse(reader);
            if (root == null || !root.isJsonObject()) return 1;
            JsonObject pack = root.getAsJsonObject().getAsJsonObject("pack");
            if (pack == null || !pack.has("pack_format") || pack.get("pack_format").isJsonNull()) return 1;
            return pack.get("pack_format").getAsInt();
        } catch (IOException | RuntimeException e) {
            return 1;
        }
    }

    @Nullable
    private static String[] resourceParts(String path) {
        if (path == null || !path.endsWith(".json")) return null;
        String[] parts = path.split("/", 4);
        if (parts.length != 4 || !"assets".equals(parts[0]) || parts[1].isEmpty()
                || parts[3].length() <= ".json".length()) return null;
        return parts;
    }
}
