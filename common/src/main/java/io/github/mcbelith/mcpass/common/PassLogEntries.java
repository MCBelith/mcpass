package io.github.mcbelith.mcpass.common;

import io.github.mcbelith.mcpass.api.model.PassSeason;
import io.github.mcbelith.mcpass.api.model.RewardSlot;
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
            case "saveSeason" -> {
                PassSeason season = (PassSeason) arguments[1];
                yield LogDraft.audit("pass_type.season_changed").with("pass", arguments[0]).with("starts", season.starts())
                    .with("ends", season.ends()).with("cost", season.cost());
            }
            case "saveCost" -> at(LogDraft.audit("pass_type.reward_cost_changed").with("pass", arguments[0]), arguments[1])
                    .with("cost", arguments[2]);
            case "deletePass" -> LogDraft.audit("pass_type.deleted").with("pass", arguments[0]);
            case "claimReward" -> at(of("pass.reward_unlocked", arguments), arguments[2]).with("result", refused(answer));
            case "releaseReward" -> at(of("pass.reward_locked", arguments), arguments[2]);
            case "collectReward" -> at(of(Boolean.TRUE.equals(arguments[3]) ? "pass.reward_collected"
                    : "pass.reward_kept_for_later", arguments), arguments[2]).with("result", refused(answer));
            case "takePoints" -> of("pass.points_spent", arguments).with("points", -(Integer) arguments[2])
                    .with("result", refused(answer));
            // Progress is saved every minute for every player, so the reward it unlocks is what is written.
            default -> null;
        };
    }

    private static String refused(Object answer) {
        return Boolean.FALSE.equals(answer) ? "refused" : null;
    }

    private static LogDraft at(LogDraft draft, Object slot) {
        return draft.with("page", ((RewardSlot) slot).page()).with("number", ((RewardSlot) slot).number());
    }

    private static LogDraft of(String type, Object[] arguments) {
        return LogDraft.audit(type).account((Account) arguments[0]).with("pass", arguments[1]);
    }
}
