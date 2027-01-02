package io.github.mcbelith.mcpass.common.reward;

import io.github.mcbelith.mcpass.api.db.IMCPassDB;
import io.github.mcbelith.mcpass.api.db.PassRewardStore;
import io.github.mcbelith.mcpass.api.model.RewardSlot;
import io.github.mcbelith.mcpass.common.level.PassEconomy;
import io.github.mcbelith.mcpass.common.reward.RewardResult.Status;
import io.github.mcengine.mclibs.api.account.Account;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Takes what a reward costs: points, then every currency, then the items. When one is missing, what was taken before it goes
 * back. Items come last, because they can only go back to a player who is still online.
 */
public final class RewardPayment {

    /** The reference type MCEconomy logs with every payment for a reward. */
    public static final String REFERENCE_TYPE = "mcpass_reward";

    private static final Logger LOGGER = Logger.getLogger(RewardPayment.class.getName());

    private final IMCPassDB passes;
    private final PassRewardStore store;
    private final PassEconomy economy;
    private final RewardHands hands;

    /**
     * Creates the payment.
     * @param passes Gives points back.
     * @param store Takes points.
     * @param economy Takes and gives back money.
     * @param hands Takes items.
     */
    public RewardPayment(IMCPassDB passes, PassRewardStore store, PassEconomy economy, RewardHands hands) {
        this.passes = passes;
        this.store = store;
        this.economy = economy;
        this.hands = hands;
    }

    /**
     * Takes a cost.
     * @return Empty when everything is paid, otherwise what is missing.
     */
    CompletableFuture<Optional<RewardResult>> take(Account account, String passId, RewardSlot slot, RewardCost cost) {
        Deque<Supplier<CompletableFuture<Void>>> back = new ArrayDeque<>();
        String reference = passId + ":" + slot.page() + ":" + slot.number();
        return points(account, passId, cost.points(), back)
            .thenCompose(refused -> refused.isPresent() ? CompletableFuture.completedFuture(refused)
                : money(account, reference, cost.currencies(), back))
            .thenCompose(refused -> refused.isPresent() || cost.items().isEmpty()
                ? CompletableFuture.completedFuture(refused) : items(account, cost))
            .handle((refused, error) -> error == null && refused.isEmpty() ? CompletableFuture.completedFuture(refused)
                : giveBack(back, account).thenCompose(done -> error == null ? CompletableFuture.completedFuture(refused)
                    : CompletableFuture.<Optional<RewardResult>>failedFuture(error)))
            .thenCompose(result -> result);
    }

    private CompletableFuture<Optional<RewardResult>> points(Account account, String passId, int points,
                                                             Deque<Supplier<CompletableFuture<Void>>> back) {
        if (points == 0) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
        return store.takePoints(account, passId, points).thenApply(taken -> {
            if (!taken) {
                return Optional.of(new RewardResult(Status.NOT_ENOUGH_POINTS, String.valueOf(points)));
            }
            back.push(() -> passes.addPoints(account, passId, points));
            return Optional.empty();
        });
    }

    private CompletableFuture<Optional<RewardResult>> money(Account account, String reference, Map<String, Long> prices,
                                                            Deque<Supplier<CompletableFuture<Void>>> back) {
        CompletableFuture<Optional<RewardResult>> all = CompletableFuture.completedFuture(Optional.empty());
        for (Map.Entry<String, Long> price : prices.entrySet()) {
            all = all.thenCompose(refused -> refused.isPresent() ? CompletableFuture.completedFuture(refused)
                : withdraw(account, reference, price.getKey(), price.getValue(), back));
        }
        return all;
    }

    private CompletableFuture<Optional<RewardResult>> withdraw(Account account, String reference, String currency,
                                                               long amount, Deque<Supplier<CompletableFuture<Void>>> back) {
        return economy.withdraw(account, currency, amount, REFERENCE_TYPE, reference).thenApply(paid -> {
            back.push(() -> economy.deposit(account, currency, amount, REFERENCE_TYPE, reference));
            return Optional.<RewardResult>empty();
        }).exceptionally(error -> {
            LOGGER.log(Level.FINE, "A currency of a pass reward was not paid", error);
            return Optional.of(new RewardResult(Status.NOT_ENOUGH_MONEY, amount + " " + currency));
        });
    }

    private CompletableFuture<Optional<RewardResult>> items(Account account, RewardCost cost) {
        return hands.take(account, cost.items()).thenApply(taken -> taken ? Optional.empty()
            : Optional.of(new RewardResult(Status.NOT_ENOUGH_ITEMS,
                String.join(", ", new RewardCost(0, Map.of(), cost.items(), Map.of()).lines(Map.of())))));
    }

    /** Gives everything back; what does not work is named in the log, because nothing else can repair it. */
    private static CompletableFuture<Void> giveBack(Deque<Supplier<CompletableFuture<Void>>> back, Account account) {
        return CompletableFuture.allOf(back.stream().map(step -> step.get().exceptionally(error -> {
            LOGGER.log(Level.SEVERE, "Could not give " + account + " back what a pass reward cost", error);
            return null;
        })).toArray(CompletableFuture[]::new));
    }
}
