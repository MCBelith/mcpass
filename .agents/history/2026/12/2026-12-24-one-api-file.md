---
name: 2026-12-24 One API File
description: Task record for making MCPassProvider the whole API of MCPass.
tags:
  - agents/history
  - area/architecture
date: 2026-12-24
---

# One API File

**Status:** done on `refactor/provider-api`, not merged

## Goal

One class holds the whole API, per [[0008-one-api-file]].

## Changes

- `PassProvider` removed; `IMCPassDB` declares the account operations itself.
- `MCPassProvider` is final, has no static instance, and is registered with Bukkit's services manager. New: `describeLevel`, `buyNextLevel`, `isEconomyAvailable`, `hasCurrency`. Removed: `instance`, `hasDatabase`, `shutdown`.
- Logic moved to `PassCodes`, `PassActivation`, `PassCurrencySaver`. `PassLevelService` works on `IMCPassDB`; its purchase steps are unchanged.
- `DESIGN.md` was not changed: it describes only the look of documentation sites.
