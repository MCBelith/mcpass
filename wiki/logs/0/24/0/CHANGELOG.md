# Changelog: 0.24.0

**Released:** 2027-01-02

## Added

- A player reads in the chat when they are given a pass, keys of a pass or points, also as a reward of a quest or an achievement. Turn each off with `alerts.pass_received` and `alerts.points_received`.
- Operators can ask the AI for the passes of any player, by name or UUID, also of someone who is offline: the active one, points, level, end and how many rewards they unlocked. The tool is `mcpass_get_player_passes`.

## Changed

- MCLibs 0.20.0 or newer is required. Update it first.

## Upgrading

Stop the server, replace the jar and start it.
