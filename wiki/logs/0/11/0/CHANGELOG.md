# Changelog — 0.11.0

**Released:** 2026-12-23

A smaller MCPass. The code it shared with other MCEngine family plugins now comes from the
MCLibs plugin, failed storage calls are reported instead of hidden, and buying levels is safe
against double clicks and failed payments.

## Changed

- MCPass needs the MCLibs plugin, 0.1.0 or newer.
- MCAgents and MCEconomy stay optional. The AI tools need MCAgents 7.0.0 or newer, and pass
  levels need MCEconomy 3.0.0 or newer.
- When storage cannot be read, commands and menus say so. Before, the player saw an empty
  list.
- A `central_server.url` that is not an HTTP address stops the plugin at startup.
- For plugin developers: every storage call that did not work completes its future
  exceptionally, reads included. `Account` and `AccountTypes` are now the MCLibs classes in
  `io.github.mcengine.mclibs.api.account`. The plugin class on every server is
  `io.github.mcbelith.mcpass.bukkit.MCPassPlugin`. `PassProvider.compareAndSetLevel` has no
  default implementation.
- The build uses `io.github.mcengine.build-logic` 0.3.0 from the Gradle Plugin Portal.

## Removed

- The upgrade of SQL tables written before 0.8.0.
- Library methods and classes: `getCachedActivePass` (use `getActivePass`), `AccountResolver`
  and `AccountLookup` (use `Account.player(uuid)`), the `Account`, `AccountTypes`,
  `SharedAccounts`, `Schedulers`, `PlatformScheduler` and `SkullTextures` copies (use the
  MCLibs classes), and `AbstractMCPassPlugin` (use `MCPassPlugin`).
- The SpigotMC, PaperMC and Folia modules of the build. Only the universal jar was ever
  released.

## Fixed

- On MongoDB and the central server, an item page that could not be saved was reported as
  saved. On the central server, so was a pass that could not be created.
- When a stored item page could not be read, the editor showed it as empty, and saving
  replaced the stored items.
- Right-clicking a pass head in the air did nothing. Only a click on a block activated it.
- A pass head given to a player with a full inventory was lost. It now drops at their feet.
- Clicking `/pass unlock` twice while the first payment was still running could leave two
  levels for one price.
- A purchase that failed because storage or MCEconomy did not work answered "You need 0  for
  the next level". It now says that the level could not be bought, and the log has the cause.
- Stopping the server could lose writes that were still running. It now waits for them.
- On a server running in Turkish, pass ids and subcommands with an `I` were not recognized.

## Upgrading

1. Install MCLibs 0.1.0 or newer. MCPass does not load without it.
2. If you use the AI tools, install MCAgents 7.0.0 or newer. If passes sell levels, install
   MCEconomy 3.0.0 or newer.
3. If your SQL database was last used by a version before 0.8.0, start MCPass 0.10.0 once
   first. It adds the level columns.
4. Replace the MCPass jar and restart. Tables, commands, permission nodes and `config.yml`
   are unchanged.
5. Plugins built against MCPass: use the 0.11.0 libraries, add
   `io.github.mcengine:plugin-libs-api:0.1.0`, use the replacements above, and handle failed
   futures.
