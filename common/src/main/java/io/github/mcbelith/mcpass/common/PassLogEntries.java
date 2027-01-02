package io.github.mcbelith.mcpass.common;

import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.common.log.LogDraft;

/** Says what a change of the passes writes to the log. */
public final class PassLogEntries {

    private PassLogEntries() {
    }

    /**
     * Describes a call of the storage.
     *
     * @param method    The function of the storage.
     * @param arguments What it was called with.
     * @param answer    What it answered; null when it answered nothing or failed.
     * @return What changed, or null when the call only reads.
     */
    public static LogDraft describe(String method, Object[] arguments, Object answer) {
        return switch (method) {
            case "createPass" -> of("pass.given", arguments);
            case "setActivePass" -> of("pass.activated", arguments);
            case "clearActivePass" -> LogDraft.audit("pass.deactivated").account((Account) arguments[0]);
            case "addPoints" -> of("pass.points_added", arguments).with("points", arguments[2]);
            case "setPoints" -> of("pass.points_set", arguments).with("points", arguments[2]);
            case "setTimeEnd" -> of("pass.end_changed", arguments).with("ends", arguments[2]);
            case "compareAndSetLevel" -> of("pass.level_changed", arguments).with("before", arguments[2])
                    .with("after", arguments[3]).with("result", Boolean.FALSE.equals(answer) ? "refused" : null);
            case "savePassDefinition" -> LogDraft.audit("pass_type.saved").with("pass", arguments[0]);
            case "renamePass" -> LogDraft.audit("pass_type.renamed").with("pass", arguments[0]).with("name", arguments[1]);
            case "savePassItems" -> LogDraft.audit("pass_type.items_changed").with("pass", arguments[0]).with("page", arguments[1]);
            case "savePassCurrency" -> LogDraft.audit("pass_type.price_changed").with("pass", arguments[0])
                    .with("currency", arguments[1]).with("level_cost", arguments[2]).with("max_level", arguments[3]);
            default -> null;
        };
    }

    private static LogDraft of(String type, Object[] arguments) {
        return LogDraft.audit(type).account((Account) arguments[0]).with("pass", arguments[1]);
    }
}
