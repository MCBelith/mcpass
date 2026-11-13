# MCBelith Pass Plugin

## Project Overview

* **Platform:** [github.com](https://github.com)
* **Organization:** [MCBelith](https://github.com/MCBelith)
* **Repository:** [mcpass](https://github.com/MCBelith/mcpass)
* **Documentation:** [mcbelith.github.io](https://mcbelith.github.io/)

A cross-platform "pass" system for Minecraft servers. MCPass **fully supports
SpigotMC, PaperMC, and Folia** from a single universal jar, including native
compatibility with Folia's regionalized multi-threading architecture.

## 🌟 Overview

MCPass gives every character its own collection of passes (season passes, event
passes, membership tiers — a pass is just a code you define). A player may own
**many passes at once, but only one is active** at a time. A pass is activated
by right-clicking a specific in-game item — a **Player Head** tagged with the
pass it activates.

Every pass belongs to an **account** — an `account_type` plus an `account_uuid`,
the same key [MCEconomy](https://github.com/MCClauneck/mceconomy) uses.
[MCIdentity](https://github.com/MCOriax/mcidentity) is an **optional** soft
dependency: with it, passes belong to the player's **active identity**, so each
identity keeps its own passes, points, and progress; without it, they belong to
the **player**. MCIdentity is reached through runtime reflection rather than a
compile-time artifact; the build itself comes
from the shared [MCEngine convention plugin](https://github.com/MCEngine/gradle-plugin).

Pass data can live in **SQLite** (the default, zero-configuration), **MySQL**,
**PostgreSQL**, or **MongoDB**, or be owned by the MCPass central server and
accessed through asynchronous REST calls. Every backend is fully asynchronous
and RAM-cached, keeping high-population servers lag-free.

## 🎫 How it works

- **Activation item.** Passes are activated *only* with a specific item — a Player
  Head whose persistent data container carries the `mcpass_id` it activates and an
  `account_type`. Right-clicking it activates that pass for your account;
  activation reads only the container, never the item's name or lore, and there is
  no activate command. Grab your own activation item with `/mcpass get <passId>`.
- **One active pass.** Owning many passes is fine; activating one automatically
  deactivates the others.
- **Account-bound.** Every pass row is keyed by `(account_type, account_uuid)`:
  `identity` and the identity read from MCIdentity's RAM session cache when
  MCIdentity is installed, `player` and the player UUID when it is not. Data
  from MCPass 0.5.x, keyed by `identity_uuid`, is migrated in place on start.
- **Menus.** The Available Passes menu lists your owned, inactive passes and shows
  your active pass in its control row, with a button through to the Unavailable
  Passes menu of Ended passes (labelled *Succeeded* or *Expired*). Both paginate,
  with the page number shown in the title.
- **In-game editor.** Operators design a pass's item layout and set its head
  texture from an in-game GUI, and define passes with `/mcpass create` or
  `/mcpass editor`, so passes live in the database rather than a config file. See
  [the editor guide](wiki/editor.md).
- **Levels for a currency.** With [MCEconomy](https://github.com/MCClauneck/mceconomy)
  installed (optional), a pass can sell levels for a currency of its own, shared with other
  passes or not, but never MCEconomy's base coins or credit. Players buy the next level of
  their active pass with `/pass unlock`. See [Pass levels](wiki/levels.md).
- **`/pass`.** Every command also works as `/pass`, an alias of `/mcpass`.
- **AI tools.** With [MCAgents](https://github.com/MCPaimon/mcagents) installed
  (optional), players' AI agents can read their own passes through three
  read-only tools. See [AI tools](wiki/ai-tools.md).

## 📚 Documentation

Detailed documentation lives on the project website: **<https://mcbelith.github.io/>**

- [Requirements](wiki/requirements.md) — what MCPass needs to build and run.
- [Developer API Usage](wiki/api.md) — integrating with `MCPassProvider`.
- [Environment Variables](wiki/environment.md) — publishing/consuming config.
- [System Architecture](wiki/system.md) — modules, storage, and platforms.
- [AI Tools](wiki/ai-tools.md) — the read-only MCAgents tools.
- [Pass Levels](wiki/levels.md) — selling pass levels for an MCEconomy currency.

## 💾 Data Storage

The plugin supports multiple storage backends, selected with `database.type`
in `config.yml`:

- **SQLite** (default) — a zero-configuration local file; works out of the box.
- **MySQL** / MariaDB — for networks with an existing MySQL-compatible server.
- **PostgreSQL** — for networks that prefer PostgreSQL.
- **MongoDB** — document-oriented storage.
- **Central server** — the MCPass central REST server, sharing one
  authenticated API across a whole network.

Every backend implements the same `IMCPassDB` contract, mirroring the storage
abstraction used by MCIdentity. Alongside pass ownership (`mcpass_accounts`), the
backends store pass definitions and their head textures (`mcpass_id`) and the
per-pass item pages built in the editor (`mcpass_items`).

## 📋 Requirements

- **Java 25** or newer (the Gradle build provisions its own JDK 25 toolchain).
- A **SpigotMC**, **PaperMC**, or **Folia** server (the `26.3` API line).
- Optional: **MCIdentity**, to give each identity its own passes.
- Optional: **MCAgents**, for the AI tools.
- Optional: **MCEconomy**, for buying pass levels.
- No external database is required by default (SQLite). MySQL, PostgreSQL,
  MongoDB, or a reachable MCPass central server deployment are needed only when
  configured as the backend.

This repository is a plugin extension for those servers — it is not a
standalone application.
