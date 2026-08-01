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
  ▲          └── the only module that talks to MCIdentity (reflectively)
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
- `api/model` — `MCPass`, the owned pass record, and `MCPassDefinition`, the
  global pass definition (head texture and editor items).
- `api/db` — `IMCPassDB`, the persistence contract.

### `common` — [`common/`](../common/)

The cross platform data layer with selectable storage backends.

- `common` — `MCPassProvider` (the `IMCPassDB` facade plus RAM active-pass cache
  sync) and `MCPassManager` (the `database.type` backend factory and cached
  active-pass state).
- `common/model` — `SimpleMCPass` and `SimpleMCPassDefinition`, the immutable
  pass and definition values returned by every backend.
- `common/central` — `MCPassCentralServer`, the `IMCPassDB` implementation that
  calls the central REST server over a pooled `HttpClient`.
- `common/db` — `AbstractSqlDB` (shared JDBC query logic) and the `SQLiteDB`,
  `MySQLDB`, `PostgreSQLDB`, and `MongoDB` backends.
- `common/cache` — `PassPageMemory`, the reference-counted, time-limited store
  that keeps only the editor item page an operator is viewing (and for a window
  after they leave) in memory.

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
- **MCIdentity is consumed only from `bukkit`**, and only through the
  `bukkit/identity` package, where the active identity UUID is resolved and pass
  data is bound to it. It is **not** a build dependency of any module: the bridge
  binds `MethodHandle`s to the running MCIdentity plugin at enable time, so the
  project compiles with no MCIdentity artifact and no authenticated package
  registry. The data layer stays independent of MCIdentity either way.
- Every storage backend implements the same `IMCPassDB` contract from `api`, so
  gameplay code never knows which storage is active.

---

## 4. Storage layer

Storage is selected with `database.type` in `config.yml` and hidden behind the
`IMCPassDB` contract:

- `SQLiteDB`, `MySQLDB`, and `PostgreSQLDB` share their query logic through
  `AbstractSqlDB` and differ only in schema DDL, insert-ignore, and the clamped
  point-add dialect.
- `MongoDB` stores each pass as one document in the `mcpass_accounts` collection,
  keyed by a unique `(identity_uuid, mcpass_id)` index, with pass definitions in
  `mcpass_id` and editor item pages in `mcpass_items`.
- `MCPassCentralServer` implements the same contract by sending asynchronous JSON
  requests over one pooled HTTP client, carrying the bearer token from
  `central_server.token`.

The SQLite schema matches the central server's, so a database file can move
between a game server and a central deployment. The single-active-pass rule is
enforced in `setActivePass`, which deactivates every other pass in one
transaction before activating the target.

---

## 5. Data model

### `mcpass_accounts` — pass ownership

Ownership rows (formerly the `mcpass` table). Beyond the identity binding it now
carries generalized account columns, so ownership can describe an identity, a
world, a guild, or a clan while the plugin's own code path always writes
`account_type = "identity"`.

| Column | Type | Purpose |
|---|---|---|
| `id` | BIGINT AUTO_INCREMENT PRIMARY KEY | Row id. |
| `identity_uuid` | VARCHAR(36) NOT NULL | The owning identity UUID. |
| `mcpass_id` | VARCHAR(255) NOT NULL | The pass definition code. |
| `account_type` | VARCHAR(64) NOT NULL DEFAULT 'identity' | Account kind (`identity`, or a custom type such as world/guild/clan). |
| `account_uuid` | VARCHAR(36) | The account UUID; equal to `identity_uuid` for identity accounts. |
| `is_active` | BOOLEAN NOT NULL DEFAULT FALSE | Whether this is the active pass. |
| `points` | INT NOT NULL DEFAULT 0 | Progress points (never below zero). |
| `time_end` | TIMESTAMP NULL DEFAULT NULL | Expiry, or null for none. |
| `created_at` | TIMESTAMP DEFAULT CURRENT_TIMESTAMP | Creation time. |
| `updated_at` | TIMESTAMP (ON UPDATE CURRENT_TIMESTAMP) | Last update time. |

A `UNIQUE (identity_uuid, mcpass_id)` constraint makes ownership idempotent and
keys the per-identity isolation.

### `mcpass_id` — pass definitions

One row per pass, holding the head texture shown in the menus (a Base64
profile-property value that replaced the old `texture:` config section).

