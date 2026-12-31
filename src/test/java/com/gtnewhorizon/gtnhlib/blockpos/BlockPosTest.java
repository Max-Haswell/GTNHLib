package com.gtnewhorizon.gtnhlib.blockpos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;

class BlockPosTest {

    private static int count(Iterable<BlockPos> box) {
        int count = 0;
        for (BlockPos ignored : box) {
            count++;
        }
        return count;
    }

    @Test
    void iteratesEveryPositionInTheBoxInclusively() {
        assertEquals(2 * 3 * 4, count(BlockPos.getAllInBox(0, 0, 0, 1, 2, 3)));
        assertEquals(1, count(BlockPos.getAllInBox(5, 5, 5, 5, 5, 5)));
    }

    @Test
    void invertedBoxIsEmptyInsteadOfNeverEnding() {
        assertFalse(BlockPos.getAllInBox(1, 0, 0, 0, 0, 0).iterator().hasNext());
        assertEquals(0, count(BlockPos.getAllInBox(0, 1, 0, 0, 0, 0)));
        assertEquals(0, count(BlockPos.getAllInBox(0, 0, 1, 0, 0, 0)));
    }

    @Test
    void cornerOverloadAcceptsSwappedCorners() {
        assertEquals(2 * 3 * 4, count(BlockPos.getAllInBox(new BlockPos(1, 2, 3), new BlockPos(0, 0, 0))));
    }
}
