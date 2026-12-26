package com.gtnewhorizon.gtnhlib.client.model.state;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;

import org.junit.jupiter.api.Test;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.gtnewhorizon.gtnhlib.blockstate.core.BlockStateImpl;
import com.gtnewhorizon.gtnhlib.client.model.unbaked.MonopartDough;

class MonopartStateTest {

    @Test
    void normalIsAcceptedAloneOrAlongsideProperties() {
        assertTrue(new MonopartState.StateMatch("normal").matches(Collections.emptyMap()));
        assertTrue(new MonopartState.StateMatch(" normal ").matches(Collections.emptyMap()));
        assertTrue(
                new MonopartState.StateMatch("normal, facing = north")
                        .matches(Collections.singletonMap("facing", "north")));
        assertFalse(
                new MonopartState.StateMatch("normal, facing = north")
                        .matches(Collections.singletonMap("facing", "south")));
        assertThrows(JsonParseException.class, () -> new MonopartState.StateMatch("invalid,facing=north"));
    }

    @Test
    void selectsMostSpecificVariantRegardlessOfOrder() {
        String json = "{\"variants\":{\"normal\":{\"model\":\"default\"},"
                + "\"facing=north\":{\"model\":\"north\"},\"facing=north,half=top\":{\"model\":\"north_top\"}}}";
        StateModelMap model = new GsonBuilder().registerTypeAdapter(StateModelMap.class, new StateDeserializer())
                .create().fromJson(json, StateModelMap.class);
        BlockStateImpl state = new BlockStateImpl();
        state.setPropertyValue("facing", "north");
        state.setPropertyValue("half", "top");
        assertEquals("north_top", modelName(model, state));
        state.setPropertyValue("half", "bottom");
        assertEquals("north", modelName(model, state));
        state.setPropertyValue("facing", "south");
        assertEquals("default", modelName(model, state));
    }

    private static String modelName(StateModelMap model, BlockStateImpl state) {
        return ((MonopartDough) assertInstanceOf(MonopartDough.class, model.selectModel(state))).variants().get(0)
                .thing().model().path();
    }
}
