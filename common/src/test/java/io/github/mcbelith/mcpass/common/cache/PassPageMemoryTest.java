package io.github.mcbelith.mcpass.common.cache;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Tests the reference-counted, time-limited retention rules of
 * {@link PassPageMemory}: only viewed pages are held, the countdown starts when
 * the last viewer leaves, a returning viewer resets it, and expired pages are
 * evicted.
 */
class PassPageMemoryTest {

    private static final long TTL = 5 * 60_000L; // five minutes

    @Test
    @DisplayName("a viewed page is held and its contents are cached")
    void viewedPageIsHeld() {
        PassPageMemory memory = new PassPageMemory(TTL);
        memory.acquire("vip", 1);
        memory.put("vip", 1, "contents-1");

        assertEquals("contents-1", memory.get("vip", 1));
        assertEquals(1, memory.viewers("vip", 1));
        // While viewed the full retention is reported, never counting down.
        assertEquals(TTL, memory.remainingMillis("vip", 1, 10_000L));
        // A viewed page is never evicted, even far in the future.
        assertEquals(0, memory.evictExpired(Long.MAX_VALUE - 1));
        assertEquals(1, memory.size());
    }

    @Test
    @DisplayName("the countdown starts only when the last viewer leaves")
    void countdownStartsWhenLastViewerLeaves() {
        PassPageMemory memory = new PassPageMemory(TTL);
        memory.acquire("vip", 1);
        memory.acquire("vip", 1); // a second operator opens the same page
        memory.put("vip", 1, "contents");

        long now = 100_000L;
        memory.release("vip", 1, now); // one leaves; still one viewer
        assertEquals(1, memory.viewers("vip", 1));
        assertEquals(TTL, memory.remainingMillis("vip", 1, now));

        memory.release("vip", 1, now); // the last leaves; countdown begins
        assertEquals(0, memory.viewers("vip", 1));
        assertEquals(TTL, memory.remainingMillis("vip", 1, now));
        assertEquals(TTL / 2, memory.remainingMillis("vip", 1, now + TTL / 2));
    }

    @Test
    @DisplayName("a returning viewer resets the countdown")
    void returningViewerResetsCountdown() {
        PassPageMemory memory = new PassPageMemory(TTL);
        memory.acquire("vip", 1);
        memory.put("vip", 1, "contents");

        long left = 100_000L;
        memory.release("vip", 1, left); // countdown running

        // Someone reopens the page before it expires: it must be held again.
        memory.acquire("vip", 1);
        assertEquals(1, memory.viewers("vip", 1));
        assertEquals(0, memory.evictExpired(left + TTL + 1)); // not evicted while viewed
        assertEquals("contents", memory.get("vip", 1));

        // When they leave, the countdown restarts from that later moment.
        long leftAgain = left + TTL; // well past the original deadline
        memory.release("vip", 1, leftAgain);
        assertEquals(TTL, memory.remainingMillis("vip", 1, leftAgain));
    }

    @Test
    @DisplayName("an unviewed, expired page is evicted")
    void expiredPageIsEvicted() {
        PassPageMemory memory = new PassPageMemory(TTL);
        memory.acquire("vip", 2);
        memory.put("vip", 2, "contents");
        long now = 0L;
        memory.release("vip", 2, now);

        // Before the deadline nothing is evicted.
        assertEquals(0, memory.evictExpired(now + TTL - 1));
        assertEquals("contents", memory.get("vip", 2));

        // At the deadline the page is dropped from memory.
        assertEquals(1, memory.evictExpired(now + TTL));
        assertEquals(0, memory.size());
        assertNull(memory.get("vip", 2));
    }

    @Test
    void aPageStoredElsewhereReplacesOnlyAKeptOne() {
        PassPageMemory pages = new PassPageMemory(1_000);
        pages.refresh("gold", 1, "new");
        assertNull(pages.get("gold", 1));
        pages.put("gold", 1, "old");
        pages.put("golden", 1, "other");
        pages.refresh("gold", 1, "new");
        assertEquals("new", pages.get("gold", 1));
        pages.forget("gold");
        assertNull(pages.get("gold", 1));
        assertEquals("other", pages.get("golden", 1));
    }
}
