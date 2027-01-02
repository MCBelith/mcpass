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
7. [The universal jar](#7-the-universal-jar)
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
tools      MCAgents AI tools (depends on api only)
  ▲
bukkit     the plugin on every server (lifecycle, command, listeners, GUI)
             ├── the only module that talks to MCEconomy
             └── holds plugin.yml and DefaultSettings, and builds the universal jar
```

Code that MCEngine family plugins share comes from the
[MCLibs](https://github.com/MCEngine/mclibs) plugin, which runs on the server
beside MCPass: the account key, the shared `accounts` table, the AI tool contract,
the central server client, head textures, and scheduling on Spigot, Paper, and
Folia.

Higher modules depend on lower ones, never the reverse. The pure Java modules
(`api`, `common`, `tools`) never import a platform type and are unit tested without a
server.

---

## 2. Modules

### `api` — [`api/`](../api/)

Pure Java contracts: interfaces and models only.

- `api/model` — `MCPass`, the owned pass record, `MCPassDefinition`, the
  global pass definition (head texture and level price), and `PassCurrencies`,
  the currencies a pass may not use. The owner key, `Account`, comes from MCLibs.
- `api/db` — `IMCPassDB`, the persistence contract.

### `common` — [`common/`](../common/)

The cross platform data layer with selectable storage backends.

- `common` — `MCPassProvider`, the whole API of MCPass, registered with Bukkit's
  services manager; `MCPassManager`, the `database.type` backend factory; and the
  small classes the provider calls (`PassCodes`, `PassActivation`,
  `PassCurrencySaver`).
- `common/model` — `SimpleMCPass` and `SimpleMCPassDefinition`, the immutable
  pass and definition values returned by every backend.
- `common/central` — `MCPassCentralServer`, the `IMCPassDB` implementation that
  calls the central REST server.
- `common/db` — `AbstractSqlDB` (the shared queries), `SqlRunner` (runs them off
  the game thread), `SqlDialect` (what differs between SQL servers), and the
  `SQLiteDB`, `MySQLDB`, `PostgreSQLDB`, and `MongoDB` backends.
- `common/level` — `PassLevelService`, which sells the next level of an account's
  active pass (claim with a compare-and-set, pay, give back on a failed payment),
  `PassEconomy`, the pure-Java port to the economy it pays through, and
  `LevelPurchase`, the outcome.
- `common/cache` — `PassPageMemory`, the reference-counted, time-limited store
  that keeps only the editor item page an operator is viewing (and for a window
  after they leave) in memory.

### `tools` — [`tools/`](../tools/)

The read-only MCAgents AI tools (`mcpass_get_my_passes`,
`mcpass_get_my_active_pass`, `mcpass_list_passes`, and the ones that change passes, see [AI Tools](ai-tools.md)) and the `PassToolPort` they
read through. See [AI tools](ai-tools.md).

### `bukkit` — [`bukkit/`](../bukkit/)

Everything that touches the server API, including the plugin class (see
[Bukkit platform layer](#6-bukkit-platform-layer)), its resources, and the universal
jar (see [The universal jar](#7-the-universal-jar)).

---

## 3. Dependency rules

- `api`, `common`, and `tools` are pure Java and must never import a Bukkit,
  platform, MCAgents, or MCEconomy type; they can be unit tested without a server.
- Platform code lives only in `bukkit`.
- MCLibs and MCEconomy are never bundled in the jar. MCEconomy is optional: its
  classes are touched only while it is running.
- **MCPass does not read MCIdentity.** MCIdentity gives each player one
  character that wears one profession at a time, so every pass belongs to the
  player account. No module has an MCIdentity build dependency.
- Every storage backend implements the same `IMCPassDB` contract from `api`, so
  gameplay code never knows which storage is active.

---

## 4. Storage layer

Storage is selected with `database.type` in the settings and hidden behind the
`IMCPassDB` contract:

- `SQLiteDB`, `MySQLDB`, and `PostgreSQLDB` share their query logic through
  `AbstractSqlDB` and differ only in their `SqlDialect`: the table definitions, the
  upserts, and the clamped point addition.
- `MongoDB` stores each pass as one document in the `mcpass_accounts` collection,
  keyed by a unique `(account_type, account_uuid, mcpass_id)` index, with pass definitions in
  `mcpass_id` and editor item pages in `mcpass_items`. Before a pass is created it inserts
  the account into the shared `accounts` collection when it is missing (`_id`
  `{type}_{uuid}`, with `account_type`, `account_uuid`, and ISO-8601 `created_at` and
  `updated_at`), the same shape the other account-keyed plugins write.
- `MCPassCentralServer` implements the same contract by sending asynchronous JSON
  requests over the MCLibs central client, which signs each request with the issued key in
  `central_server.token`, or sends the master key as a bearer token. Pass calls go to
  `/api/mcpass/accounts/{account_type}/{account_uuid}/passes[/...]`; definitions and
  item pages to `/api/mcpass/definitions/...`. A level purchase claims its level with
  `POST .../passes/{mcpass_id}/level` (`{expected, level}`; 2xx moved, 409 lost
  the race) and a pass currency is set with `PUT
  /api/mcpass/definitions/{id}/currency`. The server is `MCEngine/server-axum` 1.0.0 or newer.

Every SQL backend creates the shared `accounts` table first and inserts the
account's row, unless it exists, before a pass is created. The central backend
leaves its schema to the server. The single-active-pass rule is
enforced in `setActivePass`: one statement sets every pass of the account, so two calls at
once cannot leave two active passes.

---

## 5. Data model

### `accounts` — the shared account table

The table MCMultiverse, MCRealm and the other account-keyed plugins create with
the same statement. Whichever plugin starts first creates it with
`CREATE TABLE IF NOT EXISTS`, and the others find it there. The statement comes
from MCLibs. MCPass never creates `account_property`, which belongs to
MCMultiverse and MCRealm.

| Column | SQLite | MySQL | PostgreSQL |
|---|---|---|---|
| `account_type` | TEXT NOT NULL | VARCHAR(50) NOT NULL | VARCHAR(50) NOT NULL |
| `account_uuid` | TEXT NOT NULL | VARCHAR(36) NOT NULL | UUID NOT NULL |
| `created_at` | TIMESTAMP | TIMESTAMP | TIMESTAMPTZ |
| `updated_at` | TIMESTAMP | TIMESTAMP (ON UPDATE CURRENT_TIMESTAMP) | TIMESTAMPTZ |

The primary key is `(account_type, account_uuid)`.

### `mcpass_accounts` — pass ownership

Ownership rows , keyed by the owning account — the
same `account_type` + `account_uuid` key MCEconomy uses. MCPass writes
`player` accounts; the API accepts any lower-case account type, such as `clan`.

| Column | Type | Purpose |
|---|---|---|
| `id` | BIGINT AUTO_INCREMENT PRIMARY KEY | Row id. |
| `account_type` | The shared type: TEXT on SQLite, VARCHAR(50) on MySQL and PostgreSQL | Account kind: `player`, or a custom type. |
| `account_uuid` | The shared type: TEXT on SQLite, VARCHAR(36) on MySQL, UUID on PostgreSQL | The account UUID: the player UUID for a player. |
| `mcpass_id` | VARCHAR(255) NOT NULL | The pass definition code. |
| `is_active` | BOOLEAN NOT NULL DEFAULT FALSE | Whether this is the active pass. |
| `points` | INT NOT NULL DEFAULT 0 | Progress points, from 0 to 2147483647. |
| `level` | INT NOT NULL DEFAULT 0 | The level bought with the pass currency (0.8.0). |
| `time_end` | TIMESTAMP (TIMESTAMPTZ on PostgreSQL) NULL DEFAULT NULL | Expiry, or null for none. The same moment for servers in every time zone. |
| `created_at` | TIMESTAMP DEFAULT CURRENT_TIMESTAMP | Creation time. |
| `updated_at` | TIMESTAMP (ON UPDATE CURRENT_TIMESTAMP) | Last update time. |

A `UNIQUE (account_type, account_uuid, mcpass_id)` constraint
(`uq_mcpass_accounts_account`) makes ownership idempotent and keys the
per-account isolation. A composite `FOREIGN KEY (account_type, account_uuid)
REFERENCES accounts (account_type, account_uuid) ON DELETE CASCADE` ties every
pass to its shared account row; SQLite connections enforce it with
`foreign_keys=true`. The table keeps its own name because each row is a pass,
not an account.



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
hold several pages of items. `contents` is what `StoredItems` of MCLibs writes for the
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

### Rewards

| Table | Key | Holds |
|---|---|---|
| `mcpass_seasons` | the pass | Start, end and default cost |
| `mcpass_costs` | the pass, page and place | The cost of one reward, only when it has its own |
| `mcpass_rewards` | the account, pass, page and place | A reward the account unlocked, when, and whether it was handed out |
| `mcpass_progress` | the account, pass and task | How often the account did it |

Times are milliseconds since 1970. See [Pass rewards](rewards.md).

---

## 6. Bukkit platform layer

The `bukkit` module holds everything that touches the server API:

- `bukkit` — `MCPassLifecycle`, which the plugin class starts on every server: the enable and
  disable steps, and the timer that evicts expired editor pages from
  `PassPageMemory`.
- `bukkit/storage` — `StorageBootstrap`, which opens the storage the settings
  selects, sets up its tables, and closes it.
- `bukkit/commands` (+ `tabcompleter`) — the `/mcpass` command: `MCPassCommand`
  routes, `PassAdminCommands` and `PassLevelCommands` hold the larger
  subcommands, and `PassPermissions` the permission nodes.
- `bukkit/listeners` — pass activation on a Player Head right-click (reading the
  head's `mcpass_id`, `account_type` and `bound_to` from its PDC), and the clicks, drags, and
  closing of the menus.
- `bukkit/gui` — the two player menus (`PassGuiService`): Available, with the
  active pass at slot 49 and an Unavailable button at slot 53, and Unavailable;
  and the editor: `PassSelectionMenu` picks a pass, `PassItemEditor` lays out its
  items, and `PassDefinitionActions` creates passes and sets their heads. Every
  menu shares `MenuLayout`, five rows of content above a control bar with the page
  arrows at slots 48 and 50. `PassHeadResolver` keeps the head textures in memory.
- `bukkit/util` — the pass head item, and `Replies`, which
  sends messages from any thread.
- `bukkit/agents` — `BukkitPassToolPort`, which gives the AI tools read access to
  online players and passes.
- `bukkit/economy` — `MCEconomyBridge`, which takes pass level payments through the
  provider a running MCEconomy registers with the server.

---

## 7. The universal jar

[`bukkit/src/main/resources/`](../bukkit/src/main/resources/) holds `plugin.yml` and
`DefaultSettings`, and `bukkit` bundles every module into `MCPass-{version}.jar`. The same plugin class runs on
SpigotMC, PaperMC, and Folia; MCLibs picks the scheduler that fits the server.

---

## 8. Execution model

- **Asynchronous storage.** Every storage operation runs off the main game
  thread, so the game thread is never blocked.
- **Reported failures.** A storage call that did not work fails, is logged, and is
  reported to whoever asked for it. It never reads as an empty result.
- **Retry initialization.** Schema initialization retries every ten seconds
  until it succeeds, so a briefly unreachable database only delays startup.
- **Orderly shutdown.** Disabling the plugin waits up to ten seconds for running
  level purchases, and then for writes still on their way (up to the configured
  timeout for the central server), before it closes the storage.
