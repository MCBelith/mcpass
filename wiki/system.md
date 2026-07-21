# System Architecture

[← Back to README](../README.md)

This document describes how **MCPass** is structured: its Gradle modules, the
dependency rules between them, the storage abstraction, and how the platform
entry points fit together. For the public integration surface see
[Developer API Usage](api.md).

**Contents**

1. [Architectural overview](#1-architectural-overview)
2. [Modules](#2-modules)
3. [Dependency rules](#3-dependency-rules)
4. [Storage layer](#4-storage-layer)
5. [Data model](#5-data-model)
6. [Bukkit platform layer](#6-bukkit-platform-layer)
7. [Platform entry points](#7-platform-entry-points)
8. [Execution model](#8-execution-model)

---

## 1. Architectural overview

The plugin is a **Gradle multi project** build defined in `settings.gradle`
(`rootProject.name = mcpass`). All packages sit under
`io.github.mcbelith.mcpass`. The design separates pure Java contracts and data
handling from platform specific code:

```
api        pure Java contracts (interfaces + models, no implementation)
  ▲
common     cross platform data layer (storage backends, provider, manager)
  ▲
bukkit     shared Bukkit platform core (lifecycle, command, listeners, GUI)
  ▲          └── the only module that depends on MCIdentity
platforms  spigotmc | papermc | foliamc | engine entry points
```

Higher modules depend on lower ones, never the reverse. The pure Java modules
(`api`, `common`) never import a platform type and are unit tested without a
server.

---

## 2. Modules

### `api` — [`api/`](../api/)

Pure Java contracts: interfaces and models only.

- `api` — `PassProvider`, the service contract.
- `api/model` — `MCPass`, the pass record.
- `api/db` — `IMCPassDB`, the persistence contract.

### `common` — [`common/`](../common/)

The cross platform data layer with selectable storage backends.

- `common` — `MCPassProvider` (the `IMCPassDB` facade plus RAM active-pass cache
  sync) and `MCPassManager` (the `database.type` backend factory and cached
  active-pass state).
- `common/model` — `SimpleMCPass`, the immutable pass value returned by every
  backend.
- `common/central` — `MCPassCentralServer`, the `IMCPassDB` implementation that
  calls the central REST server over a pooled `HttpClient`.
- `common/db` — `AbstractSqlDB` (shared JDBC query logic) and the `SQLiteDB`,
  `MySQLDB`, `PostgreSQLDB`, and `MongoDB` backends.

### `bukkit` — [`bukkit/`](../bukkit/)

The shared Bukkit platform core reused by every entry point, and the only module
that consumes MCIdentity (see [Bukkit platform layer](#6-bukkit-platform-layer)).

### `platforms` — [`platforms/`](../platforms/)

The four concrete plugin entry points (see
[Platform entry points](#7-platform-entry-points)).

---

## 3. Dependency rules

- `api` and `common` are pure Java and must never import a Bukkit, platform, or
  MCIdentity type; they can be unit tested without a server.
- Platform code lives only in `bukkit` and the `platforms:*` modules.
- **MCIdentity is consumed only from `bukkit`** (as a `compileOnly` dependency),
  where the active identity UUID is resolved and pass data is bound to it. The
  data layer stays independent of MCIdentity.
- Every storage backend implements the same `IMCPassDB` contract from `api`, so
  gameplay code never knows which storage is active.

---

## 4. Storage layer

Storage is selected with `database.type` in `config.yml` and hidden behind the
`IMCPassDB` contract:

- `SQLiteDB`, `MySQLDB`, and `PostgreSQLDB` share their query logic through
  `AbstractSqlDB` and differ only in schema DDL, insert-ignore, and the clamped
  point-add dialect.
- `MongoDB` stores each pass as one document in the `mcpass` collection, keyed by
  a unique `(identity_uuid, mcpass_id)` index.
- `MCPassCentralServer` implements the same contract by sending asynchronous JSON
  requests over one pooled HTTP client, carrying the bearer token from
  `central_server.token`.

The SQLite schema matches the central server's, so a database file can move
between a game server and a central deployment. The single-active-pass rule is
enforced in `setActivePass`, which deactivates every other pass in one
transaction before activating the target.

---

## 5. Data model

All backends persist the same `mcpass` table (or its document equivalent):

| Column | Type | Purpose |
|---|---|---|
| `id` | BIGINT AUTO_INCREMENT PRIMARY KEY | Row id. |
| `identity_uuid` | VARCHAR(36) NOT NULL | The owning identity UUID. |
| `mcpass_id` | VARCHAR(255) NOT NULL | The pass definition code. |
| `is_active` | BOOLEAN NOT NULL DEFAULT FALSE | Whether this is the active pass. |
| `points` | INT NOT NULL DEFAULT 0 | Progress points (never below zero). |
| `time_end` | TIMESTAMP NULL DEFAULT NULL | Expiry, or null for none. |
| `created_at` | TIMESTAMP DEFAULT CURRENT_TIMESTAMP | Creation time. |
| `updated_at` | TIMESTAMP (ON UPDATE CURRENT_TIMESTAMP) | Last update time. |

A `UNIQUE (identity_uuid, mcpass_id)` constraint makes ownership idempotent and
keys the per-identity isolation.

---

## 6. Bukkit platform layer

The `bukkit` module holds everything that touches the server API:

- `bukkit` — `AbstractMCPassPlugin`, the enable/disable lifecycle, config
  loading, and database wiring.
- `bukkit/commands` (+ `tabcompleter`) — the `/mcpass` command and its
  completion.
- `bukkit/listeners` — pass activation on a Player Head right-click, the
  MCIdentity equip/unequip cache sync, and the read-only GUI click handler.
- `bukkit/gui` — the multi-tier pass menus (`PassGuiService`, `PassGuiHolder`,
  `PassGuiType`) with dynamic sizing, pagination, black-glass fillers, and the
  config-driven texture resolver (`PassTextureConfig`).
- `bukkit/scheduler` — the `PlatformScheduler` abstraction and `Schedulers`
  registry that lets shared code schedule work without knowing the platform.
- `bukkit/util` — the pass head item helper and the skull texture helper.

MCIdentity is used here in exactly three places: reading the active identity via
`MCIdentityProvider`, and reacting to `MCIdentityEquipEvent` /
`MCIdentityUnequipEvent` to keep the RAM active-pass cache in sync.

---

## 7. Platform entry points

Each module in `platforms/` supplies a concrete plugin class extending the
`bukkit` core, plus its own `plugin.yml` and `config.yml`:

| Module | Path | Purpose |
|---|---|---|
| `platforms:spigotmc` | [`platforms/spigotmc/`](../platforms/spigotmc/) | SpigotMC entry point (Bukkit scheduler). |
| `platforms:papermc` | [`platforms/papermc/`](../platforms/papermc/) | PaperMC entry point (Bukkit scheduler). |
| `platforms:foliamc` | [`platforms/foliamc/`](../platforms/foliamc/) | Folia entry point plus its regionized scheduler. |
| `platforms:engine` | [`platforms/engine/`](../platforms/engine/) | Universal entry point. `MCPassEnginePlugin` detects the running server at enable time and installs the matching scheduler, so one shaded jar supports all three. |

The `PlatformScheduler` abstraction is what lets Folia's region and async
schedulers slot in without changing shared code.

---

## 8. Execution model

- **Asynchronous storage.** Every storage operation runs off the main game
  thread on a dedicated worker pool, so the game thread is never blocked.
- **RAM caching.** The active pass per identity is cached in memory by
  `MCPassManager` and refreshed on identity equip and on activation.
- **Safe fallbacks.** Failed reads resolve to empty results or `false` and are
  logged, so a storage failure degrades gracefully instead of crashing gameplay.
- **Retry initialization.** Schema initialization retries every ten seconds
  until it succeeds, so a briefly unreachable database only delays startup.
