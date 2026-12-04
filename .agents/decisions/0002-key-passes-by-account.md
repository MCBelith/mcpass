---
name: 0002 Key Passes by Account Type and UUID
description: Every pass row and API call is keyed by the pair (account_type, account_uuid) instead of a bare UUID.
tags:
  - agents/decision
date: 2026-11-08
status: accepted
related:
  - "[[account-model]]"
---

# 0002 Key Passes by Account Type and UUID

## Context

Passes were keyed by a single identity UUID, which could not express different kinds of owner.

## Decision

`api` models an owner as `Account(type, uuid)`. `PassProvider`, `IMCPassDB` and `MCPass` take and return `Account`, and every backend keys `mcpass_accounts` by `(account_type, account_uuid, mcpass_id)`.

## Consequences

- The `api` contract broke at 0.6.0.
- The key matches the one MCEconomy uses for wallets, so a pass account pays from the matching wallet.

## Evidence

- `api/src/main/java/io/github/mcbelith/mcpass/api/model/`
- [[2026-11-08-mcpass-modernize]] (task 4)
