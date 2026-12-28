---
name: add-subcommand
description: Add a /mcpass subcommand with its handler, help line, tab completion and permission. Use when /mcpass (alias /pass) gains a subcommand.
metadata:
  tags: agents/skill area/bukkit/commands
  related: "module-layout plugin-descriptors"
  updated: "2026-12-24"
---

# Add a Pass Subcommand

Outcome: a new `/mcpass` subcommand that is dispatched, permission-checked, listed in help, tab-completed and documented.

## When to Use

- `/mcpass` (alias `/pass`) needs a new subcommand. `MCPassCommand` routes them all; it is `bukkit/src/main/java/io/github/mcbelith/mcpass/bukkit/commands/MCPassCommand.java`.

## Steps

1. **Handle it.** Add a `case` to the `switch` in `MCPassCommand.onCommand` and a method, in `PassAdminCommands` or `PassLevelCommands` when it belongs there. Add the name and its node to `PassSubcommands`: `onCommand` refuses a sender without the node, and tab completion leaves the name out. Pass data goes through `MCPassProvider`, which returns futures; answer them through `Replies`, and touch a player only through `PlatformScheduler`.
2. **Help line.** Add a `line` with the node to `PassHelp`.
3. **Tab completion.** The name comes from `PassSubcommands`. Complete further arguments in `bukkit/tabcompleter/MCPassTabCompleter.onTabComplete`, under the same permission.
4. **Node.** Every subcommand has one. Declare the node in `bukkit/src/main/resources/plugin.yml`, as a constant in `PassPermissions` and in `PluginDescriptorTest`, and add it to the `permission:` list of the command. Leave the `usage` line alone: the server prints it to everyone.
5. **Docs.** Add the subcommand to the wiki page for its area: `wiki/levels.md` for levels and currencies, `wiki/editor.md` for the editor and textures.

## Verification

- Run `./gradlew build` (it needs `GITHUB_ACTOR` and `GITHUB_TOKEN` with `read:packages` in the environment); it must pass.

## Related

- [[plugin-descriptors|Plugin Descriptors]]
