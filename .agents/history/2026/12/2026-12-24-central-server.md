---
name: 2026-12-24 Central Server
description: Task record for moving the MCPass central client to the routes of the MCEngine central server.
tags:
  - agents/history
date: 2026-12-24
---

# Central Server

**Status:** done on branch `feat/central-server`

## Changes

- `MCPassCentralServer` calls `/api/mcpass/...` instead of `/v1/...`, see [[0009-central-routes-under-api-mcpass]].
- A server without the MCPass routes is reported at start instead of being read as an empty one.
- `MCPassCentralServerTest` checks every path, body and reply field against a local HTTP server.
- The docs name `MCEngine/server-axum` 1.0.0 and `MCCENTRAL_SERVER_API_KEY`. Removed the claim that a SQLite file can move to the central server.

## Verification

- `./gradlew test build` passed. Not run against a real central server: the routes were still being written.
