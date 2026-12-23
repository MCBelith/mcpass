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
  - common/src/main/java/io/github/mcbelith/mcpass/common/db/
updated: 2026-12-22
---

# Account Model

Every MCPass pass row belongs to an account in the shared `accounts` table; this file owns the account key and the table layout.

## Who owns a pass

Every pass belongs to an account, `(account_type, account_uuid)`.
Each player owns their passes through `Account.player(uuid)`, the `player`
account keyed by their own UUID. MCPass does not read MCIdentity, and the
profession a player wears never changes the owner. `Account` and `AccountTypes`
come from MCLibs; never hardcode an account type in new code.

## Tables

| Table | Owner | Key |
|---|---|---|
| `accounts` | Shared with MCMultiverse, MCRealm and other account-keyed plugins | `(account_type, account_uuid)` |
| `mcpass_accounts` | MCPass | `id`; unique `(account_type, account_uuid, mcpass_id)`; foreign key onto `accounts` with `ON DELETE CASCADE` |
| `mcpass_id` | MCPass | `id` (the pass definition, with `head_texture`) |
| `mcpass_items` | MCPass | unique `(pass_id, "index")`; `contents` holds a page of reward items |

## Rules

* `accounts` is created and filled only through `SharedAccounts` of MCLibs, which
  every plugin that shares the table uses. Never write its statement here.
* `SqlDialect` holds the statements of the three tables MCPass owns.
* `AbstractSqlDB` inserts the account row before a pass is first written.
* MCPass never creates `account_property`; it belongs to MCMultiverse and MCRealm.
* MCEconomy keys wallets the same way, so a pass account pays from the matching
  wallet (see [[host-bridges]]).
