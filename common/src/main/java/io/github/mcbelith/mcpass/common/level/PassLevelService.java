package io.github.mcbelith.mcpass.common.level;

import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcbelith.mcpass.api.model.MCPass;
import io.github.mcbelith.mcpass.api.model.MCPassDefinition;
import io.github.mcbelith.mcpass.api.model.PassCurrencies;
import io.github.mcbelith.mcpass.common.MCPassProvider;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Sells the next level of an account's active pass for the pass's own currency.
 *
 * <p>The level is claimed first with a compare-and-set, so a second purchase
 * racing this one finds the level already moved and is charged nothing. Then the
 * payment is taken; when it fails, the level is set back. A pass whose currency
 * is one of {@link PassCurrencies#RESERVED} is never sold, even if a backend
 * holds one from before the rule.</p>
 */
public final class PassLevelService {

    /**
     * The reference type logged with every level payment.
     */
    public static final String REFERENCE_TYPE = "mcpass_level";

    /**
     * Logger for a level that could not be given back.
     */
    private static final Logger LOGGER = Logger.getLogger(PassLevelService.class.getName());

    /**
     * The pass storage facade.
     */
    private final MCPassProvider passes;

    /**
     * Supplies the economy each time, so one installed or enabled later is used.
     */
    private final Supplier<PassEconomy> economy;

    /**
     * Creates the service.
     * @param passes The pass storage facade.
     * @param economy Supplies the economy that takes payments.
     */
    public PassLevelService(MCPassProvider passes, Supplier<PassEconomy> economy) {
        this.passes = Objects.requireNonNull(passes, "passes");
        this.economy = Objects.requireNonNull(economy, "economy");
    }

    /**
     * Gets the economy level payments currently go through.
     * @return The economy, or {@link PassEconomy#NONE} when none is bound.
     */
    public PassEconomy economy() {
        PassEconomy current = economy.get();
        return current == null ? PassEconomy.NONE : current;
    }

    /**
     * Describes the account's active pass and what its next level costs, without buying.
     * @param account The account.
     * @return {@link LevelPurchase.Status#FOR_SALE} with the price when the next
     *         level can be bought, otherwise the reason it cannot.
     */
    public CompletableFuture<LevelPurchase> describe(Account account) {
        return passes.getActivePass(account).thenCompose(active -> {
            if (active.isEmpty()) {
                return CompletableFuture.completedFuture(LevelPurchase.of(LevelPurchase.Status.NO_ACTIVE_PASS));
            }
            MCPass pass = active.get();
            return passes.getPassDefinition(pass.getMcpassId())
                .thenApply(definition -> check(pass, definition.orElse(null)));
        });
    }

    /**
     * Buys the next level of the account's active pass.
     * @param account The paying account.
     * @return The outcome; the future itself does not fail.
     */
    public CompletableFuture<LevelPurchase> buyNextLevel(Account account) {
        return describe(account).thenCompose(state -> {
            if (state.status() != LevelPurchase.Status.FOR_SALE) {
                return CompletableFuture.completedFuture(state);
            }
            return buy(account, state);
        }).exceptionally(ex -> {
            LOGGER.log(Level.WARNING, "A pass level purchase failed", ex);
            return LevelPurchase.of(LevelPurchase.Status.PAYMENT_FAILED);
        });
    }

    /**
     * Checks whether a pass can sell its next level.
     * @param pass The active pass.
     * @param definition Its definition, or null when undefined.
     * @return The stopping outcome, or {@link LevelPurchase.Status#FOR_SALE}.
     */
    private LevelPurchase check(MCPass pass, MCPassDefinition definition) {
        String passId = pass.getMcpassId();
        int level = pass.getLevel();
        if (definition == null) {
            return new LevelPurchase(LevelPurchase.Status.NOT_FOR_SALE, passId, level, 0, "", 0L);
        }
        String currency = definition.getCurrency();
        int maxLevel = definition.getMaxLevel();
        long cost = definition.getLevelCost();
        LevelPurchase.Status status = LevelPurchase.Status.FOR_SALE;
        if (PassCurrencies.isReserved(currency)) {
            status = LevelPurchase.Status.RESERVED_CURRENCY;
        } else if (!definition.sellsLevels()) {
            status = LevelPurchase.Status.NOT_FOR_SALE;
        } else if (level >= maxLevel) {
            status = LevelPurchase.Status.MAX_LEVEL;
        } else {
            PassEconomy current = economy();
            if (!current.isAvailable()) {
                status = LevelPurchase.Status.ECONOMY_UNAVAILABLE;
            } else if (!current.hasCurrency(currency)) {
                status = LevelPurchase.Status.UNKNOWN_CURRENCY;
            }
        }
        return new LevelPurchase(status, passId, level, maxLevel, currency, cost);
    }

    /**
     * Claims the next level, pays for it, and gives it back if the payment fails.
     * @param account The paying account.
     * @param state The purchasable state from {@link #check}.
     * @return The outcome.
     */
    private CompletableFuture<LevelPurchase> buy(Account account, LevelPurchase state) {
        int from = state.level();
        int to = from + 1;
        return passes.compareAndSetLevel(account, state.passId(), from, to).thenCompose(claimed -> {
            if (!Boolean.TRUE.equals(claimed)) {
                return CompletableFuture.completedFuture(with(state, LevelPurchase.Status.CONFLICT, from));
            }
            CompletableFuture<Void> payment;
            try {
                payment = economy()
                    .withdraw(account, state.currency(), state.cost(), REFERENCE_TYPE, state.passId() + ":" + to);
            } catch (RuntimeException e) {
                payment = CompletableFuture.failedFuture(e);
            }
            return payment
                .thenApply(paid -> with(state, LevelPurchase.Status.BOUGHT, to))
                .exceptionallyCompose(failure -> giveBack(account, state, from, to));
        });
    }

    /**
     * Sets a claimed level back after its payment failed.
     * @param account The account.
     * @param state The purchase state.
     * @param from The level before the claim.
     * @param to The claimed level.
     * @return The failed outcome, at the level the pass ends on.
     */
    private CompletableFuture<LevelPurchase> giveBack(Account account, LevelPurchase state, int from, int to) {
        return passes.compareAndSetLevel(account, state.passId(), to, from)
            .handle((restored, error) -> {
                if (error != null || !Boolean.TRUE.equals(restored)) {
                    LOGGER.warning(() -> "Could not set pass " + state.passId() + " of " + account
                        + " back to level " + from + " after its payment failed");
                }
                return with(state, LevelPurchase.Status.PAYMENT_FAILED, from);
            });
    }

    /**
     * Copies a state with a new status and level.
     * @param state The state.
     * @param status The status.
     * @param level The level.
     * @return The outcome.
     */
    private static LevelPurchase with(LevelPurchase state, LevelPurchase.Status status, int level) {
        return new LevelPurchase(status, state.passId(), level, state.maxLevel(), state.currency(), state.cost());
    }
}
