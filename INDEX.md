# Repository Index

This file is the entry point for understanding the project structure. Agents
MUST read it first, and keep it updated whenever the structure or indexed
content of this repository changes. It reflects only the files and directories
that exist in this repository.

Agent rules live in this repository's [`AGENTS.md`](AGENTS.md).

## Root Files

| Directory / File | Purpose |
|---|---|
| [`./`](./) | Repository root directory. |
| [`INDEX.md`](INDEX.md) | This project structure index. |
| [`README.md`](README.md) | Human-facing project overview. |
| [`AGENTS.md`](AGENTS.md) | Agent rules and workflow for this repository. |
| [`DESIGN.md`](DESIGN.md) | Shared "Silver Glass" design system reference. |
| [`build.gradle`](build.gradle) | Root build: applies the MCEngine convention plugin `io.github.mcengine.build-logic`. |
| [`settings.gradle`](settings.gradle) | Gradle module inclusion and the convention plugin repository. |
| [`gradle.properties`](gradle.properties) | Project identity and version. |
| [`gradlew`](gradlew) | Gradle wrapper (Unix). |
| [`gradlew.bat`](gradlew.bat) | Gradle wrapper (Windows). |
| [`gradle/`](gradle/) | Gradle wrapper and version catalog. |
| [`.gitignore`](.gitignore) | Git ignore configuration. |
| [`.gitattributes`](.gitattributes) | Git attributes configuration. |
| [`.devcontainer/`](.devcontainer/) | Java 25 development container configuration. |
| [`.github/workflows/publish.yml`](.github/workflows/publish.yml) | Publish: tests, publishes the libraries and tags `v{version}` when a `release/{version}` pull request merges (calls `MCEngine/actions`). |
| [`.github/workflows/release.yml`](.github/workflows/release.yml) | Release: attaches `MCPass-{version}.jar` to the GitHub release after Publish (calls `MCEngine/actions`). |
| [`.agents/memory/tasks/`](.agents/memory/tasks/) | Task records: the agreed plan and per-task log of multi-step work. |

## Source Modules / Architecture

The build is a Gradle multi-project defined in `settings.gradle`
(`rootProject.name = mcpass`). Pure Java modules (`api`, `common`) never import
a platform type; platform code lives in `bukkit` and the four `platforms:*`
entry points. All packages sit under `io.github.mcbelith.mcpass`. MCPass does
not read MCIdentity: every pass belongs to the player account. No module declares
an MCIdentity build dependency, so the project compiles with no authenticated
package registry.

### `api` — pure Java contracts

Interfaces and models only, no implementation.

| Directory / File | Purpose |
|---|---|
| [`api/`](api/) | API module root. |
| [`api/build.gradle`](api/build.gradle) | API module build configuration. |
| [`api/src/main/java/io/github/mcbelith/mcpass/api/`](api/src/main/java/io/github/mcbelith/mcpass/api/) | Root contracts, including `PassProvider`. |
| [`api/src/main/java/io/github/mcbelith/mcpass/api/model/`](api/src/main/java/io/github/mcbelith/mcpass/api/model/) | The `MCPass` pass record and `MCPassDefinition` pass definition interfaces, the `Account` key, and `PassCurrencies`, the reserved-currency rule. |
| [`api/src/main/java/io/github/mcbelith/mcpass/api/db/`](api/src/main/java/io/github/mcbelith/mcpass/api/db/) | The `IMCPassDB` persistence contract. |

### `common` — cross-platform data layer

Selectable storage backends behind `IMCPassDB`: SQLite (default), MySQL,
PostgreSQL, MongoDB, or the MCPass central server.

