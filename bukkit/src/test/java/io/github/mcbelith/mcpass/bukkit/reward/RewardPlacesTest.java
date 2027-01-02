package io.github.mcbelith.mcpass.bukkit.reward;

import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** New rewards take free numbers and never the one of another reward. */
class RewardPlacesTest {

    @Test
    void freeNumbersAreUsedInOrder() {
        assertEquals(Optional.of(List.of(11, 44, 13, 14)), RewardPlaces.choose(Set.of(10, 12), List.of(0, 44, 0, 0)));
        assertEquals(Optional.of(List.of(18)), RewardPlaces.choose(Set.of(10, 11, 12, 13, 14, 15, 16), List.of(0)));
    }

    @Test
    void aTakenNumberOrAFullPageHasNoPlace() {
        assertEquals(Optional.empty(), RewardPlaces.choose(Set.of(10), List.of(10)));
        assertEquals(Optional.empty(), RewardPlaces.choose(Set.of(), List.of(44, 44)));
        assertEquals(34, RewardPlaces.choose(Set.of(), Collections.nCopies(34, 0)).orElseThrow().size());
        assertEquals(Optional.empty(), RewardPlaces.choose(Set.of(), Collections.nCopies(35, 0)));
    }
}
