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
tools      MCAgents AI tools + reflective adapter (depends on api only)
  ▲
bukkit     shared Bukkit platform core (lifecycle, command, listeners, GUI)
  ▲          └── the only module that talks to MCAgents and MCEconomy (reflectively)
platforms  spigotmc | papermc | foliamc | engine entry points
```

Higher modules depend on lower ones, never the reverse. The pure Java modules
(`api`, `common`, `tools`) never import a platform type and are unit tested without a
server.

---

## 2. Modules

### `api` — [`api/`](../api/)

Pure Java contracts: interfaces and models only.

- `api` — `PassProvider`, the service contract.
- `api/model` — `MCPass`, the owned pass record, `MCPassDefinition`, the
  global pass definition (head texture and editor items), and `Account` /
  `AccountTypes`, the `(account_type, account_uuid)` owner key.
- `api/db` — `IMCPassDB`, the persistence contract.

### `common` — [`common/`](../common/)

The cross platform data layer with selectable storage backends.

- `common` — `MCPassProvider` (the `IMCPassDB` facade plus RAM active-pass cache
  sync) and `MCPassManager` (the `database.type` backend factory and cached
  active-pass state).
- `common/account` — `AccountResolver` and `AccountLookup`: which account owns a
  player's passes (always the player account).
- `common/model` — `SimpleMCPass` and `SimpleMCPassDefinition`, the immutable
  pass and definition values returned by every backend.
- `common/central` — `MCPassCentralServer`, the `IMCPassDB` implementation that
  calls the central REST server over a pooled `HttpClient`.
- `common/db` — `AbstractSqlDB` (shared JDBC query logic) and the `SQLiteDB`,
  `MySQLDB`, `PostgreSQLDB`, and `MongoDB` backends.
- `common/level` — `PassLevelService`, which sells the next level of an account's
  active pass (claim with a compare-and-set, pay, give back on a failed payment),
  `PassEconomy`, the pure-Java port to the economy it pays through, and
  `LevelPurchase`, the outcome.
- `common/cache` — `PassPageMemory`, the reference-counted, time-limited store
  that keeps only the editor item page an operator is viewing (and for a window
  after they leave) in memory.

### `tools` — [`tools/`](../tools/)

The read-only MCAgents AI tools (`mcpass_get_my_passes`,
`mcpass_get_my_active_pass`, `mcpass_list_passes`), the `PassToolPort` they read
through, and `MCAgentsToolAdapter`, which exposes them to MCAgents by
reflection. See [AI tools](ai-tools.md).

### `bukkit` — [`bukkit/`](../bukkit/)

The shared Bukkit platform core reused by every entry point, and the only module
that consumes MCAgents and MCEconomy (see
[Bukkit platform layer](#6-bukkit-platform-layer)).

### `platforms` — [`platforms/`](../platforms/)

The four concrete plugin entry points (see
[Platform entry points](#7-platform-entry-points)).

---

## 3. Dependency rules

- `api`, `common`, and `tools` are pure Java and must never import a Bukkit,
  platform, MCAgents, or MCEconomy type; they can be unit tested without a server.
- Platform code lives only in `bukkit` and the `platforms:*` modules.
- **MCPass does not read MCIdentity.** MCIdentity gives each player one
  character that wears one profession at a time, so every pass belongs to the
  player account; the pure-Java `common/account` package holds that rule. No
  module has an MCIdentity build dependency.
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
  keyed by a unique `(account_type, account_uuid, mcpass_id)` index, with pass definitions in
  `mcpass_id` and editor item pages in `mcpass_items`. Before a pass is created it inserts
  the account into the shared `accounts` collection when it is missing (`_id`
  `{type}_{uuid}`, with `account_type`, `account_uuid`, and ISO-8601 `created_at` and
  `updated_at`), the same shape the other account-keyed plugins write.
- `MCPassCentralServer` implements the same contract by sending asynchronous JSON
  requests over one pooled HTTP client, carrying the bearer token from
  `central_server.token`. Pass calls go to
  `/v1/accounts/{account_type}/{account_uuid}/passes[/...]`; definitions and
  item pages to `/v1/definitions/...`. A level purchase claims its level with
  `POST .../passes/{mcpass_id}/level` (`{expected, level}`; 2xx moved, 409 lost
  the race) and a pass currency is set with `PUT /v1/definitions/{id}/currency`.

Every SQL backend creates the shared `accounts` table first and inserts the
account's row, unless it exists, before a pass is created. The central backend
leaves its schema to the server. The single-active-pass rule is
enforced in `setActivePass`, which deactivates every other pass in one
transaction before activating the target.

---

## 5. Data model

### `accounts` — the shared account table

The table MCMultiverse, MCRealm and the other account-keyed plugins create with
the same statement. Whichever plugin starts first creates it with
`CREATE TABLE IF NOT EXISTS`, and the others find it there. MCPass reads the
statement byte for byte from `common/src/main/resources/schema/accounts/`, and
`SharedAccountsTest` pins the SHA-256 of each dialect's file. MCPass never
creates `account_property`, which belongs to MCMultiverse and MCRealm.

| Column | SQLite | MySQL | PostgreSQL |
|---|---|---|---|
| `account_type` | TEXT NOT NULL | VARCHAR(50) NOT NULL | VARCHAR(50) NOT NULL |
| `account_uuid` | TEXT NOT NULL | VARCHAR(36) NOT NULL | UUID NOT NULL |
| `created_at` | TIMESTAMP | TIMESTAMP | TIMESTAMPTZ |
| `updated_at` | TIMESTAMP | TIMESTAMP (ON UPDATE CURRENT_TIMESTAMP) | TIMESTAMPTZ |

The primary key is `(account_type, account_uuid)`.

### `mcpass_accounts` — pass ownership

Ownership rows (formerly the `mcpass` table), keyed by the owning account — the
same `account_type` + `account_uuid` key MCEconomy uses. MCPass writes
`player` accounts; the API accepts any lower-case account type, such as `clan`.

| Column | Type | Purpose |
|---|---|---|
| `id` | BIGINT AUTO_INCREMENT PRIMARY KEY | Row id. |
| `account_type` | The shared type: TEXT on SQLite, VARCHAR(50) on MySQL and PostgreSQL | Account kind: `player`, or a custom type. |
| `account_uuid` | The shared type: TEXT on SQLite, VARCHAR(36) on MySQL, UUID on PostgreSQL | The account UUID: the player UUID for a player. |
| `mcpass_id` | VARCHAR(255) NOT NULL | The pass definition code. |
| `is_active` | BOOLEAN NOT NULL DEFAULT FALSE | Whether this is the active pass. |
| `points` | INT NOT NULL DEFAULT 0 | Progress points (never below zero). |
| `level` | INT NOT NULL DEFAULT 0 | The level bought with the pass currency (0.8.0). |
| `time_end` | TIMESTAMP NULL DEFAULT NULL | Expiry, or null for none. |
| `created_at` | TIMESTAMP DEFAULT CURRENT_TIMESTAMP | Creation time. |
| `updated_at` | TIMESTAMP (ON UPDATE CURRENT_TIMESTAMP) | Last update time. |

A `UNIQUE (account_type, account_uuid, mcpass_id)` constraint
(`uq_mcpass_accounts_account`) makes ownership idempotent and keys the
per-account isolation. A composite `FOREIGN KEY (account_type, account_uuid)
REFERENCES accounts (account_type, account_uuid) ON DELETE CASCADE` ties every
pass to its shared account row; SQLite connections enforce it with
`foreign_keys=true`. The table keeps its own name because each row is a pass,
not an account.

**Upgrading to 0.8.0.** The level columns (`mcpass_accounts.level`, and
`currency`, `level_cost`, `max_level` on `mcpass_id`) are added in place with
`ALTER TABLE ... ADD COLUMN` on each start where they are missing; existing rows
read as level 0 with no currency. MongoDB documents without a `level` field read
as level 0.

### `mcpass_id` — pass definitions

One row per pass, holding the head texture shown in the menus (a Base64
profile-property value that replaced the old `texture:` config section).

| Column | Type | Purpose |
|---|---|---|
| `id` | VARCHAR(255) PRIMARY KEY | The pass id (its name). |
| `head_texture` | TEXT NOT NULL | Base64 head texture; blank for a plain head. |
| `currency` | VARCHAR(64) NOT NULL DEFAULT '' | MCEconomy currency levels are bought with; blank sells none (0.8.0). |
| `level_cost` | BIGINT NOT NULL DEFAULT 0 | Price of one level in `currency` (0.8.0). |
| `max_level` | INT NOT NULL DEFAULT 0 | Level cap; 0 sells none (0.8.0). |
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
  head's `mcpass_id` and `account_type` from its PDC), the active pass cache
  warm up on join and eviction on quit, the read-only GUI click handler, and the editor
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

- `bukkit/agents` — the MCAgents boundary: `MCAgentsBridge` registers the tools
  with a running MCAgents through its provider, and `BukkitPassToolPort` gives
  them read access to online players, accounts, and passes.
- `bukkit/economy` — the MCEconomy boundary: `MCEconomyBridge` takes pass level
  payments from a running MCEconomy by reflection, through MCEconomy's own
  classloader, so no MCEconomy artifact is on the compile classpath.

Every player's passes belong to their `player` account, chosen once at enable
time by `AccountResolver.players()`.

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
- **RAM caching.** The active pass per account is cached in memory by
  `MCPassManager`, loaded on join and on activation, and dropped on quit.
- **Safe fallbacks.** Failed reads resolve to empty results or `false` and are
  logged, so a storage failure degrades gracefully instead of crashing gameplay.
- **Retry initialization.** Schema initialization retries every ten seconds
  until it succeeds, so a briefly unreachable database only delays startup.
