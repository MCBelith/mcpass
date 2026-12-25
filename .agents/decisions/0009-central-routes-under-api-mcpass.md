---
name: 0009 Central Routes Under /api/mcpass
description: The central backend calls /api/mcpass on MCEngine/server-axum 1.0.0 or newer, and reads a 404 for the list of definitions as a server without MCPass.
tags:
  - agents/decision
date: 2026-12-24
status: accepted
related:
  - "[[module-layout]]"
  - "[[plugin-descriptors]]"
---

# 0009 Central Routes Under /api/mcpass

## Context

`MCPassCentralServer` called `/v1/...`, which no released central server served for MCPass. The central server keeps one prefix per plugin.

## Decision

- Every path keeps its shape and starts with `/api/mcpass`. There is no fallback to `/v1`.
- The token is an issued key of the server with the scope `mcpass`, or its `MCCENTRAL_SERVER_API_KEY`.
- `getPassDefinitions` fails on 404. An empty server answers an empty list, so 404 means the server does not know MCPass. `StorageBootstrap` reads the definitions at start, so the owner sees the failure in the log every ten seconds.

## Consequences

- `database.type: central` needs a central server of version 1.0.0 or newer.
- A change of a pass or definition the server does not have fails with 404, while the SQL backends change nothing and complete.
