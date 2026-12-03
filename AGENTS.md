---
name: Agent Entry File
description: Summary of the MCPass repository for agents, with links to the detailed files under .agents/.
---

# MCPass

MCPass is a pass plugin for SpigotMC, PaperMC and Folia, shipped as one universal
jar. Players own passes with points, an active pass and levels bought with
MCEconomy currency. Every pass belongs to an account in the shared `accounts`
table.

## Modules

| Module | Role |
|---|---|
| `api` | Pure Java contracts and models. Published. |
| `common` | `MCPassProvider`, accounts, levels and the storage backends. Published. |
| `tools` | Pure Java MCAgents AI tools. Published. |
| `bukkit` | Shared plugin core: commands, GUIs, editor, schedulers, host bridges. Published. |
| `platforms:spigotmc`, `papermc`, `foliamc` | Thin entry points. |
| `platforms:engine` | The universal entry point and the only distributed jar. |

## Key boundaries

* `api`, `common` and `tools` never import a platform or host plugin type.
* MCAgents and MCEconomy are optional and bound by reflection, never at build time.
* Pass data is keyed by `(account_type, account_uuid)`.
* Never change `project-version` in `gradle.properties` without the owner's approval.

Branching, commits, pull requests and the plan workflow follow the owner's shared
conventions and are not restated in this repository.

## Where to read next

| Need | File |
|---|---|
| Every agent file | [`.agents/index/root-index.md`](.agents/index/root-index.md) |
| Layout, commands, tests, config | [`.agents/wiki/context/repository-map.md`](.agents/wiki/context/repository-map.md) |
| Rules for any change | [`.agents/rules/repository.md`](.agents/rules/repository.md) |
| Accounts and tables | [`.agents/knowledge/account-model.md`](.agents/knowledge/account-model.md) |
| MCAgents and MCEconomy bridges | [`.agents/knowledge/host-bridges.md`](.agents/knowledge/host-bridges.md) |
| Repeatable tasks (backend, AI tool, subcommand) | [`.agents/index/skills-index.md`](.agents/index/skills-index.md) |
| Prior work | [`.agents/index/memory-index.md`](.agents/index/memory-index.md) |
