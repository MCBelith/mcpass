package io.github.mcbelith.mcpass.common.reward;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How a cost is read, written and shown. */
class RewardCostTest {

    @Test
    void everyPartCanStandTogetherAndMoreThanOnce() {
        RewardCost cost = RewardCost.parse("points:1000, currency:star:5 currency:coin:7 item:minecraft:iron_ingot:20 "
            + "item:iron_ingot:2; ITEM:gold_block:30 kill:zombie:10 mine:iron_ore|deepslate_iron_ore:50 walk_chunks:250");
        assertEquals(1000, cost.points());
        assertEquals(Map.of("star", 5L, "coin", 7L), cost.currencies());
        assertEquals(Map.of("iron_ingot", 22, "gold_block", 30), cost.items());
        assertEquals(3, cost.tasks().size());
        assertEquals(cost, RewardCost.parse(cost.toString()));
        assertEquals(List.of("1000 points", "7 coin", "5 star", "30x gold block", "22x iron ingot", "kill zombie 4/10",
            "mine iron ore or deepslate iron ore 50/50", "walk into other chunks 0/250"),
            cost.lines(Map.of("kill:zombie", 4L, "mine:iron_ore|deepslate_iron_ore", 60L)));
        assertEquals(List.of("walk into other chunks 0/250"),
            cost.missingTasks(Map.of("kill:zombie", 10L, "mine:iron_ore|deepslate_iron_ore", 50L)));
    }

    @Test
    void freeAndBlankAreNothing() {
        assertTrue(RewardCost.parse("free").isFree());
        assertTrue(RewardCost.parse(null).isFree());
        assertEquals("free", RewardCost.parse(" ").toString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"points", "points:0", "points:-1", "points:a:1", "item:iron_ingot", "item:a b:1", "kill:10",
        "walk_chunks:stone:3", "dance:zombie:3", "currency:star:99999999999", "points:999999999 points:999999999 points:999999999",
        "task:a'b:1"})
    void whatIsNotUnderstoodIsRefused(String text) {
        assertThrows(IllegalArgumentException.class, () -> RewardCost.parse(text));
    }

    @Test
    void numbersLeaveOutTheSlotsOfOtherPlugins() {
        assertEquals(List.of(10, 16, 18, 19, 44), RewardNumbers.parse("16-19, 44,10"));
        assertEquals(34, RewardNumbers.parse("all").size());
        for (String wrong : List.of("9", "17", "45", "20-10", "", "x")) {
            assertThrows(IllegalArgumentException.class, () -> RewardNumbers.parse(wrong), wrong);
        }
    }

    @Test
    void anyMatchesEverythingOfItsType() {
        assertTrue(new PassTask(TaskType.KILL, "any").counts(TaskType.KILL, "cow"));
        assertEquals(false, new PassTask(TaskType.KILL, "any").counts(TaskType.MINE, "cow"));
        assertEquals(false, new PassTask(TaskType.KILL, "cow|pig").counts(TaskType.KILL, "co"));
    }
}
