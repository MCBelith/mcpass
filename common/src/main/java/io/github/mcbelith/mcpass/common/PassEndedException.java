package io.github.mcbelith.mcpass.common;

/**
 * A pass was not activated because its end has passed.
 */
public final class PassEndedException extends IllegalStateException {

    private static final long serialVersionUID = 1L;

    /**
     * @param mcpassId The ended pass.
     */
    PassEndedException(String mcpassId) {
        super("Pass " + mcpassId + " has ended");
    }
}