| Column | Type | Purpose |
|---|---|---|
| `id` | VARCHAR(255) PRIMARY KEY | The pass id (its name). |
| `head_texture` | TEXT NOT NULL | Base64 head texture; blank for a plain head. |
| `created_at` | TIMESTAMP DEFAULT CURRENT_TIMESTAMP | Creation time. |
| `updated_at` | TIMESTAMP | Last update time. |

### `mcpass_items` — editor item pages

The item layouts laid out in the in-game editor, one row per page so a pass can
hold several pages of items. `contents` is the Base64 serialization of the
page's 45-slot canvas, preserving each item's exact slot.

| Column | Type | Purpose |
|---|---|---|
| `pass_id` | VARCHAR(255) NOT NULL → `mcpass_id(id)` | The owning pass. |
| `index` | INT NOT NULL DEFAULT 1 | The one-based page index. |
| `contents` | TEXT | Base64 item layout for the page. |
| `created_at` | TIMESTAMP DEFAULT CURRENT_TIMESTAMP | Creation time. |
| `updated_at` | TIMESTAMP | Last update time. |

A `UNIQUE (pass_id, index)` constraint keys each page so saving replaces it in
place. `index` is a reserved word in some dialects, so it is quoted (backticks on
MySQL, double quotes on SQLite and PostgreSQL).

---

## 6. Bukkit platform layer

The `bukkit` module holds everything that touches the server API:

- `bukkit` — `AbstractMCPassPlugin`, the enable/disable lifecycle, config
  loading, database wiring, and the ticker that evicts expired editor pages from
  `PassPageMemory`.
- `bukkit/commands` (+ `tabcompleter`) — the `/mcpass` command and its
  completion.
- `bukkit/listeners` — pass activation on a Player Head right-click (reading the
  head's `mcpass_id` and `account_type` from its PDC), the MCIdentity
  equip/unequip cache sync, the read-only GUI click handler, and the editor
  click/drag/close handler (`PassEditorListener`, whose close release drives the
  page's in-memory countdown).
- `bukkit/gui` — the two fixed six-row player menus (`PassGuiService`,
  `PassGuiHolder`, `PassGuiType`): Available (with the active pass at slot 49 and
  an Unavailable button at slot 53) and Unavailable, both paginated with the page
  number in the title; the database-backed head resolver (`PassHeadResolver`)
  that replaced the config texture section; and the two-tier item editor
  (`PassEditorService`, `PassSelectionHolder`, `PassEditorHolder`, shared
  `GuiItems`). The editor control bar centers the page arrows (slots 48 and 50,
  shown only when a page exists to turn to) around a Set Custom Head button
  (slot 49) that copies a held player head's texture onto the pass, with an
  in-memory countdown clock at slot 45; the editor loads only the open page and
  retains it through `PassPageMemory`.
- `bukkit/scheduler` — the `PlatformScheduler` abstraction and `Schedulers`
  registry that lets shared code schedule work without knowing the platform.
- `bukkit/util` — the pass head item helper, the skull texture helper, and the
  `InventorySerialization` Base64 item codec used by the editor.

- `bukkit/identity` — the MCIdentity boundary: `MCIdentityBridge` and the local
  `ActiveIdentity` model.

MCIdentity is used here in exactly three places, all of them behind
`MCIdentityBridge`: reading the active identity from MCIdentity's RAM session
cache, and reacting to `MCIdentityEquipEvent` / `MCIdentityUnequipEvent` to keep
the RAM active-pass cache in sync.

None of those three name an MCIdentity type at compile time. The bridge binds
`MethodHandle`s — chosen over `java.lang.reflect.Method` because these calls sit
on hot paths and a bound handle invokes at close to direct-call speed — against
`MCIdentityProvider.hasDatabase`, `MCIdentityManager.getSession`,
`ActiveIdentitySession.identityUuid` / `identityKey`, and
`IdentityKey.getProfessionCode`. The two events cannot be `@EventHandler`
methods, since that would put their types in a method signature, so they are
registered through `PluginManager.registerEvent` with a class resolved by
`Class.forName` and an executor that reads the identity UUID through a handle.
Identity resolution is now synchronous: the session cache is RAM only, so a pass
head right-click or menu open no longer waits on a database round trip.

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
