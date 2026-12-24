# Changelog — 0.13.0

**Released:** 2026-12-24

The central server backend works. Earlier versions called addresses that no central server had.

## Changed

- Built and tested against the Minecraft 26.4 API. The same jar still runs on 26.3. Folia has no
  26.4 version yet.
- Every library is at its newest release, which removes versions with known vulnerabilities. MCLibs
  now downloads the database drivers for every plugin.
- `database.type: central` calls `/api/mcpass` and needs `MCEngine/server-axum` 1.0.0 or newer.

## Fixed

- A central server that does not know MCPass is reported in the console at start. MCPass no longer
  treats it as a server without passes.

## Upgrading

1. Replace the MCPass jar, update MCLibs to 0.4.0 or newer, and restart. Tables, commands, permission nodes and `config.yml` are
   unchanged.
2. With `database.type: central`: update the central server to 1.0.0 or newer first, and set
   `central_server.token` to its `MCCENTRAL_SERVER_API_KEY`.
