---
name: profession-wearing
description: Task record for MCPass 0.9.0, every pass owned by the player account, the MCIdentity bridge removed, and the pre 0.6.0 identity_uuid migration deleted.
---

# Profession wearing

**Status:** in progress

*Opened on project version 0.8.0.*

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
| 1 | Task record | `plan/profession-wearing` | |
| 2 | Own passes by the player | `refactor/profession-wearing` | |
| 3 | Release | `release/0.9.0` | |

## Progress

### Task 1, plan/profession-wearing

* Added this record.
* Next: task 2 removes the identity account.
