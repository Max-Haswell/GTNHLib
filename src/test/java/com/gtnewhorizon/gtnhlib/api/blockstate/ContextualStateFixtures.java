package com.gtnewhorizon.gtnhlib.api.blockstate;

/** Builds {@link ContextualState}s for tests outside the blockstate API package. */
public final class ContextualStateFixtures {

    private ContextualStateFixtures() {}

    public static ContextualState create(BlockProperty<?>... properties) {
        PropertyDefinition.Builder builder = new PropertyDefinition.Builder("test:block");
        builder.add(properties);
        PropertyDefinition definition = builder.build();
        BlockState state = BlockState.createRegisteredState(null, 0, definition, definition.getSavedDefaults());
        return new ContextualState(state, definition.readContextualValues(state));
    }
}