| Directory / File | Purpose |
|---|---|
| [`common/`](common/) | Common module root. |
| [`common/build.gradle`](common/build.gradle) | Common module build configuration. |
| [`common/src/main/java/io/github/mcbelith/mcpass/common/`](common/src/main/java/io/github/mcbelith/mcpass/common/) | `MCPassProvider` (facade + RAM active-pass cache) and `MCPassManager` (backend factory). |
| [`common/src/main/java/io/github/mcbelith/mcpass/common/account/`](common/src/main/java/io/github/mcbelith/mcpass/common/account/) | `AccountResolver` and `AccountLookup`: which account owns a player's passes (always the player). |
| [`common/src/main/java/io/github/mcbelith/mcpass/common/level/`](common/src/main/java/io/github/mcbelith/mcpass/common/level/) | `PassLevelService`, `PassEconomy`, and `LevelPurchase`: buying the next pass level. |
| [`common/src/main/java/io/github/mcbelith/mcpass/common/model/`](common/src/main/java/io/github/mcbelith/mcpass/common/model/) | `SimpleMCPass` and `SimpleMCPassDefinition`, the immutable pass and definition values. |
| [`common/src/main/java/io/github/mcbelith/mcpass/common/db/`](common/src/main/java/io/github/mcbelith/mcpass/common/db/) | `AbstractSqlDB` and the `SQLiteDB`, `MySQLDB`, `PostgreSQLDB`, and `MongoDB` backends, and `SharedAccounts`, the shared `accounts` table per dialect. |
| [`common/src/main/resources/schema/accounts/`](common/src/main/resources/schema/accounts/) | The canonical `accounts` statement for SQLite, MySQL, and PostgreSQL, byte for byte, pinned by `SharedAccountsTest`. |
| [`common/src/main/java/io/github/mcbelith/mcpass/common/central/`](common/src/main/java/io/github/mcbelith/mcpass/common/central/) | `MCPassCentralServer`, the REST backend. |
| [`common/src/test/java/io/github/mcbelith/mcpass/common/`](common/src/test/java/io/github/mcbelith/mcpass/common/) | Provider, factory, account resolver, SQLite round-trip, shared accounts, and pass level tests. |

### `tools` — MCAgents AI tools

Pure Java. The read-only MCAgents tools and the reflective adapter that exposes
them without compiling against MCAgents.

| Directory / File | Purpose |
|---|---|
| [`tools/`](tools/) | Tools module root. |
| [`tools/build.gradle`](tools/build.gradle) | Tools module build (`compileOnly` api, published as `mcpass-tools`). |
| [`tools/src/main/java/io/github/mcbelith/mcpass/tools/`](tools/src/main/java/io/github/mcbelith/mcpass/tools/) | `PluginTool`, `ToolCaller`, `MCAgentsToolAdapter`, `PassToolPort`, `PassTools`, and the `mcpass_get_my_passes`, `mcpass_get_my_active_pass`, `mcpass_list_passes` tools. |
| [`tools/src/test/java/io/github/mcbelith/mcpass/tools/`](tools/src/test/java/io/github/mcbelith/mcpass/tools/) | Tool and adapter tests. |

### `bukkit` — shared Bukkit platform core

Reused by every platform entry point. The only module that talks to MCAgents and
MCEconomy, and it does so reflectively rather than by compiling against them.

