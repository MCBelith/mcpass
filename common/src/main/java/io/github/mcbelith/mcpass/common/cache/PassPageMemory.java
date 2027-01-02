package io.github.mcbelith.mcpass.common.cache;

import java.util.HashMap;
import java.util.Map;

/**
 * Reference-counted, time-limited memory for editor item pages.
 *
 * <p>The item editor never loads every page of every pass into RAM. Instead it
 * loads only the page an operator opens and hands the loaded contents to this
 * store, which keeps that page in memory while at least one operator is viewing
 * it and for a configurable number of minutes after the last one leaves.</p>
 *
 * <p>The countdown to eviction only runs while a page has no viewers: opening a
 * page {@link #acquire(String, int) acquires} it (cancelling any pending
 * countdown), and changing page or closing the menu {@link #release(String,
 * int, long) releases} it (starting the countdown once the viewer count reaches
 * zero). If another operator opens the same page while it is counting down, the
 * countdown is cancelled and only restarts when that operator leaves too.</p>
 *
 * <p>Every method is synchronized, so the store is safe to touch from the async
 * database threads and the server/region threads alike.</p>
 */
public final class PassPageMemory {

    /**
     * One tracked page: its loaded contents, its live viewer count, and — once
     * unviewed — the moment it becomes eligible for eviction.
     */
    private static final class Entry {
        /** The loaded page contents (Base64), or null before it is loaded. */
        private String contents;
        /** Whether {@link #contents} has been populated. */
        private boolean loaded;
        /** Number of operators currently viewing this page. */
        private int viewers;
        /**
         * When this page may be evicted, in epoch millis. While it has viewers
         * it is held indefinitely ({@link Long#MAX_VALUE}).
         */
        private long evictAtMillis = Long.MAX_VALUE;
    }

    /**
     * Tracked pages keyed by {@code passId#page}.
     */
    private final Map<String, Entry> entries = new HashMap<>();

    /**
     * How long a page is kept after its last viewer leaves, in milliseconds.
     */
    private final long retentionMillis;

    /**
     * Creates the store.
     * @param retentionMillis How long an unviewed page is kept before eviction;
     *                        clamped to at least zero.
     */
    public PassPageMemory(long retentionMillis) {
        this.retentionMillis = Math.max(0, retentionMillis);
    }

    /**
     * Builds the map key for a pass page.
     * @param passId The pass id.
     * @param page The one-based page index.
     * @return The composite key.
     */
    private static String key(String passId, int page) {
        return passId + '#' + page;
    }

    /**
     * Marks a page as being viewed, cancelling any pending eviction countdown so
     * a returning viewer resets the timer. Creates the tracking entry if needed.
     * @param passId The pass id.
     * @param page The one-based page index.
     */
    public synchronized void acquire(String passId, int page) {
        Entry entry = entries.computeIfAbsent(key(passId, page), k -> new Entry());
        entry.viewers++;
        entry.evictAtMillis = Long.MAX_VALUE;
    }

    /**
     * Records a page's loaded contents so later opens reuse it instead of
     * re-reading the database.
     * @param passId The pass id.
     * @param page The one-based page index.
     * @param contents The loaded page contents (Base64), never null.
     */
    public synchronized void put(String passId, int page, String contents) {
        Entry entry = entries.computeIfAbsent(key(passId, page), k -> new Entry());
        entry.contents = contents;
        entry.loaded = true;
    }

    /**
     * Returns a page's cached contents, if it is currently in memory.
     * @param passId The pass id.
     * @param page The one-based page index.
     * @return The cached contents, or null when the page is not loaded.
     */
    public synchronized String get(String passId, int page) {
        Entry entry = entries.get(key(passId, page));
        return entry != null && entry.loaded ? entry.contents : null;
    }

    /**
     * Marks a viewer as having left a page. When the last viewer leaves, the
     * eviction countdown starts from {@code nowMillis}.
     * @param passId The pass id.
     * @param page The one-based page index.
     * @param nowMillis The current time in epoch millis.
     */
    public synchronized void release(String passId, int page, long nowMillis) {
        Entry entry = entries.get(key(passId, page));
        if (entry == null) {
            return;
        }
        if (entry.viewers > 0) {
            entry.viewers--;
        }
        if (entry.viewers == 0) {
            entry.evictAtMillis = nowMillis + retentionMillis;
        }
    }

    /**
     * Reports the milliseconds left before a page is evicted. A page with viewers
     * is held, so its full retention is reported; an unviewed page reports the
     * time remaining until eviction, never below zero.
     * @param passId The pass id.
     * @param page The one-based page index.
     * @param nowMillis The current time in epoch millis.
     * @return The remaining retention in milliseconds, or zero when untracked.
     */
    public synchronized long remainingMillis(String passId, int page, long nowMillis) {
        Entry entry = entries.get(key(passId, page));
        if (entry == null) {
            return 0;
        }
        if (entry.viewers > 0) {
            return retentionMillis;
        }
        return Math.max(0, entry.evictAtMillis - nowMillis);
    }

    /**
     * Reports how many operators are currently viewing a page.
     * @param passId The pass id.
     * @param page The one-based page index.
     * @return The live viewer count.
     */
    public synchronized int viewers(String passId, int page) {
        Entry entry = entries.get(key(passId, page));
        return entry == null ? 0 : entry.viewers;
    }

    /**
     * Changes a page in memory, when it is there, because it was stored without its editor.
     * @param passId The pass id.
     * @param page The one-based page.
     * @param contents The stored page.
     */
    public synchronized void refresh(String passId, int page, String contents) {
        if (entries.containsKey(key(passId, page))) {
            put(passId, page, contents);
        }
    }

    /**
     * Drops every page of a deleted pass.
     * @param passId The pass id.
     */
    public synchronized void forget(String passId) {
        entries.keySet().removeIf(key -> key.substring(0, key.lastIndexOf('#')).equals(passId));
    }

    /**
     * Drops every unviewed page whose countdown has elapsed. Meant to be run
     * periodically by a background ticker.
     * @param nowMillis The current time in epoch millis.
     * @return The number of pages evicted.
     */
    public synchronized int evictExpired(long nowMillis) {
        int before = entries.size();
        entries.values().removeIf(entry -> entry.viewers == 0 && nowMillis >= entry.evictAtMillis);
        return before - entries.size();
    }

    /**
     * Reports how many pages are currently tracked.
     * @return The tracked page count.
     */
    public synchronized int size() {
        return entries.size();
    }

    /**
     * Gets the configured retention window.
     * @return The retention in milliseconds.
     */
    public long retentionMillis() {
        return retentionMillis;
    }
}
