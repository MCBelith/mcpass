package io.github.mcbelith.mcpass.common;

import io.github.mcbelith.mcpass.api.db.IMCPassDB;
import io.github.mcbelith.mcpass.api.db.PassRewardStore;
import io.github.mcbelith.mcpass.common.level.PassEconomy;
import io.github.mcbelith.mcpass.common.level.PassLevelService;
import io.github.mcbelith.mcpass.common.reward.PassCatalog;
import io.github.mcbelith.mcpass.common.reward.PassRewardService;
import io.github.mcbelith.mcpass.common.reward.PassSeasons;
import io.github.mcbelith.mcpass.common.reward.PassTaskTracker;
import io.github.mcbelith.mcpass.common.reward.RewardHands;
import io.github.mcbelith.mcpass.common.reward.RewardPayment;
import io.github.mcengine.mclibs.common.log.PluginLog;

/** Puts together what stands behind the API and closes it in the right order. */
public final class PassServices {

    private final PassLevelService levels;
    private final PassRewardService rewards;
    private final PassTaskTracker tracker;
    private final MCPassProvider provider;

    /**
     * Connects the services.
     * @param database The pass storage.
     * @param store The reward storage.
     * @param economy Takes money.
     * @param hands Reaches the inventories.
     * @param log Where purchases and rewards are written.
     * @param defaultCost What a reward costs when neither it nor its pass has a cost.
     * @throws IllegalArgumentException When the cost is not understood.
     */
    public PassServices(IMCPassDB database, PassRewardStore store, PassEconomy economy, RewardHands hands, PluginLog log,
                        String defaultCost) {
        PassSeasons seasons = new PassSeasons(store, defaultCost);
        levels = new PassLevelService(database, economy, log);
        tracker = new PassTaskTracker(database, seasons, store);
        rewards = new PassRewardService(database, store, seasons, tracker,
            new RewardPayment(database, store, economy, hands), hands, log);
        PassCatalog catalog = new PassCatalog(database, store, seasons, tracker);
        provider = new MCPassProvider(database, levels, rewards, catalog, new PassActivation(database, catalog, tracker),
            tracker);
    }

    /** {@return the API} */
    public MCPassProvider provider() {
        return provider;
    }

    /** {@return what counts the actions of players who are online} */
    public PassTaskTracker tracker() {
        return tracker;
    }

    /** Finishes what is on its way. Call it before the storage closes. */
    public void close() {
        levels.close();
        rewards.close();
        tracker.close();
    }
}
