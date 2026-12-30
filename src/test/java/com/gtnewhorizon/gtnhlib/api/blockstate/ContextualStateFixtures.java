package com.gtnewhorizon.gtnhlib.api.blockstate;

/** Builds {@link ContextualState}s for tests outside the blockstate API package. */
public final class ContextualStateFixtures {

    private ContextualStateFixtures() {}

    public static ContextualState create(BlockProperty<?>... properties) {
        return createWithSavedValues(null, properties);
    }

    /**
     * Creates a state whose saved properties, in the order they are added, have the given values. A null array uses
     * the defaults. Building the state directly avoids {@code BlockStates}, whose registries need a running game.
     */
    public static ContextualState createWithSavedValues(Object[] savedValues, BlockProperty<?>... properties) {
        PropertyDefinition.Builder builder = new PropertyDefinition.Builder("test:block");
        builder.add(properties);
        PropertyDefinition definition = builder.build();
        BlockState state = BlockState.createRegisteredState(
                null,
                0,
                definition,
                savedValues == null ? definition.getSavedDefaults() : savedValues);
        return new ContextualState(state, definition.readContextualValues(state));
    }
}
