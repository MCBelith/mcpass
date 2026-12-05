---
name: 2026-11-15 Shared Accounts
description: Task record for MCPass 0.10.0, every pass row keyed to the shared accounts table and MCMultiverse and MCRealm added as soft dependencies.
tags:
  - agents/history
  - area/release
date: 2026-11-15
---

# 2026-11-15 Shared Accounts

**Status:** done

*Opened on project version 0.9.0; closed on 0.10.0.*

## Goal

MCMultiverse and MCRealm create a shared `accounts` table that every account-keyed plugin
on the same database can point at. MCPass keys every pass by `(account_type, account_uuid)`,
so its pass rows reference `accounts`, and MCPass loads after MCMultiverse and MCRealm when
they are installed.

## Objective

* Every SQL backend creates `accounts` with the canonical statement for its dialect, byte
  for byte, and a unit test pins each statement's SHA-256.
* `mcpass_accounts` keeps its own columns and gains a composite foreign key to
  `accounts (account_type, account_uuid)`, with the shared column types: `TEXT` on SQLite,
  `VARCHAR(50)`/`VARCHAR(36)` on MySQL, `VARCHAR(50)`/`UUID` on PostgreSQL.
* The account row is inserted if missing before a pass is first written for an account.
* The MongoDB backend inserts the account into an `accounts` collection.
* The central backend is untouched: the server owns its schema.
* Every `plugin.yml` soft depends on MCMultiverse and MCRealm as well as MCAgents and
  MCEconomy.
* No migration and no legacy table: nothing is in production yet. No `account_property`.

## Decisions taken while the owner was away

| Question | Choice |
|---|---|
| Replace `mcpass_accounts` with `accounts` | No. It is not a registry of accounts: each row is one pass an account owns, with `mcpass_id`, `is_active`, `points`, `time_end` and `level`. It keeps its name and references `accounts`. |
| `ON DELETE` of the new foreign key | `CASCADE`: a pass has no meaning without its account. |
| PostgreSQL `UUID` binding | `AbstractSqlDB` binds the account UUID through a dialect hook; PostgreSQL binds a `java.util.UUID`. |
| MongoDB account document | Same shape as MCEconomy's: `_id` `{type}_{uuid}`, `account_type`, `account_uuid`, and ISO-8601 `created_at` and `updated_at`, inserted only when missing. |
| Version | `0.10.0`: the schema changes, the public API does not. |

## Tasks

| # | Title | Branch | PR |
|---|---|---|---|
| 1 | Task record | `plan/shared-accounts` | #24 |
| 2 | Key passes to the shared accounts table | `feat/shared-accounts` | #25 |
| 3 | Soft depend on MCMultiverse and MCRealm | `chore/softdepend-universe` | #26 |
| 4 | Release | `release/0.10.0` | #27 |

## Progress

### Task 1, plan/shared-accounts

* Added this record.
* Next: task 2 adds the shared table and the foreign key.

### Task 2, feat/shared-accounts

* `SharedAccounts` reads the canonical statement of each dialect from
  `common/src/main/resources/schema/accounts/`; `AbstractSqlDB` runs it before the pass
  schema and inserts the account before `createPass`.
* `mcpass_accounts` keeps its columns, takes the shared account column types and
  references `accounts` with `ON DELETE CASCADE`; PostgreSQL binds the UUID natively
  through `bindAccountUuid`; SQLite connects with `foreign_keys=true`.
* MongoDB inserts the account document into `accounts` before a pass is created.
* Tests: `SharedAccountsTest` (SHA-256 pins) and `SQLiteSharedAccountsTest`; 50 tests pass.
* Docs: `wiki/system.md` storage and data model, INDEX.md.
* Next: task 3 adds the soft dependencies.

### Task 3, chore/softdepend-universe

* Every `plugin.yml` soft depends on `[MCAgents, MCEconomy, MCMultiverse, MCRealm]`, and
  `wiki/requirements.md` names both new soft dependencies.
* Next: task 4 cuts `0.10.0`.

### Task 4, release/0.10.0

* Set `project-version` to `0.10.0` and added `wiki/logs/0/10/0/CHANGELOG.md` with its INDEX.md row.
