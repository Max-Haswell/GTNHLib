package com.gtnewhorizon.gtnhlib.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;

import org.junit.jupiter.api.Test;

import com.gtnewhorizon.gtnhlib.util.data.ItemId;

class ItemIdTest {

    @Test
    void writesTheItemTagInsteadOfCopyingTheDestination() {
        Item item = new Item() {};
        NBTTagCompound itemTag = new NBTTagCompound();
        itemTag.setString("value", "original");
        NBTTagCompound nested = new NBTTagCompound();
        nested.setInteger("count", 7);
        itemTag.setTag("nested", nested);
        ItemId id = ItemId.create(item, 3, itemTag);
        itemTag.setString("value", "changed outside");

        NBTTagCompound destination = new NBTTagCompound();
        destination.setString("other", "keep");
        assertSame(destination, id.write(destination));
        assertEquals(Item.getIdFromItem(item), destination.getInteger("id"));
        assertEquals(3, destination.getInteger("Damage"));
        assertEquals("keep", destination.getString("other"));
        NBTTagCompound written = destination.getCompoundTag("tag");
        assertEquals("original", written.getString("value"));
        assertFalse(written.hasKey("id"));
        assertFalse(written.hasKey("Damage"));
        assertFalse(written.hasKey("other"));
        assertNotSame(id.getTag(), written);
        assertEquals(7, written.getCompoundTag("nested").getInteger("count"));
        assertEquals("original", ItemId.create(destination).getTag().getString("value"));

        written.getCompoundTag("nested").setInteger("count", 9);
        assertEquals(7, id.getTag().getCompoundTag("nested").getInteger("count"));
    }

    @Test
    void writesEmptyTagAndDoesNotNestTheDestinationInItself() {
        Item item = new Item() {};
        NBTTagCompound empty = new NBTTagCompound();
        NBTTagCompound output = new ItemId(item, 0, empty).write(new NBTTagCompound());
        assertEquals(0, output.getCompoundTag("tag").func_150296_c().size());

        NBTTagCompound aliased = new NBTTagCompound();
        aliased.setString("value", "own");
        new ItemId(item, 0, aliased).write(aliased);
        assertEquals("own", aliased.getCompoundTag("tag").getString("value"));
        assertFalse(aliased.getCompoundTag("tag").hasKey("tag"));
    }
}
