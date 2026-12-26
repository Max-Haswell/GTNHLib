package com.gtnewhorizon.gtnhlib.client.model.state;

import static com.gtnewhorizon.gtnhlib.client.model.unbaked.MissingModel.MISSING_MODEL;
import static com.gtnewhorizon.gtnhlib.core.GTNHLibCore.MODEL_LOGGER;

import java.util.Map;
import java.util.Objects;

import org.jetbrains.annotations.NotNull;

import com.google.gson.JsonParseException;
import com.gtnewhorizon.gtnhlib.GTNHLibConfig;
import com.gtnewhorizon.gtnhlib.blockstate.core.BlockState;
import com.gtnewhorizon.gtnhlib.client.model.JSONVariant;
import com.gtnewhorizon.gtnhlib.client.model.Weighted;
import com.gtnewhorizon.gtnhlib.client.model.unbaked.MonopartDough;
import com.gtnewhorizon.gtnhlib.client.model.unbaked.UnbakedModel;

import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMaps;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectList;
import lombok.Getter;

public class MonopartState implements StateModelMap {

    private final Object2ObjectMap<StateMatch, ObjectList<Weighted<JSONVariant>>> variants;

    MonopartState(Object2ObjectMap<StateMatch, ObjectList<Weighted<JSONVariant>>> variants) {
        this.variants = Object2ObjectMaps.unmodifiable(variants);
    }

    @Override
    public @NotNull UnbakedModel selectModel(BlockState state) {
        Map<String, String> properties = state.toMap();

        StateMatch selected = null;
        ObjectList<Weighted<JSONVariant>> selectedVariants = null;
        final var iter = Object2ObjectMaps.fastIterator(variants);
        while (iter.hasNext()) {
            final var e = iter.next();
            final var match = e.getKey();
            if (match.matches(properties) && (selected == null || match.specificity() > selected.specificity())) {
                selected = match;
                selectedVariants = e.getValue();
            }
        }

        if (selected != null) {
            if (GTNHLibConfig.enableModelDebugLogs) {
                MODEL_LOGGER.info("selectModel: state={} matched variant '{}'", state, selected.getVariantName());
            }
            return new MonopartDough(selectedVariants);
        }

        if (GTNHLibConfig.enableModelDebugLogs) {
            MODEL_LOGGER.info("selectModel: state={} matched no variants, returning MISSING_MODEL", state);
        }
        return MISSING_MODEL;
    }

    static class StateMatch {

        @Getter
        private final String variantName;
        private final Object2ObjectMap<String, String> states = new Object2ObjectOpenHashMap<>();

        public StateMatch(String s) {
            variantName = s;

            for (String c : s.split(",")) {
                c = c.trim();
                // "normal" is the vanilla key for a block with no properties. Some packs also include it alongside
                // explicit properties; in that case it adds no condition of its own.
                if (c.isEmpty() || "normal".equals(c)) continue;
                final int eqIndex = c.indexOf("=");

                if (eqIndex == -1) throw new JsonParseException(
                        "Model variant predicate is missing an equals; expected it to be of the format 'property name=property value': '"
                                + c
                                + "'!");

                states.put(c.substring(0, eqIndex).trim(), c.substring(eqIndex + 1).trim());
            }
        }

        int specificity() {
            return states.size();
        }

        boolean matches(Map<String, String> properties) {
            final var iter = Object2ObjectMaps.fastIterator(states);
            while (iter.hasNext()) {
                final var e = iter.next();
                if (!Objects.equals(properties.get(e.getKey()), e.getValue())) return false;
            }

            return true;
        }
    }
}
