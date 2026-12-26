package com.gtnewhorizon.gtnhlib.mixins.early.models;

import static com.gtnewhorizon.gtnhlib.core.GTNHLibCore.MODEL_LOGGER;

import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import net.minecraft.client.resources.AbstractResourcePack;
import net.minecraft.client.resources.FileResourcePack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import com.gtnewhorizon.gtnhlib.GTNHLibConfig;
import com.gtnewhorizon.gtnhlib.client.model.loading.ModelResourcePack;
import com.gtnewhorizon.gtnhlib.client.model.loading.ModelResourcePackUtil;
import com.gtnewhorizon.gtnhlib.client.model.loading.RPInfo;
import com.gtnewhorizon.gtnhlib.client.model.unbaked.JSONModel;
import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

import it.unimi.dsi.fastutil.objects.ObjectLists;

@SuppressWarnings("UnusedMixin")
@Mixin(FileResourcePack.class)
public abstract class MixinFileResourcePack extends AbstractResourcePack implements ModelResourcePack {

    @Shadow
    protected abstract ZipFile getResourcePackZipFile() throws IOException;

    public MixinFileResourcePack(File file) {
        super(file);
    }

    @Override
    public RPInfo nhlib$gatherModelInfo(Function<Reader, JSONModel> jsonParser) {
        if (nhlib$getPackFormat() < ModelResourcePackUtil.MIN_MODEL_PACK_FORMAT) {
            return new RPInfo(ObjectLists.emptyList(), ObjectLists.emptyList());
        }
        List<String> textures;
        final var models = new ArrayList<String>();

        try {
            var zip = getResourcePackZipFile();
            var jsons = zip.stream().filter(ze -> {
                final var name = ze.getName();
                if (ze.isDirectory() || !ModelResourcePackUtil.isModelResource(name)) return false;
                String block = ModelResourcePackUtil.getModeledBlock(name);
                if (block != null) {
                    models.add(block);
                    return false;
                }
                return true;
            }).map(ze -> {
                try {
                    return zip.getInputStream(ze);
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            });

            textures = nhlib$getReferencedTextures(jsons, jsonParser);
        } catch (Exception e) {

            MODEL_LOGGER.warn("Failed to walk resource pack {}", this);
            MODEL_LOGGER.warn(e);
            textures = ObjectLists.emptyList();
        }

        return new RPInfo(textures, models);
    }

    @Unique
    private int nhlib$packFormat = -1;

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

    /// Block old resourcepacks from loading blockstates or models.
    /// @return True if the resource SHOULDN'T load, false if it SHOULD.
    @Definition(id = "zipentry", local = @Local(type = ZipEntry.class))
    @Expression("zipentry == null")
    @ModifyExpressionValue(method = "getInputStreamByName", at = @At(value = "MIXINEXTRAS:EXPRESSION"))
    private boolean nhlib$blockOldModels(boolean original, @Local(argsOnly = true) String resource) {
        // Return the default for the metadata, or getting it below will infinitely recurse.
        if (original || ModelResourcePackUtil.METADATA_FILE.equals(resource)) return original;
        if (!ModelResourcePackUtil.isModelResource(resource)) return false;

        int format = nhlib$getPackFormat();
        if (format < ModelResourcePackUtil.MIN_MODEL_PACK_FORMAT) {
            if (GTNHLibConfig.enableModelDebugLogs) {
                MODEL_LOGGER.warn(
                        "Rejecting valid model at {} because its pack.mcmeta format is too old (is {}, must be >={})",
                        resource,
                        format,
                        ModelResourcePackUtil.MIN_MODEL_PACK_FORMAT);
            }
            return true;
        }
        return false;
    }
}
