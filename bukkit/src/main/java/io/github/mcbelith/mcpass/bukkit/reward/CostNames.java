package io.github.mcbelith.mcpass.bukkit.reward;

import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcbelith.mcpass.common.reward.PassTask;
import io.github.mcbelith.mcpass.common.reward.RewardCost;
import org.bukkit.Material;
import org.bukkit.entity.EntityType;

import java.util.Arrays;

/** Refuses a cost nobody could ever pay, because this server has no such item, mob or currency. */
final class CostNames {

    private CostNames() {
    }

    /**
     * Reads a cost and checks every name in it.
     * @param text The cost as written.
     * @param passes Knows the currencies.
     * @return The cost the way it is stored.
     * @throws IllegalArgumentException For an unknown name, with a message for the person who wrote it.
     */
    static String check(String text, MCPassProvider passes) {
        RewardCost cost = RewardCost.parse(text);
        for (String currency : cost.currencies().keySet()) {
            require(passes.isEconomyAvailable(), "MCEconomy is not running, so a reward cannot cost a currency.");
            require(passes.hasCurrency(currency), "MCEconomy has no currency '" + currency + "'.");
        }
        cost.items().keySet().forEach(CostNames::item);
        cost.tasks().keySet().forEach(CostNames::task);
        return cost.toString();
    }

    private static void task(PassTask task) {
        if (task.target().equals(PassTask.ANY)) {
            return;
        }
        for (String name : task.target().split("\\|")) {
            switch (task.type()) {
                case KILL -> require(Arrays.stream(EntityType.values()).anyMatch(type -> type != EntityType.UNKNOWN
                    && type.getKey().getKey().equals(name)), "There is no mob '" + name + "'.");
                case MINE, PLACE -> {
                    Material block = Material.matchMaterial(name);
                    require(block != null && block.isBlock(), "There is no block '" + name + "'.");
                }
                case COLLECT, CRAFT, FISH, EAT -> item(name);
                // Without a name, or known only to another plugin.
                case WALK_CHUNKS, PLAY_MINUTES, TASK -> { }
            }
        }
    }

    private static void item(String name) {
        Material item = Material.matchMaterial(name);
        require(item != null && item.isItem(), "There is no item '" + name + "'.");
    }

    private static void require(boolean met, String refusal) {
        if (!met) {
            throw new IllegalArgumentException(refusal);
        }
    }
}
