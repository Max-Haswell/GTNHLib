package com.gtnewhorizon.gtnhlib.client.model.loading;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.gtnewhorizon.gtnhlib.client.model.unbaked.JSONModel;

public interface ModelResourcePack {

    /// Returns a list of the texture names referenced by models in this resource pack.
    RPInfo nhlib$gatherModelInfo(Function<Reader, JSONModel> jsonParser);

    default List<String> nhlib$getReferencedTextures(Stream<? extends InputStream> files,
            Function<Reader, JSONModel> jsonParser) {
        return files.flatMap(is -> {
            try (Reader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
                final var model = jsonParser.apply(reader);
                return model.getTextures().values().stream().filter(v -> {
                    // Ignore texture variables
                    return !v.startsWith("#");
                });
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }).collect(Collectors.toList());
    }
}
