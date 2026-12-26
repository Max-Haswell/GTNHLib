package com.gtnewhorizon.gtnhlib.inventory;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.Collections;

import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryCraftResult;
import net.minecraft.inventory.Slot;
import net.minecraft.inventory.SlotCrafting;

import org.junit.jupiter.api.Test;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;

class PlayerInventoryScannerTest {

    private static Slot slot(IInventory inventory, int index) {
        return new Slot(inventory, index, 0, 0);
    }

    @Test
    void scansCraftingInventoriesOnceWithoutTheContainerPlayerField() {
        IInventory player = mock(IInventory.class);
        IInventory crafting = mock(IInventory.class);
        when(crafting.getSizeInventory()).thenReturn(2);
        Long2IntOpenHashMap out = new Long2IntOpenHashMap();

        PlayerInventoryScanner.scanContainerInventories(
                Arrays.asList(slot(player, 0), slot(crafting, 0), slot(crafting, 1)),
                player,
                out);

        verifyNoInteractions(player);
        verify(crafting, times(1)).getSizeInventory();
        verify(crafting, times(1)).getStackInSlot(0);
        verify(crafting, times(1)).getStackInSlot(1);
    }

    @Test
    void skipsCraftingResultAndNullSlots() {
        IInventory player = mock(IInventory.class);
        InventoryCraftResult result = mock(InventoryCraftResult.class);
        SlotCrafting craftingSlot = mock(SlotCrafting.class);
        Long2IntOpenHashMap out = new Long2IntOpenHashMap();

        PlayerInventoryScanner.scanContainerInventories(
                Arrays.asList(null, slot(player, 0), slot(result, 0), craftingSlot),
                player,
                out);
        PlayerInventoryScanner.scanContainerInventories(Collections.emptyList(), player, out);

        assertTrue(out.isEmpty());
        verify(player, never()).getSizeInventory();
        verifyNoInteractions(result, craftingSlot);
    }
}
