---
name: 2026-11-14 Profession Wearing
description: Task record for MCPass 0.9.0, every pass owned by the player account, the MCIdentity bridge removed, and the pre 0.6.0 identity_uuid migration deleted.
tags:
  - agents/history
  - area/release
date: 2026-11-14
---

# 2026-11-14 Profession Wearing

**Status:** done

*Opened on project version 0.8.0; closed on 0.9.0.*

## Goal

MCIdentity 5.0.0 replaced identities with profession wearing: one character per player
UUID, wearing one profession at a time. It no longer has identity sessions or the
equip and unequip events MCPass read, so the identity account cannot be bound any more.
Every pass is owned by the player account.

## Objective

* Every owner is `account_type = player`, `account_uuid` = the player UUID; the
  `(account_type, account_uuid)` pair stays in every table, contract and API.
* `AccountResolver` binds `players()` only; `identities`, `unavailable`, `IdentitySource`,
  `Account.identity`, `AccountTypes.IDENTITY` and the `bukkit/identity` package are removed.
* The active pass cache is warmed on join and evicted on quit, in place of the identity
  equip and unequip events.
* Pass heads are tagged `player`; an untagged head counts as `player`.
* The pre 0.6.0 `identity_uuid` migration is deleted on every backend.
* `softdepend` drops MCIdentity.
* Local tests pass; the chain merges in order and Publish and Release are green.

## Decisions taken while the owner was away

| Question | Choice |
|---|---|
| Keep an MCIdentity bridge | No. MCPass never used the profession, so nothing is left to read. |
| Legacy `identity_uuid` rows | Not migrated. Nothing is in production, so the migration code goes. |
| Version | `0.9.0`: a pre 1.0 breaking change bumps the minor. |

## Tasks

| # | Title | Branch | PR |
|---|---|---|---|
| 1 | Task record | `plan/profession-wearing` | #21 |
| 2 | Own passes by the player | `refactor/profession-wearing` | #22 |
| 3 | Release | `release/0.9.0` | #23 |

## Progress

### Task 1, plan/profession-wearing

* Added this record.
* Next: task 2 removes the identity account.

### Task 2, refactor/profession-wearing

* `refactor(db)` deletes the pre 0.6.0 `identity_uuid` migration on SQLite, MySQL,
  PostgreSQL and MongoDB, with its test and config note.
* `refactor(account)` binds `AccountResolver.players()` only, removes the identity
  account and the `bukkit/identity` package, warms the active pass cache on join and
  evicts it on quit, tags pass heads `player`, and drops MCIdentity from `softdepend`.
* README, INDEX.md and the wiki pages describe passes owned by the player account.
* Local checks: `common` 32 and `tools` 11 tests pass.
* The level columns are still added in place by `addLevelColumns`, because the
  `CREATE TABLE` statements do not carry them; folding them in is a follow up.
* Next: task 3 cuts `0.9.0`.

### Task 3, release/0.9.0

* Set `project-version` to `0.9.0` and added `wiki/logs/0/9/0/CHANGELOG.md` with its INDEX.md row.
