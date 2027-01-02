package io.github.mcbelith.mcpass.common.level;

import io.github.mcengine.mclibs.api.account.Account;

import java.util.concurrent.CompletableFuture;

/**
 * The economy a pass level is paid through. MCPass binds it to MCEconomy at run
 * time; this pure-Java port keeps the purchase rules testable without a server.
 */
public interface PassEconomy {

    /**
     * Reports whether the economy can take payments right now.
     * @return True when it is installed and enabled.
     */
    boolean isAvailable();

    /**
     * Reports whether the economy knows a currency.
     * @param code The currency system code.
     * @return True when the currency exists.
     */
    boolean hasCurrency(String code);

    /**
     * Takes a payment from an account's wallet.
     * @param account The paying account; MCPass and MCEconomy share the account key.
     * @param currency The currency system code.
     * @param amount The amount, at least 1.
     * @param referenceType The reference type logged with the payment.
     * @param referenceId The reference id logged with the payment.
     * @return A future that completes when paid, or exceptionally when the wallet
     *         is short or the call fails.
     */
    CompletableFuture<Void> withdraw(Account account, String currency, long amount,
                                     String referenceType, String referenceId);

    /**
     * Gives a payment back to an account's wallet.
     * @param account The account that paid.
     * @param currency The currency system code.
     * @param amount The amount, at least 1.
     * @param referenceType The reference type of the payment.
     * @param referenceId The reference id of the payment.
     * @return A future that completes when given back.
     */
    CompletableFuture<Void> deposit(Account account, String currency, long amount,
                                    String referenceType, String referenceId);
}
