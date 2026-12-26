package com.gtnewhorizon.gtnhlib.concurrent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

class ThreadsafeCacheTest {

    @Test
    void capacityOneKeepsTheNewestEntry() {
        Map<Integer, Integer> calls = new HashMap<>();
        ThreadsafeCache<Integer, String> cache = new ThreadsafeCache<>(1, key -> {
            calls.merge((Integer) key, 1, Integer::sum);
            return key.toString();
        }, false);
        assertEquals("1", cache.get(1));
        assertEquals("1", cache.get(1));
        assertEquals(Integer.valueOf(1), calls.get(1));
        assertEquals("2", cache.get(2));
        assertEquals("1", cache.get(1));
        assertEquals(Integer.valueOf(2), calls.get(1));
    }

    @Test
    void hitsRefreshRecencyAndEvictOnlyTheLeastRecentEntry() {
        Map<Integer, Integer> calls = new HashMap<>();
        ThreadsafeCache<Integer, String> cache = new ThreadsafeCache<>(2, key -> {
            calls.merge((Integer) key, 1, Integer::sum);
            return key.toString();
        }, false);
        cache.get(1);
        cache.get(2);
        cache.get(1);
        cache.get(3);
        cache.get(1);
        assertEquals(Integer.valueOf(1), calls.get(1));
        cache.get(2);
        assertEquals(Integer.valueOf(2), calls.get(2));
    }

    @Test
    void clearDuringRetrievalDoesNotCacheStaleValue() {
        AtomicInteger calls = new AtomicInteger();
        AtomicReference<ThreadsafeCache<Integer, String>> ref = new AtomicReference<>();
        ThreadsafeCache<Integer, String> cache = new ThreadsafeCache<>(1, key -> {
            if (calls.incrementAndGet() == 1) ref.get().clear();
            return key.toString();
        }, false);
        ref.set(cache);
        assertEquals("1", cache.get(1));
        assertEquals("1", cache.get(1));
        assertEquals(2, calls.get());
    }

    @Test
    void nullResultsCanBeCachedWithoutEvictingOtherEntriesWhenDisabled() {
        Map<Integer, Integer> calls = new HashMap<>();
        ThreadsafeCache<Integer, String> cache = new ThreadsafeCache<>(1, key -> {
            calls.merge((Integer) key, 1, Integer::sum);
            return Integer.valueOf(1).equals(key) ? "one" : null;
        }, false);
        assertEquals("one", cache.get(1));
        assertNull(cache.get(2));
        assertNull(cache.get(2));
        assertEquals(Integer.valueOf(2), calls.get(2));
        assertEquals("one", cache.get(1));
        assertEquals(Integer.valueOf(1), calls.get(1));

        ThreadsafeCache<Integer, String> nulls = new ThreadsafeCache<>(1, key -> {
            calls.merge((Integer) key, 1, Integer::sum);
            return null;
        }, true);
        assertNull(nulls.get(3));
        assertNull(nulls.get(3));
        assertEquals(Integer.valueOf(1), calls.get(3));
        nulls.clear();
        assertNull(nulls.get(3));
        assertEquals(Integer.valueOf(2), calls.get(3));
    }
}