| Directory / File | Purpose |
|---|---|
| [`bukkit/`](bukkit/) | Bukkit module root. |
| [`bukkit/build.gradle`](bukkit/build.gradle) | Bukkit module build (no MCIdentity dependency). |
| [`bukkit/src/main/java/io/github/mcbelith/mcpass/bukkit/`](bukkit/src/main/java/io/github/mcbelith/mcpass/bukkit/) | `AbstractMCPassPlugin`, the shared enable/disable lifecycle and database wiring. |
| [`bukkit/src/main/java/io/github/mcbelith/mcpass/bukkit/commands/`](bukkit/src/main/java/io/github/mcbelith/mcpass/bukkit/commands/) | The `/mcpass` command executor. |
| [`bukkit/src/main/java/io/github/mcbelith/mcpass/bukkit/tabcompleter/`](bukkit/src/main/java/io/github/mcbelith/mcpass/bukkit/tabcompleter/) | Tab completion for `/mcpass`. |
| [`bukkit/src/main/java/io/github/mcbelith/mcpass/bukkit/agents/`](bukkit/src/main/java/io/github/mcbelith/mcpass/bukkit/agents/) | The MCAgents boundary: `MCAgentsBridge` (reflective tool registration) and `BukkitPassToolPort`. |
| [`bukkit/src/main/java/io/github/mcbelith/mcpass/bukkit/economy/`](bukkit/src/main/java/io/github/mcbelith/mcpass/bukkit/economy/) | The MCEconomy boundary: `MCEconomyBridge` (reflective level payments). |
| [`bukkit/src/main/java/io/github/mcbelith/mcpass/bukkit/listeners/`](bukkit/src/main/java/io/github/mcbelith/mcpass/bukkit/listeners/) | Pass activation + active pass cache warm up on join and eviction on quit, the read-only GUI click listener, and the editor click/drag listener. |
| [`bukkit/src/main/java/io/github/mcbelith/mcpass/bukkit/gui/`](bukkit/src/main/java/io/github/mcbelith/mcpass/bukkit/gui/) | The multi-tier pass menus with pagination and fillers, the database-backed head resolver, and the two-tier item editor (selection + editor). |
| [`bukkit/src/main/java/io/github/mcbelith/mcpass/bukkit/scheduler/`](bukkit/src/main/java/io/github/mcbelith/mcpass/bukkit/scheduler/) | The `PlatformScheduler` abstraction, `Schedulers` registry, and Bukkit implementation. |
| [`bukkit/src/main/java/io/github/mcbelith/mcpass/bukkit/util/`](bukkit/src/main/java/io/github/mcbelith/mcpass/bukkit/util/) | The pass head item helper, skull texture helper, and the Base64 inventory serializer. |

### Platform entry points — [`platforms/`](platforms/)

Each module supplies a concrete plugin entry extending the bukkit core, plus its
`plugin.yml` and `config.yml`.

| Module | Path | Purpose |
|---|---|---|
| [`platforms/spigotmc/`](platforms/spigotmc/) | SpigotMC entry point (`spigotmc` package) and resources. |
| [`platforms/papermc/`](platforms/papermc/) | PaperMC entry point (`papermc` package) and resources. |
| [`platforms/foliamc/`](platforms/foliamc/) | Folia entry point (`foliamc` package), its regionized scheduler, and resources. |
| [`platforms/engine/`](platforms/engine/) | Universal entry point (`engine` package). `MCPassEnginePlugin` detects the running server at enable time and installs the matching scheduler, so a single shaded jar supports SpigotMC, PaperMC, and Folia. |

## Documentation

| Directory / File | Purpose |
|---|---|
| [`wiki/`](wiki/) | Human-facing documentation root directory. |
| [`wiki/api.md`](wiki/api.md) | Developer API usage for `MCPassProvider`. |
| [`wiki/editor.md`](wiki/editor.md) | In-game pass item editor, head textures, and account types. |
| [`wiki/environment.md`](wiki/environment.md) | Environment configuration and variables. |
| [`wiki/ai-tools.md`](wiki/ai-tools.md) | The MCAgents AI tools and how they are bound. |
| [`wiki/levels.md`](wiki/levels.md) | Pass levels sold for a per-pass MCEconomy currency, the reserved currencies, and `/pass`. |
| [`wiki/logs/0/6/0/CHANGELOG.md`](wiki/logs/0/6/0/CHANGELOG.md) | Release notes for 0.6.0. |
| [`wiki/logs/0/7/0/CHANGELOG.md`](wiki/logs/0/7/0/CHANGELOG.md) | Release notes for 0.7.0. |
| [`wiki/logs/0/8/0/CHANGELOG.md`](wiki/logs/0/8/0/CHANGELOG.md) | Release notes for 0.8.0. |
| [`wiki/logs/0/9/0/CHANGELOG.md`](wiki/logs/0/9/0/CHANGELOG.md) | Release notes for 0.9.0. |
| [`wiki/logs/0/10/0/CHANGELOG.md`](wiki/logs/0/10/0/CHANGELOG.md) | Release notes for 0.10.0. |
| [`wiki/requirements.md`](wiki/requirements.md) | Project requirements. |
| [`wiki/system.md`](wiki/system.md) | System architecture documentation. |
