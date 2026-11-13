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
  ▲          └── the only module that talks to MCIdentity and MCAgents (reflectively)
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
- `common/account` — `AccountResolver`, `AccountLookup`, and `IdentitySource`:
  which account owns a player's passes (identity, player, or none).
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
that consumes MCIdentity and MCAgents (see
[Bukkit platform layer](#6-bukkit-platform-layer)).

### `platforms` — [`platforms/`](../platforms/)

The four concrete plugin entry points (see
[Platform entry points](#7-platform-entry-points)).

---

## 3. Dependency rules

- `api`, `common`, and `tools` are pure Java and must never import a Bukkit,
  platform, MCIdentity, or MCAgents type; they can be unit tested without a server.
- Platform code lives only in `bukkit` and the `platforms:*` modules.
- **MCIdentity is consumed only from `bukkit`**, and only through the
  `bukkit/identity` package, where `AccountBinding` picks identity accounts when
  MCIdentity is bound and player accounts when it is not; the pure-Java
  `common/account` package holds that rule. MCIdentity is **not** a build
  dependency of any module: the bridge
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
  keyed by a unique `(account_type, account_uuid, mcpass_id)` index, with pass definitions in
  `mcpass_id` and editor item pages in `mcpass_items`.
- `MCPassCentralServer` implements the same contract by sending asynchronous JSON
  requests over one pooled HTTP client, carrying the bearer token from
  `central_server.token`. Pass calls go to
  `/v1/accounts/{account_type}/{account_uuid}/passes[/...]`; definitions and
  item pages to `/v1/definitions/...`. A level purchase claims its level with
  `POST .../passes/{mcpass_id}/level` (`{expected, level}`; 2xx moved, 409 lost
  the race) and a pass currency is set with `PUT /v1/definitions/{id}/currency`.

The SQLite schema matches the central server's, so a database file can move
between a game server and a central deployment. The single-active-pass rule is
enforced in `setActivePass`, which deactivates every other pass in one
transaction before activating the target.

---

## 5. Data model

### `mcpass_accounts` — pass ownership

Ownership rows (formerly the `mcpass` table), keyed by the owning account — the
same `account_type` + `account_uuid` key MCEconomy uses. MCPass writes
`identity` accounts when MCIdentity is bound and `player` accounts when it is
not; the API accepts any lower-case account type, such as `clan`.

| Column | Type | Purpose |
|---|---|---|
| `id` | BIGINT AUTO_INCREMENT PRIMARY KEY | Row id. |
| `account_type` | VARCHAR(64) NOT NULL | Account kind: `identity`, `player`, or a custom type. |
| `account_uuid` | VARCHAR(36) NOT NULL | The account UUID: the identity UUID or the player UUID. |
| `mcpass_id` | VARCHAR(255) NOT NULL | The pass definition code. |
| `is_active` | BOOLEAN NOT NULL DEFAULT FALSE | Whether this is the active pass. |
| `points` | INT NOT NULL DEFAULT 0 | Progress points (never below zero). |
| `level` | INT NOT NULL DEFAULT 0 | The level bought with the pass currency (0.8.0). |
| `time_end` | TIMESTAMP NULL DEFAULT NULL | Expiry, or null for none. |
| `created_at` | TIMESTAMP DEFAULT CURRENT_TIMESTAMP | Creation time. |
| `updated_at` | TIMESTAMP (ON UPDATE CURRENT_TIMESTAMP) | Last update time. |

A `UNIQUE (account_type, account_uuid, mcpass_id)` constraint
(`uq_mcpass_accounts_account`) makes ownership idempotent and keys the
per-account isolation.

**Upgrading from 0.5.x.** Tables written by 0.5.x carry an `identity_uuid`
owner column, a nullable `account_uuid`, and `UNIQUE (identity_uuid, mcpass_id)`.
On the first start, before any other schema statement, each backend converts the
table in place when it finds `identity_uuid`: every row keeps its id and data,
`account_uuid` takes the identity UUID where it was empty, `account_type` stays
`identity`, the old column and its unique key are dropped, and the new unique key
is added. SQLite rebuilds the table inside one transaction (it cannot drop a
column a constraint names); PostgreSQL runs `ALTER TABLE` inside one transaction;
MySQL/MariaDB runs repeat-safe `ALTER TABLE` steps. MongoDB moves
`identity_uuid` into `account_uuid` with one pipeline update and drops the old
`identity_uuid_1_mcpass_id_1` index.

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

- `bukkit/agents` — the MCAgents boundary: `MCAgentsBridge` registers the tools
  with a running MCAgents through its provider, and `BukkitPassToolPort` gives
  them read access to online players, accounts, and passes.
- `bukkit/economy` — the MCEconomy boundary: `MCEconomyBridge` takes pass level
  payments from a running MCEconomy by reflection, through MCEconomy's own
  classloader, so no MCEconomy artifact is on the compile classpath.
- `bukkit/identity` — the MCIdentity boundary: `AccountBinding`, `MCIdentityBridge`,
  and the local `ActiveIdentity` model.

`AccountBinding` runs once at enable time. Without MCIdentity installed, every
player's passes belong to their `player` account. With MCIdentity bound, they
belong to the equipped identity, and a player with none equipped is told to equip
one. With MCIdentity installed but unreadable (an incompatible version), pass
features stay off for everyone and the log says why, so new player passes never
hide the identities' existing ones.

When bound, MCIdentity is used in exactly three places, all of them behind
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
- **RAM caching.** The active pass per account is cached in memory by
  `MCPassManager` and refreshed on identity equip and on activation.
- **Safe fallbacks.** Failed reads resolve to empty results or `false` and are
  logged, so a storage failure degrades gracefully instead of crashing gameplay.
- **Retry initialization.** Schema initialization retries every ten seconds
  until it succeeds, so a briefly unreachable database only delays startup.
