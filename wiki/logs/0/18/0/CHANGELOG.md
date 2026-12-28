# Changelog: 0.18.0

**Released:** 2026-12-28

Players are told only about the commands they may use.

## Added

- Every subcommand has a permission: `mcpass.gui`, `mcpass.get`, `mcpass.list`, `mcpass.active`, `mcpass.level` and `mcpass.unlock` are new. Everyone has them, so nothing changes until you take one away.

## Fixed

- The server no longer prints the operator commands of MCPass to every player: the usage line of `/mcpass` only points to `/mcpass help`, which lists what the reader may use.
- The server hides `/mcpass` from a player who has none of its permissions.
- `/mcpass help` and tab completion list only the subcommands you may use, and `/mcpass level` names `/pass unlock` only to someone who may use it.

## Upgrading

Stop the server, replace the jar and start it. Permissions you set stay as they are. Update MCLibs to 0.13.1 too, which answers `help` for commands that have no help of their own.
