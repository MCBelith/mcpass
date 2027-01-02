# Requirements

[← Back to README](../README.md)

This document lists what **MCPass** needs to build and run (runtime
requirements), what it is responsible for doing (functional requirements), and
the qualities it must uphold (non functional requirements). See
[System Architecture](system.md) for how these are implemented.

**Contents**

1. [Runtime requirements](#1-runtime-requirements)
2. [Build requirements](#2-build-requirements)
3. [Functional requirements](#3-functional-requirements)
4. [Non functional requirements](#4-non-functional-requirements)
5. [Out of scope](#5-out-of-scope)

---

## 1. Runtime requirements

| Requirement | Detail |
|---|---|
| **Server platform** | A **SpigotMC**, **PaperMC**, or **Folia** server on the `26.3` or `26.4` API line. |
| **Java** | **Java 25** or newer on the server. |
| **MCLibs** | Required, 0.21.0 or newer. [MCLibs](https://github.com/MCEngine/mclibs) holds the code MCEngine family plugins share; MCPass does not load without it. |
| **MCAgents** | Optional (soft dependency), 9.0.0 or newer. With it, AI agents can read a player's own passes. See [AI tools](ai-tools.md). |
| **MCEconomy** | Optional (soft dependency), 3.0.0 or newer. With [MCEconomy](https://github.com/MCClauneck/mceconomy) installed, passes can sell levels for a currency of their own; without it, levels cannot be bought. See [Pass levels](levels.md). |
| **MCMultiverse and MCRealm** | Optional (soft dependencies). When installed, MCPass loads after them and finds the shared `accounts` table they created; without them, MCPass creates the table itself. MCPass calls no API of either. |
| **Database** | None by default — **SQLite** is a zero configuration local file. **MySQL**/MariaDB, **PostgreSQL**, **MongoDB**, or a reachable **MCEngine central server** (`MCEngine/server-axum` 1.17.0 or newer) are required only when configured as the backend. |
| **Drivers** | The SQLite and MySQL JDBC drivers ship with the server platforms; the PostgreSQL driver and MongoDB client come with MCLibs, so no backend needs manual downloads. |

This repository is a plugin extension for those servers — it is not a standalone
application.

---

## 2. Build requirements

| Requirement | Detail |
|---|---|
| **Gradle** | Use the bundled Gradle wrapper (`./gradlew`); it provisions its own **JDK 25** toolchain, so no system JDK 25 is required to build. |
| **Multi project build** | The build is a Gradle multi project defined in `settings.gradle`; modules are `api`, `common`, `tools`, and `bukkit`, which builds the jar. |
| **Package registries** | The build reads the MCLibs and MCEconomy packages from GitHub Packages (see [environment](environment.md)). No module compiles against MCIdentity or MCAgents. |
| **Publishing (optional)** | The `api`, `common`, `tools`, and `bukkit` library modules publish to GitHub Packages, which reads the `GITHUB_ACTOR` and `GITHUB_TOKEN` environment variables. |

---

## 3. Functional requirements

- **Pass system.** Players own passes (season/event/membership codes). Each pass
  tracks its points and an optional expiry.
- **One active pass.** A player may own many passes at once, but only one is
  active; activating a pass deactivates the others.
- **Player Head activation.** Passes are activated *only* with a specific in-game
  item — a Player Head whose persistent data container carries the `mcpass_id` it
  activates and an `account_type`. Activation reads only that container, never the
  item's name or lore, and activates for the clicking player's account when the
  type is `player`. There is no activate command. A player gets the head of a pass
  they own with `/mcpass get <passId>`: one at a time, and it works only for them.
  With `mcpass.get.any` (op by default) the command gives the head of any pass, as a
  key.
- **Pass keys.** `/mcpass give <passId> [player] [amount]` (`mcpass.admin`) and the AI
  tool `mcpass_give_key` give keys: heads bound to nobody. Whoever right-clicks one
  claims the pass and the key is used up, so a player can use it, give it away or sell
  it. A player who already owns the pass keeps the key; the pass only becomes active.
- **Ended passes.** A pass whose expiry has passed cannot be activated and sells no
  levels. The active pass stays when a player tries.
- **Account binding.** All pass progress is keyed by an account,
  `(account_type, account_uuid)`: `player` and the player UUID, whatever
  profession the player wears in MCIdentity.
- **Two player menus.** An Available Passes menu (owned but inactive) that also
  shows the active pass in its control row (slot 49) and a button (slot 53) to
  the Unavailable Passes menu, which lists ended passes labelled *Succeeded* or
  *Expired*. Both paginate with Previous (slot 48) and Next (slot 50), and the
  page number is shown in the inventory title (for example
  `Available Passes - Page 1`).
- **In-game editor.** Operators (`mcpass.editor`, op by default) design a pass's
  item layout across multiple pages and set its head texture from an in-game GUI,
  persisted to the database. Item slots are preserved for custom layouts. Page
  arrows (slots 48 and 50) appear only when there is a page to turn to, and the
  Set Custom Head button (slot 49) copies a held player head onto the pass, and
  the page number is shown in the inventory title rather than an item. Creating a
  new pass id is gated behind its own `mcpass.create` permission, available both
  as `/mcpass create <passId> [headTexture]` and by naming a new pass in the
  editor.
- **Bounded editor memory.** The editor loads only the page an operator opens,
  never every page of every pass. A loaded page is kept while anyone views it and
  for `GUI.in_memory_count_down` minutes after the last viewer leaves; reopening a
  page resets that countdown, which the editor shows on a clock (slot 45).
- **Database-backed definitions.** Pass definitions (head texture) and their
  item pages live in the database (`mcpass_id`, `mcpass_items`), not in the settings.
  A pass without a texture falls back to a plain Player Head.
- **Generalized ownership.** The `mcpass_accounts` table is keyed by
  `account_type` and `account_uuid`, so ownership can describe a player or,
  through the API, any lower-case owner type such as a guild or clan.
- **Selectable storage.** Pass data lives in SQLite (default), MySQL,
  PostgreSQL, MongoDB, or the MCEngine central server, all behind one `IMCPassDB`
  contract.

---

## 4. Non functional requirements

- **Multi platform.** One codebase runs on SpigotMC, PaperMC, and Folia,
  including native compatibility with Folia's regionized scheduler.
- **Performance.** Every storage operation runs asynchronously off the main game
  thread.
- **Resilience.** A storage call that fails is logged and the player is told; it is
  never taken for an empty result or a completed save. Schema initialization
  retries automatically, and stopping the server waits up to ten seconds for writes
  still running.
- **Security.** Administrative commands are permission gated, pass codes are
  interpolated only as bound statement parameters, and central server calls
  are signed by an issued key over a pooled HTTP client that never follows redirects.
  MySQL and PostgreSQL connections are encrypted when the server can. Stored items are
  read with a filter that creates only what an item is made of.

---

## 5. Out of scope

- MCPass does not manage characters or professions; that is MCIdentity's job.
  MCPass does not read MCIdentity, and pass data always belongs to the player.
- MCPass does not host the shared database itself; the MCEngine central server owns
  that when the `central` backend is used.
- Reward delivery for completing a pass is left to server operators/other
  plugins; MCPass tracks points, activation, and expiry.
