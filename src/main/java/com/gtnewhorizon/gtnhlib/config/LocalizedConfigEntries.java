package com.gtnewhorizon.gtnhlib.config;

import net.minecraft.client.resources.I18n;

import cpw.mods.fml.client.config.GuiConfig;
import cpw.mods.fml.client.config.GuiConfigEntries;
import cpw.mods.fml.client.config.GuiUtils;
import cpw.mods.fml.client.config.IConfigElement;

/** Forge's default entries display raw boolean and enum values. Keep the values but localize their button labels. */
public final class LocalizedConfigEntries {

    private LocalizedConfigEntries() {}

    static String booleanValueKey(boolean value) {
        return "gtnhlib.config.value." + value;
    }

    static String cycleValueKey(String languageKey, String value) {
        return languageKey + ".value." + value;
    }

    private static String translate(String key, String fallback) {
        String translated = I18n.format(key);
        return key.equals(translated) ? fallback : translated;
    }

    public static class BooleanEntry extends GuiConfigEntries.ButtonEntry {

        private final boolean beforeValue;
        private boolean currentValue;

        public BooleanEntry(GuiConfig screen, GuiConfigEntries list, IConfigElement<?> element) {
            super(screen, list, element);
            beforeValue = Boolean.parseBoolean(String.valueOf(element.get()));
            currentValue = beforeValue;
            btnValue.enabled = enabled();
            updateValueButtonText();
        }

        @Override
        public void updateValueButtonText() {
            btnValue.displayString = translate(booleanValueKey(currentValue), String.valueOf(currentValue));
            btnValue.packedFGColour = GuiUtils.getColorCode(currentValue ? '2' : '4', true);
        }

        @Override
        public void valueButtonPressed(int slotIndex) {
            if (enabled()) currentValue = !currentValue;
        }

        @Override
        public boolean isDefault() {
            return currentValue == Boolean.parseBoolean(String.valueOf(configElement.getDefault()));
        }

        @Override
        public void setToDefault() {
            if (enabled()) {
                currentValue = Boolean.parseBoolean(String.valueOf(configElement.getDefault()));
                updateValueButtonText();
            }
        }

        @Override
        public boolean isChanged() {
            return currentValue != beforeValue;
        }

        @Override
        public void undoChanges() {
            if (enabled()) {
                currentValue = beforeValue;
                updateValueButtonText();
            }
        }

        @SuppressWarnings("unchecked")
        @Override
        public boolean saveConfigElement() {
            if (enabled() && isChanged()) {
                configElement.set(currentValue);
                return configElement.requiresMcRestart();
            }
            return false;
        }

        @Override
        public Boolean getCurrentValue() {
            return currentValue;
        }

        @Override
        public Boolean[] getCurrentValues() {
            return new Boolean[] { currentValue };
        }
    }

    public static class CycleEntry extends GuiConfigEntries.ButtonEntry {

        private final String[] values;
        private final int beforeIndex;
        private final int defaultIndex;
        private int currentIndex;

        public CycleEntry(GuiConfig screen, GuiConfigEntries list, IConfigElement<?> element) {
            super(screen, list, element);
            String[] validValues = element.getValidValues();
            values = validValues == null || validValues.length == 0 ? new String[] { String.valueOf(element.get()) }
                    : validValues;
            beforeIndex = indexOf(element.get());
            defaultIndex = indexOf(element.getDefault());
            currentIndex = beforeIndex;
            btnValue.enabled = enabled();
            updateValueButtonText();
        }

        private int indexOf(Object value) {
            if (value != null) {
                for (int i = 0; i < values.length; i++) {
                    if (values[i].equalsIgnoreCase(value.toString())) return i;
                }
            }
            return 0;
        }

        @Override
        public void updateValueButtonText() {
            String value = values[currentIndex];
            btnValue.displayString = translate(cycleValueKey(configElement.getLanguageKey(), value), value);
        }

        @Override
        public void valueButtonPressed(int slotIndex) {
            if (enabled()) {
                currentIndex = (currentIndex + 1) % values.length;
                updateValueButtonText();
            }
        }

        @Override
        public boolean isDefault() {
            return currentIndex == defaultIndex;
        }

        @Override
        public void setToDefault() {
            if (enabled()) {
                currentIndex = defaultIndex;
                updateValueButtonText();
            }
        }

        @Override
        public boolean isChanged() {
            return currentIndex != beforeIndex;
        }

        @Override
        public void undoChanges() {
            if (enabled()) {
                currentIndex = beforeIndex;
                updateValueButtonText();
            }
        }

        @SuppressWarnings("unchecked")
        @Override
        public boolean saveConfigElement() {
            if (enabled() && isChanged()) {
                configElement.set(values[currentIndex]);
                return configElement.requiresMcRestart();
            }
            return false;
        }

        @Override
        public String getCurrentValue() {
            return values[currentIndex];
        }

        @Override
        public String[] getCurrentValues() {
            return new String[] { values[currentIndex] };
        }
    }
}
