# Changelog: 0.19.0

**Released:** 2026-12-28

MCPass keeps an event log and an audit log.

## Added

- `/mcpass log events` shows what happened, and `/mcpass log audit` who changed what, with filters for the player, the type, the severity, the time and the server. Both need `mcpass.log`, which operators have. Whoever has it can also ask the AI, with `/mcpass ask`.
- Entries of MCPass itself:
  - `pass.level_bought`: A player bought a level: the pass, the level, the price, and why it was refused.
  - `pass.given`: A player got a pass.
  - `pass.activated`: A pass became the active one.
  - `pass.deactivated`: The active pass was cleared.
  - `pass.points_added`: Points were added or taken.
  - `pass.points_set`: The points were set.
  - `pass.end_changed`: The end of a pass changed.
  - `pass.level_changed`: The level changed: before and after.
  - `pass_type.saved`: A kind of pass was created or changed.
  - `pass_type.items_changed`: A page of items was edited.
  - `pass_type.price_changed`: The currency, the price or the highest level changed.
- Every use of a command, every menu, every use of an AI tool, each changed setting, failed and slow database calls, warnings, the start and the stop are recorded too.

The log never holds chat, passwords, tokens, keys, addresses, coordinates or items.

## Upgrading

Stop the server, update MCLibs to 0.14.0 or newer, replace the jar and start the server. Permissions you set stay as they are. With `database.type: central` in MCLibs, the central server needs 1.8.0 or newer.
