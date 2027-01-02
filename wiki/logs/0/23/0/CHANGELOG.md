# Changelog: 0.23.0

**Released:** 2027-01-02

## Added

- **Rewards.** Every item of a pass is a reward that a player unlocks in any order, with `/mcpass rewards` or a click in the pass menu. Rewards are at 10 to 16 and 18 to 44, on as many pages as you like.
- **Costs.** A reward can cost points, several currencies, several items, and things to do: kill, mine, place, collect, craft, fish, eat, walk into chunks, play minutes, or a task of another plugin. Without a cost of its own it costs 1000 points, which you can change for a pass or for the server.
- **Start and end.** A pass can start later, and end or never end.
- `/mcpass capture` copies your inventory to a pass. `/mcpass info`, `cost`, `season` and `delete` read, price, time and delete a pass. Each has its own permission.
- **AI tools** to create a pass from your inventory, read it, change it and its rewards, delete it, and unlock a reward. Changing a pass is for operators, and every change asks for a confirmation.
- The log says who unlocked what, when, and what was paid.

## Changed

- The editor locks the places that are not rewards. Items stored there before are dropped at the next save.
- The AI tool `mcpass_rename_pass` is part of `mcpass_edit_pass`.

With `database.type: central`, MCPass needs server-axum 1.17.0. See [Pass rewards](../../../../rewards.md).

## Upgrading

Stop the server, replace the jar and start it.
