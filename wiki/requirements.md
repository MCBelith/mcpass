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
| **Server platform** | A **SpigotMC**, **PaperMC**, or **Folia** server on the `26.3` API line. |
| **Java** | **Java 25** or newer on the server. |
| **MCIdentity** | Optional (soft dependency). With [MCIdentity](https://github.com/MCOriax/mcidentity) installed, passes belong to the player's active identity; without it, to the player. If MCIdentity is installed but cannot be read, pass features stay off and the server log says why. |
| **MCEconomy** | Optional (soft dependency). With [MCEconomy](https://github.com/MCClauneck/mceconomy) installed, passes can sell levels for a currency of their own; without it, levels cannot be bought. See [Pass levels](levels.md). |
| **Database** | None by default — **SQLite** is a zero configuration local file. **MySQL**/MariaDB, **PostgreSQL**, **MongoDB**, or a reachable **MCPass central server** are required only when configured as the backend. |
| **Drivers** | The SQLite and MySQL JDBC drivers ship with the server platforms; the PostgreSQL driver and MongoDB client are downloaded at runtime via the plugin's `libraries` section, so no backend needs manual downloads. |

This repository is a plugin extension for those servers — it is not a standalone
application.

---

## 2. Build requirements

| Requirement | Detail |
|---|---|
| **Gradle** | Use the bundled Gradle wrapper (`./gradlew`); it provisions its own **JDK 25** toolchain, so no system JDK 25 is required to build. |
| **Multi project build** | The build is a Gradle multi project defined in `settings.gradle`; modules are `api`, `common`, `bukkit`, and the four `platforms:*` entry points. |
| **MCIdentity packages** | None. No module compiles against MCIdentity; the `bukkit` module binds to it at runtime through `MCIdentityBridge`. The only package the build reads is the MCEngine convention plugin (see [environment](environment.md)). |
| **Publishing (optional)** | The `api`, `common`, and `bukkit` library modules publish to GitHub Packages, which reads the `GITHUB_ACTOR` and `GITHUB_TOKEN` environment variables. |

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
  type is `identity` or `player`. There is no activate command; players fetch their own activation
  item with `/mcpass get <passId>`.
- **Account binding.** All pass progress is keyed by an account,
  `(account_type, account_uuid)`: `identity` and the active identity UUID when
  MCIdentity is installed, `player` and the player UUID when it is not. A player
  with MCIdentity but no identity equipped has no passes until they equip one.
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
  item pages live in the database (`mcpass_id`, `mcpass_items`), not `config.yml`.
  A pass without a texture falls back to a plain Player Head.
- **Generalized ownership.** The `mcpass_accounts` table is keyed by
  `account_type` and `account_uuid`, so ownership can describe a player, an
  identity, or, through the API, any lower-case owner type such as a guild or clan.
- **In-place upgrade.** A 0.5.x table keyed by `identity_uuid` is converted on
  the first start: every row keeps its id and becomes an `identity` account.
- **Selectable storage.** Pass data lives in SQLite (default), MySQL,
  PostgreSQL, MongoDB, or the MCPass central server, all behind one `IMCPassDB`
  contract.

---

## 4. Non functional requirements

- **Multi platform.** One codebase runs on SpigotMC, PaperMC, and Folia,
  including native compatibility with Folia's regionized scheduler.
- **Performance.** Every storage operation runs asynchronously off the main game
  thread and is combined with RAM caching of the active pass, keeping high
  population servers lag free.
- **Resilience.** Reads that fail resolve to safe fallbacks (empty results or
  `false`) and are logged, so a storage hiccup never crashes gameplay; schema
  initialization retries automatically.
- **Security.** Administrative commands are permission gated, pass codes are
  interpolated only as bound statement parameters, and central server calls
  carry a bearer token over a pooled HTTP client that never follows redirects.
- **Portability.** The SQLite schema matches the central server's, so a database
  file can move between a game server and a central deployment.

---

## 5. Out of scope

- MCPass does not manage identities; that is MCIdentity's job. When it is
  installed, MCPass only reads the active identity UUID and binds pass data to it.
- MCPass does not host the shared database itself; the MCPass central server owns
  that when the `central` backend is used.
- Reward delivery for completing a pass is left to server operators/other
  plugins; MCPass tracks points, activation, and expiry.
