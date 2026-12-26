package com.gtnewhorizon.gtnhlib.concurrent;

import java.util.Objects;
import java.util.concurrent.locks.StampedLock;

import it.unimi.dsi.fastutil.Function;
import it.unimi.dsi.fastutil.objects.Object2ReferenceLinkedOpenHashMap;

/**
 * Bounded, thread-safe least-recently-used cache borrowed from ModernFix, because 7.10 can't embed models in blocks
 * easily.
 */
public class ThreadsafeCache<K, V> {

    private final int size;
    private final Object2ReferenceLinkedOpenHashMap<K, V> cache = new Object2ReferenceLinkedOpenHashMap<>();
    private final StampedLock lock = new StampedLock();
    private final Function<K, V> modelRetriever;
    private final boolean allowNulls;
    private long generation;

    public ThreadsafeCache(int size, Function<K, V> modelRetriever, boolean allowNulls) {
        if (size < 1) throw new IllegalArgumentException("Cache size must be positive");
        this.size = size;
        this.modelRetriever = modelRetriever;
        this.allowNulls = allowNulls;
    }

    public void clear() {
        long stamp = lock.writeLock();
        try {
            cache.clear();
            generation++;
        } finally {
            lock.unlock(stamp);
        }
    }

    private V cacheModel(K state) {
        long stamp = lock.readLock();
        long currentGeneration = generation;
        lock.unlock(stamp);
        V model = modelRetriever.apply(state);
        stamp = lock.writeLock();
        try {
            // Another caller may have filled this entry while the retriever was running.
            if (cache.containsKey(state)) return cache.getAndMoveToFirst(state);
            if (currentGeneration == generation && (model != null || allowNulls)) {
                cache.putAndMoveToFirst(state, model);
                if (cache.size() > size) cache.removeLast();
            }
            return model;
        } finally {
            lock.unlock(stamp);
        }
    }

    public V get(K key) {
        long stamp = lock.readLock();
        boolean hit = false;
        V model = null;
        try {
            if (cache.containsKey(key)) {
                model = cache.get(key);
                if (model != null || allowNulls) {
                    hit = true;
                    if (Objects.equals(cache.firstKey(), key)) return model;
                }
            }
        } finally {
            lock.unlock(stamp);
        }

        if (hit) {
            stamp = lock.writeLock();
            try {
                if (cache.containsKey(key)) return cache.getAndMoveToFirst(key);
            } finally {
                lock.unlock(stamp);
            }
        }
        return cacheModel(key);
    }
}
