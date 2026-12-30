package com.gtnewhorizon.gtnhlib.client.model.state;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.gtnewhorizon.gtnhlib.api.blockstate.ContextualState;
import com.gtnewhorizon.gtnhlib.api.blockstate.ContextualStateFixtures;
import com.gtnewhorizon.gtnhlib.api.blockstate.SavedProperty;
import com.gtnewhorizon.gtnhlib.client.model.unbaked.MonopartDough;

class MonopartStateTest {

    private static final SavedProperty<Facing> FACING = SavedProperty.ofEnum("facing", Facing.NORTH);
    private static final SavedProperty<Half> HALF = SavedProperty.ofEnum("half", Half.BOTTOM);

    @Test
    void normalIsAcceptedAloneOrAlongsideProperties() {
        ContextualState north = state(Facing.NORTH, Half.BOTTOM);
        ContextualState south = state(Facing.SOUTH, Half.BOTTOM);
        assertTrue(new MonopartState.StateMatch("normal").matches(ContextualStateFixtures.create()));
        assertTrue(new MonopartState.StateMatch("normal").matches(north));
        assertTrue(new MonopartState.StateMatch(" normal ").matches(north));
        assertTrue(new MonopartState.StateMatch("normal, facing = north").matches(north));
        assertFalse(new MonopartState.StateMatch("normal, facing = north").matches(south));
        assertThrows(JsonParseException.class, () -> new MonopartState.StateMatch("invalid,facing=north"));
    }

    @Test
    void selectsMostSpecificVariantRegardlessOfOrder() {
        String json = "{\"variants\":{\"normal\":{\"model\":\"default\"},"
                + "\"facing=north\":{\"model\":\"north\"},\"facing=north,half=top\":{\"model\":\"north_top\"}}}";
        StateModelMap model = new GsonBuilder().registerTypeAdapter(StateModelMap.class, new StateDeserializer())
                .create().fromJson(json, StateModelMap.class);
        assertEquals("north_top", modelName(model, state(Facing.NORTH, Half.TOP)));
        assertEquals("north", modelName(model, state(Facing.NORTH, Half.BOTTOM)));
        assertEquals("default", modelName(model, state(Facing.SOUTH, Half.TOP)));
    }

    @Test
    void rejectsEmptyAndUnselectableVariantLists() {
        assertThrows(JsonParseException.class, () -> parseVariants("[]"));
        assertThrows(JsonParseException.class, () -> parseVariants("[{\"model\":\"a\",\"weight\":-1}]"));
        assertThrows(JsonParseException.class, () -> parseVariants("[{\"model\":\"a\",\"weight\":0}]"));
        assertThrows(JsonParseException.class,
                () -> parseVariants("[{\"model\":\"a\",\"weight\":0},{\"model\":\"b\",\"weight\":0}]"));
    }

    @Test
    void allowsDisabledVariantsAlongsidePositiveVariants() {
        StateModelMap model = parseVariants("[{\"model\":\"disabled\",\"weight\":0},{\"model\":\"enabled\"}]");
        MonopartDough dough = (MonopartDough) model.selectModel(ContextualStateFixtures.create());
        assertEquals(2, dough.variants().size());
        assertEquals(0, dough.variants().get(0).weight());
        assertEquals(1, dough.variants().get(1).weight());
    }

    private static ContextualState state(Facing facing, Half half) {
        // not ContextualState.with(...): that interns the state through BlockStates, which needs a running game
        return ContextualStateFixtures.createWithSavedValues(new Object[] { facing, half }, FACING, HALF);
    }

    private static StateModelMap parseVariants(String variants) {
        String json = "{\"variants\":{\"normal\":" + variants + "}}";
        return new GsonBuilder().registerTypeAdapter(StateModelMap.class, new StateDeserializer()).create()
                .fromJson(json, StateModelMap.class);
    }

    private static String modelName(StateModelMap model, ContextualState state) {
        return ((MonopartDough) assertInstanceOf(MonopartDough.class, model.selectModel(state))).variants().get(0)
                .thing().model().path();
    }

    private enum Facing {
        NORTH,
        SOUTH
    }

    private enum Half {
        TOP,
        BOTTOM
    }
}
