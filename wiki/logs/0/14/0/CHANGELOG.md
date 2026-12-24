# Changelog: 0.14.0

**Released:** 2026-12-24

MCPass can tell you when a newer version exists.

## Added

- `/mcpass version check` tells you whether a newer version of MCPass exists. It needs
  `mcpass.version`, which operators have by default.
- MCPass makes the same check once after every server start and writes the result to the server
  log.

## Changed

- Needs MCLibs 0.5.0 or newer.

## Upgrading

Update MCLibs to 0.5.0 or newer together with MCPass, then restart. Data and existing commands and
permissions did not change. `config.yml` did not change.
