package ru.givler.caveabyss.client;

import java.util.*;
import java.util.function.LongPredicate;

/** Keeps packet order until the real client chunk exists; never applies to an EmptyChunk. */
public final class DeferredChunkUpdates {
    private Object world;
    private final Map<Long, Deque<Runnable>> pending = new LinkedHashMap<>();

    public void submit(Object currentWorld, long chunk, Runnable update) {
        useWorld(currentWorld);
        pending.computeIfAbsent(chunk, key -> new ArrayDeque<>()).addLast(update);
    }

    // Run callbacks outside the map iterator. A callback may unload a chunk.
    public int drain(Object currentWorld, LongPredicate ready, int limit, long budgetNanos) {
        useWorld(currentWorld);
        if (pending.isEmpty()) return 0;
        long start = System.nanoTime();
        int count = 0;
        for (Long key : new ArrayList<>(pending.keySet())) {
            if (world != currentWorld || count >= limit || System.nanoTime() - start >= budgetNanos) break;
            if (!ready.test(key)) continue;
            Deque<Runnable> updates = pending.get(key);
            while (updates != null && pending.get(key) == updates) {
                Runnable update = updates.removeFirst();
                if (updates.isEmpty()) pending.remove(key);
                update.run();
                count++;
                if (count >= limit || System.nanoTime() - start >= budgetNanos) return count;
            }
        }
        return count;
    }

    public void unload(long chunk) { pending.remove(chunk); }
    private void useWorld(Object currentWorld) {
        if (world == currentWorld) return;
        pending.clear();
        world = currentWorld;
    }
}
