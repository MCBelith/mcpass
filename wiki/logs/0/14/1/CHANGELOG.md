# Changelog: 0.14.1

**Released:** 2026-12-24

This release only changes how MCPass is built. The jar has the same contents as 0.14.0.

## Changed

- The files `plugin.yml` and `config.yml` are in the `bukkit` module, which now builds the jar. The
  `platforms/engine` module is gone.

## Upgrading

Replace the jar and restart. Data, configuration, commands and permissions did not change.
