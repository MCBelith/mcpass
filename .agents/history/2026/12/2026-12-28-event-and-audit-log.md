---
name: Event and Audit Log
description: MCPass writes its changes to the event and audit log of MCLibs.
tags:
  - agents/history
date: 2026-12-28
---

# Event and Audit Log

The owner asked for a detailed log in every plugin, as MCMultiverse and MCRealm have one.

- `PluginLogs.enable` of MCLibs 0.14.0 records commands, menus, warnings, the start and the stop, and adds `/mcpass log`, behind `mcpass.log`.
- `PassLogEntries` says for each call of `IMCPassDB` what it changed. The lifecycle opens the storage through `PluginLogs.of(plugin).observe(...)`, so no caller has to write an entry.
- `PassLevelService` writes every purchase of a level with its result.
- MCLibs 0.14.0 is needed now.

## Tests

- `PassLogEntriesTest` calls the storage and compares every entry, and fails when a secret reaches one.
- The descriptor tests know the new node.

## Verification

- `./gradlew build` passed on 2026-12-28. Not run on a live server.
