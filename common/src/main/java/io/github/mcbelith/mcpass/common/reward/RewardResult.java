package io.github.mcbelith.mcpass.common.reward;

/**
 * What came of unlocking a reward.
 *
 * @param status The outcome.
 * @param detail What is missing, blank when the status says it all.
 */
public record RewardResult(Status status, String detail) {

    /** The outcomes. */
    public enum Status {
        /** Paid, if it was not before, and handed out. */
        COLLECTED("You received the reward."),
        /** Paid, and waiting for a free slot or for the player to come back. */
        UNLOCKED("The reward is unlocked. Make room in your inventory and take it from the pass."),
        /** Unlocked and handed out before. */
        ALREADY_COLLECTED("You already have that reward."),
        /** No item is there. */
        NO_REWARD("There is no reward with that number on that page."),
        /** The account does not own the pass. */
        NOT_OWNED("You do not own that pass."),
        /** Another pass is active, or none. */
        NOT_ACTIVE("Activate the pass first."),
        /** The pass has not begun. */
        NOT_STARTED("The pass has not started yet."),
        /** The pass is over. */
        ENDED("The pass has ended."),
        /** Something has to be done first. */
        TASKS_MISSING("You still have to do this: "),
        /** The pass has too few points. */
        NOT_ENOUGH_POINTS("Your pass has too few points. You need: "),
        /** A wallet is short, or MCEconomy is missing. */
        NOT_ENOUGH_MONEY("You cannot pay this: "),
        /** The inventory holds too few plain items. */
        NOT_ENOUGH_ITEMS("You need these items in your inventory: "),
        /** The account is unlocking another reward. */
        BUSY("Your last reward is not finished. Try again."),
        /** Something broke; nothing was taken for good. */
        FAILED("That did not work. Please try again.");

        private final String text;

        Status(String text) {
            this.text = text;
        }
    }

    static RewardResult of(Status status) {
        return new RewardResult(status, "");
    }

    /** {@return whether the reward is unlocked now} */
    public boolean isDone() {
        return status == Status.COLLECTED || status == Status.UNLOCKED;
    }

    /** {@return the outcome for the player} */
    public String text() {
        return status.text + detail;
    }
}
