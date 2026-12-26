package com.gtnewhorizon.gtnhlib.mixins.early.models;

import static com.gtnewhorizon.gtnhlib.core.GTNHLibCore.MODEL_LOGGER;
import static java.nio.file.Files.walk;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.FileVisitOption;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import net.minecraft.client.resources.AbstractResourcePack;
import net.minecraft.client.resources.FolderResourcePack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import com.gtnewhorizon.gtnhlib.client.model.loading.ModelResourcePack;
import com.gtnewhorizon.gtnhlib.client.model.loading.ModelResourcePackUtil;
import com.gtnewhorizon.gtnhlib.client.model.loading.RPInfo;
import com.gtnewhorizon.gtnhlib.client.model.unbaked.JSONModel;

import it.unimi.dsi.fastutil.objects.ObjectLists;

@SuppressWarnings("UnusedMixin")
@Mixin(FolderResourcePack.class)
public abstract class MixinFolderResourcePack extends AbstractResourcePack implements ModelResourcePack {

    public MixinFolderResourcePack(File folder) {
        super(folder);
    }

    @Unique
    private int nhlib$packFormat = -1;

    @Override
    public RPInfo nhlib$gatherModelInfo(Function<Reader, JSONModel> jsonParser) {
        if (nhlib$getPackFormat() < ModelResourcePackUtil.MIN_MODEL_PACK_FORMAT) {
            return new RPInfo(ObjectLists.emptyList(), ObjectLists.emptyList());
        }
        List<String> textures;
        final var models = new ArrayList<String>();

        try (var files = walk(resourcePackFile.toPath(), FileVisitOption.FOLLOW_LINKS)) {
            // This does two things while walking the files:
            // 1) Enumerate blockstate files and store their names
            // 2) Collect InputStreams from the model files, and pass those on for further analysis
            final var jsons = files.filter(path -> {
                // Get the relative path
                final var relPath = resourcePackFile.toPath().relativize(path).toString()
                        .replace(File.separatorChar, '/');
                if (!path.toFile().isFile() || !ModelResourcePackUtil.isModelResource(relPath)) return false;

                String block = ModelResourcePackUtil.getModeledBlock(relPath);
                if (block != null) {
                    models.add(block);
                    return false;
                }
                return true;
            }).map(p -> {
                try {
                    return new FileInputStream(p.toFile());
                } catch (FileNotFoundException e) {
                    throw new RuntimeException(e);
                }
            });

            // This is the "further analysis". We read the files and scrape them for textures to load.
            textures = nhlib$getReferencedTextures(jsons, jsonParser);
        } catch (Exception e) {
            MODEL_LOGGER.warn("Failed to walk resource pack {}", this);
            MODEL_LOGGER.warn(e);
            textures = ObjectLists.emptyList();
        }

        return new RPInfo(textures, models);
    }

    @Unique
    private int nhlib$getPackFormat() {
        if (nhlib$packFormat == -1) {
            try {
                nhlib$packFormat = ModelResourcePackUtil
                        .readPackFormat(getInputStreamByName(ModelResourcePackUtil.METADATA_FILE));
            } catch (IOException e) {
                nhlib$packFormat = 1;
            }
        }
        return nhlib$packFormat;
    }
}
