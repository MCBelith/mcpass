---
name: Add a Pass Subcommand
description: Add a /mcpass subcommand with its handler, help line, tab completion and permission.
---

# Add a Pass Subcommand

`/mcpass` (alias `/pass`) is one command whose subcommands are dispatched in
`bukkit/commands/MCPassCommand`.

## Steps

1. **Handle it.** Add a `case` to the `switch` in `MCPassCommand.onCommand` and a
   `handle{Name}` method. Check the permission first when the subcommand is not for
   everyone, reusing `ADMIN_PERMISSION`, `EDITOR_PERMISSION` or `CREATE_PERMISSION`.
   Storage calls go through `MCPassProvider` and return futures; player and world work
   goes through `Schedulers` (see [`repository.md`](../../rules/repository.md)).
2. **Help line.** Add the usage to `sendHelp`, inside the matching permission block.
3. **Tab completion.** Add the name to the first-argument list in
   `bukkit/tabcompleter/MCPassTabCompleter.onTabComplete`, under the same permission,
   and complete further arguments there if it takes any.
4. **New node?** If it needs its own permission, declare the node in all four
   `plugin.yml` files and as a constant in both `MCPassCommand` and
   `MCPassTabCompleter`.
5. **Docs.** Add the subcommand to the wiki page for its area: `wiki/levels.md` for
   levels and currencies, `wiki/editor.md` for the editor and textures (see
   [`wiki-sync-rules.md`](../../docs/wiki-sync-rules.md)).
