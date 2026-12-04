---
name: 0004 Own Every Pass by the Player Account
description: Every pass belongs to the player account keyed by the player UUID; the MCIdentity identity account and bridge were removed.
tags:
  - agents/decision
date: 2026-11-14
status: accepted
related:
  - "[[account-model]]"
  - "[[0002-key-passes-by-account]]"
---

# 0004 Own Every Pass by the Player Account

## Context

MCIdentity 5.0.0 removed the identity sessions and equip events MCPass read to bind `identity` accounts.

## Decision

`AccountResolver.players()` is the only binding. The `identity` account type, `IdentitySource`, the `bukkit/identity` package, the MCIdentity soft dependency and the pre 0.6.0 `identity_uuid` migration were removed. The `(account_type, account_uuid)` key from [[0002-key-passes-by-account]] stays.

## Consequences

- MCPass never reads MCIdentity; the profession a player wears never changes the owner.
- Legacy `identity_uuid` rows are not migrated.

## Evidence

- `common/src/main/java/io/github/mcbelith/mcpass/common/account/`
- [[2026-11-14-profession-wearing]]
