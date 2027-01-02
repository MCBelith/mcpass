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
A player's passes always belong to the **player** account, whatever profession
they wear in [MCIdentity](https://github.com/MCOriax/mcidentity); MCPass does not
read MCIdentity at all.

Pass data can live in **SQLite** (the default, zero-configuration), **MySQL**,
**PostgreSQL**, or **MongoDB**, or be owned by the MCEngine central server and
accessed through asynchronous REST calls. No backend ever blocks the game
thread.

## 🎫 How it works

- **Activation item.** Passes are activated *only* with a specific item — a Player
  Head whose persistent data container carries the `mcpass_id` it activates and an
  `account_type`. Right-clicking it activates that pass for your account;
  activation reads only the container, never the item's name or lore, and there is
  no activate command. `/mcpass get <passId>` gives you the head of a pass you own, one at a
  time, and it works only for you. The node `mcpass.get.any` (operators) gets the head of any
  pass. A pass that has ended cannot be activated and sells no levels.
- **Pass keys.** Operators hand out keys with `/mcpass give <passId> [player] [amount]`.
  Whoever right-clicks a key claims the pass and the key is used up, so players can use
  it, give it away or sell it.
- **One active pass.** Owning many passes is fine; activating one automatically
  deactivates the others.
- **Account-bound.** Every pass row is keyed by `(account_type, account_uuid)`:
  `player` and the player UUID for every player.
- **Menus.** The Available Passes menu lists your owned, inactive passes and shows
  your active pass in its control row, with a button through to the Unavailable
  Passes menu of Ended passes (labelled *Succeeded* or *Expired*). Both paginate,
  with the page number shown in the title.
- **In-game editor.** Operators design a pass's item layout and set its head
  texture from an in-game GUI, and define passes with `/mcpass create` or
  `/mcpass editor`, so passes live in the database rather than in the settings. See
  [the editor guide](wiki/editor.md).
- **Levels for a currency.** With [MCEconomy](https://github.com/MCClauneck/mceconomy)
  installed (optional), a pass can sell levels for a currency of its own, shared with other
  passes or not, but never MCEconomy's base coins or credit. Players buy the next level of
  their active pass with `/pass unlock`. See [Pass levels](wiki/levels.md).
- **`/pass`.** Every command also works as `/pass`, an alias of `/mcpass`.
- **Version check.** `/mcpass version check` (node `mcpass.version`, operators) compares the
  running version with the newest `v{version}` tag of this repository. The plugin does the same
  once after every server start, and writes the result to the server log.
- **AI tools.** With [MCAgents](https://github.com/MCPaimon/mcagents) installed
  (optional), players' AI agents can read their own passes through three
  read-only tools. See [AI tools](wiki/ai-tools.md).

## Ask the AI

`/mcpass ask <text>` asks the AI one question, and `/mcpass chat` starts a conversation. The AI gets only the tools of MCPass that you
may use, so an answer costs few tokens. Operators can change settings this way too. It needs MCAgents and MCAgentsChat. See
[Ask the AI](wiki/ai-tools.md#ask-the-ai) and [the settings](wiki/environment.md).

## 📚 Documentation

Detailed documentation lives on the project website: **<https://mcbelith.github.io/>**

- [Requirements](wiki/requirements.md) — what MCPass needs to build and run.
- [Developer API Usage](wiki/api.md) — integrating with `MCPassProvider`.
- [Environment Variables](wiki/environment.md) — publishing/consuming config.
- [System Architecture](wiki/system.md) — modules, storage, and platforms.
- [AI Tools](wiki/ai-tools.md) — the MCAgents tools that read and change passes.
- [Pass Levels](wiki/levels.md) — selling pass levels for an MCEconomy currency.
- [Pass Rewards](wiki/rewards.md) — rewards, what they cost, and when a pass runs.

## Skills

[`skills/`](skills/) holds one `SKILL.md` for each job a plugin of yours may have with MCPass, such as reading passes
or selling a level. Each file is complete on its own and can be given to an AI agent.

## 💾 Data Storage

The plugin supports multiple storage backends, selected with `database.type`
in the settings:

- **SQLite** (default) — a zero-configuration local file; works out of the box.
- **MySQL** / MariaDB — for networks with an existing MySQL-compatible server.
- **PostgreSQL** — for networks that prefer PostgreSQL. Like MySQL, the connection is encrypted
  when the server can; `ssl: true` also checks its certificate.
- **MongoDB** — document-oriented storage.
- **Central server** — the MCEngine central server
  ([`MCEngine/server-axum`](https://github.com/MCEngine/server-axum) 1.0.0 or
  newer), sharing one authenticated API across a whole network.

Every backend implements the same `IMCPassDB` contract. Alongside pass ownership (`mcpass_accounts`), the
backends store pass definitions and their head textures (`mcpass_id`) and the
per-pass item pages built in the editor (`mcpass_items`).

## 📋 Requirements

- **Java 25** or newer (the Gradle build provisions its own JDK 25 toolchain).
- A **SpigotMC**, **PaperMC**, or **Folia** server (the `26.3` or `26.4` API line).
- **[MCLibs](https://github.com/MCEngine/mclibs)** 0.21.0 or newer. MCPass does
  not load without it.
- Optional: **MCAgents** 9.0.0 or newer, for the AI tools.
- Optional: **MCEconomy** 3.0.0 or newer, for buying pass levels.
- No external database is required by default (SQLite). MySQL, PostgreSQL,
  MongoDB, or a reachable MCEngine central server are needed only when
  configured as the backend.

This repository is a plugin extension for those servers — it is not a
standalone application.

## License

MCPass is open core. You may use, change and sell it under the
[MCBelith Open Core License](LICENSE), which is the MIT License with one added condition: if
you build on it, fork it, distribute it or sell it, say where the original comes from and
link to <https://github.com/MCBelith/mcpass>.
[Read what this means](https://mcengine.github.io/license/).
