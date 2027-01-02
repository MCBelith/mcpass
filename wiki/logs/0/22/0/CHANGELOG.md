# Changelog: 0.22.0

**Released:** 2027-01-02

## Added

- Pass keys that players can use, give away or sell. `/mcpass give <passId> [player] [amount]` and the new AI tool `mcpass_give_key` give them, and other plugins can use the tool as a reward.
- Log entries `pass.key_given` and `pass.key_used`.

## Changed

- A head bound to nobody is now used up by the player who claims the pass. A player who already owns the pass keeps it. A head from `/mcpass get` that is bound to you works as before.
- `/mcpass give` needs a pass that exists and an online player.

## Upgrading

Stop the server, replace the jar and start the server. Heads already given out without an owner become one use keys.
