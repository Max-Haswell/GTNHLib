package com.gtnewhorizon.gtnhlib.util.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.oredict.OreDictionary;

import org.junit.jupiter.api.Test;

class ItemStackMapTest {

    private static final Item ITEM = new Item() {};

    private static NBTTagCompound tag(String value) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("value", value);
        return tag;
    }

    private static ItemStack stack(int damage, NBTTagCompound tag) {
        return ItemStackMap.newItemStack(ITEM, 1, damage, tag);
    }

    @Test
    void exactEntryShadowsWildcardAll() {
        ItemStackMap<String> map = new ItemStackMap<>(true);
        map.put(stack(5, tag("a")), "exact");
        map.put(ItemStackMap.wildcard(ITEM, true), "wild");

        assertEquals("exact", map.get(stack(5, tag("a"))));
        assertEquals("wild", map.get(stack(5, tag("b"))));
        assertEquals("wild", map.get(stack(6, tag("a"))));
    }

    @Test
    void exactEntryShadowsWildcardTag() {
        ItemStackMap<String> map = new ItemStackMap<>(true);
        map.put(stack(5, tag("a")), "exact");
        // Wildcard NBT with a specific damage value
        map.put(stack(5, ItemStackMap.WILDCARD_TAG), "damage-wild");

        assertEquals("exact", map.get(stack(5, tag("a"))));
        assertEquals("damage-wild", map.get(stack(5, tag("b"))));
        assertNull(map.get(stack(6, tag("a"))));
    }

    @Test
    void exactEntryShadowsWildcardMeta() {
        ItemStackMap<String> map = new ItemStackMap<>(true);
        map.put(stack(5, tag("a")), "exact");
        // Wildcard damage with a specific tag
        map.put(stack(OreDictionary.WILDCARD_VALUE, tag("a")), "tag-wild");

        assertEquals("exact", map.get(stack(5, tag("a"))));
        assertEquals("tag-wild", map.get(stack(6, tag("a"))));
        assertNull(map.get(stack(5, tag("b"))));
    }

    @Test
    void removingExactEntryFallsBackToWildcard() {
        ItemStackMap<String> map = new ItemStackMap<>(true);
        ItemStack exact = stack(5, tag("a"));
        map.put(exact, "exact");
        map.put(ItemStackMap.wildcard(ITEM, true), "wild");

        assertEquals("exact", map.remove(exact));
        assertEquals("wild", map.get(stack(5, tag("a"))));
    }

    @Test
    void nbtInsensitiveMapMatchesByDamageOnly() {
        ItemStackMap<String> map = new ItemStackMap<>(false);
        map.put(stack(5, tag("a")), "by-damage");

        assertEquals("by-damage", map.get(stack(5, tag("b"))));
        assertEquals("by-damage", map.get(stack(5, null)));
        assertNull(map.get(stack(6, tag("a"))));
    }
}
