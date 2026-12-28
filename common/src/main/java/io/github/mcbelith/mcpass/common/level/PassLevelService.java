package io.github.mcbelith.mcpass.common.level;

import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcbelith.mcpass.api.model.MCPass;
import io.github.mcbelith.mcpass.api.model.MCPassDefinition;
import io.github.mcbelith.mcpass.api.model.PassCurrencies;
import io.github.mcbelith.mcpass.api.db.IMCPassDB;
import io.github.mcbelith.mcpass.common.PassCodes;
import io.github.mcengine.mclibs.common.log.LogContext;
import io.github.mcengine.mclibs.common.log.LogDraft;
import io.github.mcengine.mclibs.common.log.PluginLog;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Sells the next level of an account's active pass for the pass's own currency.
 *
 * <p>One purchase runs at a time for an account. The level is claimed first
 * with a compare-and-set, so a purchase racing it on another server finds the
 * level already moved and is charged nothing. Then the payment is taken; when it
 * fails, the level is set back. A pass whose currency is one
 * of {@link PassCurrencies#RESERVED} is never sold, even if a backend holds one
 * from before the rule.</p>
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

    private static final long CLOSE_SECONDS = 10;
    private static final int RESTORE_TRIES = 3;
    private static final long RETRY_MILLIS = 2_000L;

    /**
     * The pass storage.
     */
    private final IMCPassDB passes;

    private final PassEconomy economy;
    private final long retryMillis;
    private final PluginLog log;

    /** The purchase running for each account. */
    private final Map<Account, CompletableFuture<LevelPurchase>> running = new ConcurrentHashMap<>();
    private volatile boolean closed;

    /**
     * Creates the service.
     * @param passes The pass storage.
     * @param economy The economy that takes payments.
     * @param log Where every purchase is written.
     */
    public PassLevelService(IMCPassDB passes, PassEconomy economy, PluginLog log) {
        this(passes, economy, log, RETRY_MILLIS);
    }

    /**
     * Creates the service with another pause between the tries to set a level back.
     * @param passes The pass storage.
     * @param economy The economy that takes payments.
     * @param log Where every purchase is written.
     * @param retryMillis The pause in milliseconds.
     */
    PassLevelService(IMCPassDB passes, PassEconomy economy, PluginLog log, long retryMillis) {
        this.log = Objects.requireNonNull(log, "log");
        this.retryMillis = retryMillis;
        this.passes = Objects.requireNonNull(passes, "passes");
        this.economy = Objects.requireNonNull(economy, "economy");
    }

    /**
     * Asks whether the economy can take payments now.
     * @return True when it is installed and enabled.
     */
    public boolean isEconomyAvailable() {
        return economy.isAvailable();
    }

    /**
     * Asks whether the economy knows a currency.
     * @param code The currency code.
     * @return True when the currency exists.
     */
    public boolean hasCurrency(String code) {
        return economy.hasCurrency(code);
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
            return passes.getPassDefinition(PassCodes.lower(pass.getMcpassId()))
                .thenApply(definition -> check(pass, definition.orElse(null)));
        });
    }

    /**
     * Buys the next level of the account's active pass.
     * @param account The paying account.
     * @return The outcome; the future itself does not fail.
     */
    public CompletableFuture<LevelPurchase> buyNextLevel(Account account) {
        CompletableFuture<LevelPurchase> purchase = new CompletableFuture<>();
        if (running.putIfAbsent(account, purchase) != null) {
            return CompletableFuture.completedFuture(LevelPurchase.of(LevelPurchase.Status.CONFLICT));
        }
        LogContext now = LogContext.current();
        CompletableFuture.completedFuture(account).thenCompose(this::purchase).exceptionally(ex -> {
            LOGGER.log(Level.WARNING, "A pass level purchase failed", ex);
            return LevelPurchase.of(LevelPurchase.Status.FAILED);
        }).thenAccept(result -> {
            running.remove(account);
            now.run(() -> log.record(bought(account, result)));
            purchase.complete(result);
        });
        return purchase;
    }

    /**
     * Refuses new purchases and waits up to ten seconds for the running ones, so
     * that none is left with a level or a payment only. Call it before the
     * storage closes.
     */
    public void close() {
        closed = true;
        CompletableFuture.allOf(running.values().toArray(CompletableFuture[]::new))
            .completeOnTimeout(null, CLOSE_SECONDS, TimeUnit.SECONDS)
            .join();
    }

    private CompletableFuture<LevelPurchase> purchase(Account account) {
        if (closed) {
            return CompletableFuture.completedFuture(LevelPurchase.of(LevelPurchase.Status.FAILED));
        }
        return describe(account).thenCompose(state -> state.status() == LevelPurchase.Status.FOR_SALE
            ? buy(account, state) : CompletableFuture.completedFuture(state));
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
        if (pass.hasEnded()) {
            status = LevelPurchase.Status.ENDED;
        } else if (PassCurrencies.isReserved(currency)) {
            status = LevelPurchase.Status.RESERVED_CURRENCY;
        } else if (!definition.sellsLevels()) {
            status = LevelPurchase.Status.NOT_FOR_SALE;
        } else if (level >= maxLevel) {
            status = LevelPurchase.Status.MAX_LEVEL;
        } else if (!economy.isAvailable()) {
            status = LevelPurchase.Status.ECONOMY_UNAVAILABLE;
        } else if (!economy.hasCurrency(currency)) {
            status = LevelPurchase.Status.UNKNOWN_CURRENCY;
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
        return claim(account, state, from, to).thenCompose(claimed -> {
            if (!Boolean.TRUE.equals(claimed)) {
                return CompletableFuture.completedFuture(with(state, LevelPurchase.Status.CONFLICT, from));
            }
            CompletableFuture<Void> payment;
            try {
                payment = economy
                    .withdraw(account, state.currency(), state.cost(), REFERENCE_TYPE, state.passId() + ":" + to);
            } catch (RuntimeException e) {
                payment = CompletableFuture.failedFuture(e);
            }
            return payment
                .thenApply(paid -> with(state, LevelPurchase.Status.BOUGHT, to))
                .exceptionallyCompose(failure -> giveBack(account, state, from, to, failure));
        });
    }

    /**
     * Sets the pass to the next level. When the storage does not answer, the
     * change can still have been made, so it is taken back before the failure is
     * passed on: nobody paid for it.
     * @param account The account.
     * @param state The purchase state.
     * @param from The level before the claim.
     * @param to The claimed level.
     * @return True when the pass was still at the level before the claim.
     */
    private CompletableFuture<Boolean> claim(Account account, LevelPurchase state, int from, int to) {
        return passes.compareAndSetLevel(account, PassCodes.lower(state.passId()), from, to)
            .exceptionallyCompose(failure -> later(() -> restore(account, state, from, to, RESTORE_TRIES))
                .handle((restored, error) -> {
                    if (error != null) {
                        logUnrestored(account, state, from, error);
                    }
                    throw new CompletionException(failure);
                }));
    }

    /**
     * Sets a claimed level back, and tries again when the storage does not answer.
     * @return True when the pass was at the claimed level.
     */
    private CompletableFuture<Boolean> restore(Account account, LevelPurchase state, int from, int to, int tries) {
        CompletableFuture<Boolean> attempt =
            passes.compareAndSetLevel(account, PassCodes.lower(state.passId()), to, from);
        return tries <= 1 ? attempt
            : attempt.exceptionallyCompose(error -> later(() ->
                // A pass that left the level by now was set back by a try that got no answer.
                restore(account, state, from, to, tries - 1).thenApply(restored -> true)));
    }

    private <T> CompletableFuture<T> later(Supplier<CompletableFuture<T>> work) {
        LogContext now = LogContext.current();
        return CompletableFuture.supplyAsync(() -> now.call(work), CompletableFuture.delayedExecutor(retryMillis, TimeUnit.MILLISECONDS))
            .thenCompose(Function.identity());
    }

    /** The level is the one the account has now, so it says too whether the pass was raised. */
    private static LogDraft bought(Account account, LevelPurchase purchase) {
        boolean done = purchase.status() == LevelPurchase.Status.BOUGHT;
        boolean failed = purchase.status() == LevelPurchase.Status.FAILED;
        return LogDraft.activity("pass.level_bought").account(account).with("pass", purchase.passId())
            .with("level", purchase.level()).with("currency", purchase.currency()).with("price", purchase.cost())
            .with("result", done ? "done" : failed ? "failed" : "refused")
            .with("reason", done ? null : purchase.status().name().toLowerCase(Locale.ROOT));
    }

    private static void logUnrestored(Account account, LevelPurchase state, int from, Throwable error) {
        LOGGER.log(Level.SEVERE, "Could not set pass " + state.passId() + " of " + account
            + " back to level " + from + " after its purchase failed", error);
    }

    /**
     * Sets a claimed level back after its payment failed.
     * @param account The account.
     * @param state The purchase state.
     * @param from The level before the claim.
     * @param to The claimed level.
     * @param failure Why the payment failed.
     * @return The failed outcome, at the level the pass ends on.
     */
    private CompletableFuture<LevelPurchase> giveBack(Account account, LevelPurchase state, int from, int to,
                                                      Throwable failure) {
        Throwable cause = failure instanceof CompletionException && failure.getCause() != null
            ? failure.getCause() : failure;
        // A short wallet is an IllegalStateException of its own; anything else went wrong.
        boolean refused = cause instanceof IllegalStateException && cause.getCause() == null;
        if (!refused) {
            LOGGER.log(Level.WARNING, "The payment for level " + to + " of pass " + state.passId() + " of "
                + account + " failed", cause);
        }
        return restore(account, state, from, to, RESTORE_TRIES)
            .handle((restored, error) -> {
                if (error != null || !restored) {
                    logUnrestored(account, state, from, error);
                }
                return with(state, refused ? LevelPurchase.Status.PAYMENT_FAILED : LevelPurchase.Status.FAILED, from);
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
