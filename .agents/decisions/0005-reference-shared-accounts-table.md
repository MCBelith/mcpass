---
name: 0005 Reference the Shared Accounts Table
description: mcpass_accounts keeps its own rows and references the shared accounts table with ON DELETE CASCADE, created from canonical SQL files.
tags:
  - agents/decision
date: 2026-11-15
status: accepted
related:
  - "[[account-model]]"
---

# 0005 Reference the Shared Accounts Table

> [!note] Changed since
> The statement now comes from MCLibs, see [[0006-shared-code-from-mclibs]]. The rest stands.

## Context

MCMultiverse, MCRealm and other account-keyed plugins share one `accounts` table on the same database.

## Decision

Every SQL backend creates `accounts` from `common/src/main/resources/schema/accounts/{dialect}.sql` byte for byte, pinned by `SharedAccountsTest`. `mcpass_accounts` is not replaced: it gains a composite foreign key onto `accounts (account_type, account_uuid)` with `ON DELETE CASCADE`. MongoDB inserts the account document into an `accounts` collection. The central backend is unchanged.

## Consequences

- The account row must be inserted before a pass is first written (`AbstractSqlDB`).
- The canonical SQL files must never be edited in this repository.

## Evidence

- `common/src/main/java/io/github/mcbelith/mcpass/common/db/SharedAccounts.java`
- [[2026-11-15-shared-accounts]]
