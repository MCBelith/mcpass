package io.github.mcbelith.mcpass.bukkit.reward;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** How people write when a pass starts and ends. */
class PassTimesTest {

    private static final Instant NOW = Instant.parse("2027-01-02T10:00:00Z");

    @Test
    void everyFormIsRead() {
        assertEquals(NOW, read("now"));
        assertNull(read("None"));
        assertEquals(Instant.parse("2027-02-01T10:00:00Z"), read("30d"));
        assertEquals(Instant.parse("2027-01-03T22:30:00Z"), read("1d12h30m"));
        assertEquals(Instant.parse("2027-01-31T17:00:00Z"), read("2027-02-01"));
        assertEquals(Instant.parse("2027-02-01T11:00:00Z"), read("2027-02-01 18:00"));
        assertEquals(Instant.parse("2027-02-01T18:00:00Z"), read("2027-02-01T18:00:00Z"));
    }

    @Test
    void anythingElseIsRefused() {
        for (String wrong : List.of("", "soon", "2027-13-01", "30", "d")) {
            assertThrows(IllegalArgumentException.class, () -> read(wrong), wrong);
        }
    }

    private static Instant read(String text) {
        return PassTimes.parse(text, NOW, ZoneId.of("Asia/Bangkok"));
    }
}
