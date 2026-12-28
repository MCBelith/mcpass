---
name: Command Visibility
description: Players are told only about the commands they may use.
tags:
  - agents/history
date: 2026-12-28
---

# Command Visibility

The owner reported that the plugins told players about operator commands. Bukkit prints the `usage` of `plugin.yml` to
everyone, whatever they may do, and sends a command without a `permission` to every client.

- Added: Every subcommand has a permission: `mcpass.gui`, `mcpass.get`, `mcpass.list`, `mcpass.active`, `mcpass.level` and `mcpass.unlock` are new. Everyone has them, so nothing changes until you take one away.
- The server no longer prints the operator commands of MCPass to every player: the usage line of `/mcpass` only points to `/mcpass help`, which lists what the reader may use.
- The server hides `/mcpass` from a player who has none of its permissions.
- `/mcpass help` and tab completion list only the subcommands you may use, and `/mcpass level` names `/pass unlock` only to someone who may use it.

## Tests

- `CommandVisibilityTest` fails when a command has no declared node or its `usage` names subcommands.

## Verification

- `./gradlew build` passed on 2026-12-28. Not run on a live server.
