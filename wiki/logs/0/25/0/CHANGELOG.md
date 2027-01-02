# Changelog: 0.25.0

**Released:** 2027-01-02

## Added

- The AI can add rewards by name, several at once and with their cost, such as "add a backpack with 27 slots and 5 diamonds to the pass summer". It also takes items with a name or enchantments, written as in the give command.
- New AI tool `mcpass_list_reward_items` for operators: the items of plugins a reward can be, and what is in your inventory.

## Fixed

- A backpack added by prompt is now a real backpack and no longer a plain player head. This needs MCBackpack 4.14.0 or newer.
- A backpack that somebody used can no longer be a reward, because every player would have got the same one. Use a new backpack.

## Changed

- MCLibs 0.21.0 or newer is required. Update it first.

## Upgrading

Rewards that are already a plain player head stay one. Ask the AI to replace them, or change them in `/mcpass editor`.

Stop the server, replace the jar and start it.
