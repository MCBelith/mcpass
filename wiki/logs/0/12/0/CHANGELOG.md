# Changelog — 0.12.0

**Released:** 2026-12-24

One class is the whole API now. Plugins built against MCPass must change. The plugin behaves the
same as 0.11.1 in game.

## Added

- `MCPassProvider` is registered with Bukkit's services manager while MCPass is enabled.
- For plugin developers: `describeLevel`, `buyNextLevel`, `isEconomyAvailable` and `hasCurrency`.
- Skills for developers of other plugins in the `skills/` folder.

## Changed

- For plugin developers: `MCPassProvider` is a final class, built only by MCPass.

## Removed

- The `PassProvider` interface. `IMCPassDB` declares the storage operations itself.
- `MCPassProvider.instance`, `MCPassProvider.hasDatabase()` and `MCPassProvider.shutdown()`.

## Upgrading

1. Replace the MCPass jar and restart. Tables, commands, permission nodes and `config.yml` are
   unchanged.
2. Plugins built against MCPass: use the 0.12.0 libraries and load the API with
   `getServer().getServicesManager().load(MCPassProvider.class)`.
