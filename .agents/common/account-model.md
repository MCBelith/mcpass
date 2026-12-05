---
name: Account Model
description: How MCPass keys every pass to an account in the shared accounts table, and which tables MCPass owns.
tags:
  - agents/domain
  - area/common/account
related:
  - "[[host-bridges]]"
  - "[[0002-key-passes-by-account]]"
  - "[[0005-reference-shared-accounts-table]]"
source-paths:
  - common/src/main/java/io/github/mcbelith/mcpass/common/account/
  - common/src/main/java/io/github/mcbelith/mcpass/common/db/
  - common/src/main/resources/schema/accounts/
updated: 2026-12-04
---

# Account Model

Every MCPass pass row belongs to an account in the shared `accounts` table; this file owns the account key and the table layout.

## Who owns a pass

Every pass belongs to an account, `(account_type, account_uuid)`.
`AccountResolver.players()` is the only binding: each player owns their passes
through the `player` account keyed by their own UUID. MCPass does not read
MCIdentity, and the profession a player wears never changes the owner. Account
types are constants in `AccountTypes`; never hardcode one in new code.

## Tables

| Table | Owner | Key |
|---|---|---|
| `accounts` | Shared with MCMultiverse, MCRealm and other account-keyed plugins | `(account_type, account_uuid)` |
| `mcpass_accounts` | MCPass | `id`; unique `(account_type, account_uuid, mcpass_id)`; foreign key onto `accounts` with `ON DELETE CASCADE` |
| `mcpass_id` | MCPass | `id` (the pass definition, with `head_texture`) |
| `mcpass_items` | MCPass | unique `(pass_id, "index")`; `contents` holds a page of reward items |

## Rules

* `accounts` is created from the canonical file
  `common/src/main/resources/schema/accounts/{dialect}.sql`, byte for byte.
  `SharedAccountsTest` pins each file's SHA-256. Never edit those files or build
  the statement in Java.
* `AbstractSqlDB` inserts the account row before a pass is first written.
* MCPass never creates `account_property`; it belongs to MCMultiverse and MCRealm.
* MCEconomy keys wallets the same way, so a pass account pays from the matching
  wallet (see [[host-bridges]]).
