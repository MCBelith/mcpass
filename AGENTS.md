# Agent Instructions & Workflow — mcpass

These rules govern automated work in **this repository only** (`MCBelith/mcpass`).
Do not cross-reference another repository's agent rules.

## Iron Rules

* **Platform Specification:** The cloud hosting platform for this repository is
  **github.com**. It is recorded in the first section of `README.md`.
* **Project Hosting Validation:** The project hosting information must stay in
  the first section of `README.md` as clickable links, exactly in this format:
  ```markdown
  # Project Overview

  * **Platform:** [github.com](https://github.com)
  * **Organization:** [MCBelith](https://github.com/MCBelith)
  * **Repository:** [mcpass](https://github.com/MCBelith/mcpass)
  ```

## Strict Rules & Execution

* **Initialization (Read & Understand):**
  1. **Structure (`INDEX.md`):** Always read `INDEX.md` first to understand the
     project structure, and update it whenever the structure changes.
  2. **Context (`README.md`):** Always read `README.md` for the project goals and
     to verify the hosting information.
* **Execution:** Create a solid plan and write code module-by-module. Test with
  the project's standard suite — `./gradlew test` (the pure-Java `api`/`common`
  modules carry the unit tests) — and fix any errors. Verify code security for
  modified files before completing the task.
* **Modularity:** Keep the module boundaries intact — `api`, `common`, and `tools` are
  pure Java and must never import a Bukkit, platform, MCIdentity, or MCAgents type. Platform
  code lives only in `bukkit` and the `platforms:*` modules; MCIdentity is
  consumed only from `bukkit`, and MCAgents only through the reflective adapter in
  `tools` and `bukkit/agents`.
* **Account binding (project rule):** All pass data MUST be keyed by an
  account, `(account_type, account_uuid)`, chosen through `AccountResolver`:
  the active identity (`identity`) when MCIdentity is bound, the player
  (`player`) when MCIdentity is not installed. MCIdentity is a soft dependency.
  Never fall back from an identity to a player account while MCIdentity is
  installed, and never hardcode an account type in new account-touching code.
* **Dashes:** Use dashes (`-`) only in file/directory names and branch names.
  Avoid them in variable names, database schemas, and prose unless a convention
  requires it.
* **Versioning:** A newly created project starts at `0.0.0`. Every pull request
  must update the version using Semantic Versioning (`Major.Minor.Patch`). If the
  version has not changed before merge, ask the user whether to bump it.
* **Documents:** The root `README.md` contains only an overview. The project
  keeps `wiki/requirements.md`, `wiki/api.md`, `wiki/environment.md`, and
  `wiki/system.md`; any additional docs go in `wiki/` with lowercase,
  hyphenated names (e.g. `wiki/getting-started.md`).
* **Environment:** Do not create a `.env.example`. Document required environment
  variables in `wiki/environment.md` using code blocks and placeholder values
  such as `your_github_token`. Infrastructure examples also live only in
  `wiki/environment.md`.

## Universal Repository Index Template

When creating or updating `INDEX.md`, follow the structure already in this
repository's `INDEX.md`: a **Root Files** table, one **Source Modules** block per
module (`api`, `common`, `bukkit`, and the `platforms:*` entry points), and a
**Documentation** table. Every single file or directory listed gets its own row.

## Agent Directories

Any agent-specific files for this repository live under its own `.agents/`
directory and must not reference another repository's `.agents/`.
* `.agents/skills/` — skill definitions and execution steps.
* `.agents/tools/` — tool definitions and schemas.
* `.agents/knowledge/` — domain-specific context.
* `.agents/personas/` — roles to adopt.
* `.agents/ethics/` — safety bounds and constraints.

## Git & Branching Workflow (STRICT)

* **No Master/Main:** Never work directly on `main` or `master`.
* **Branch Naming & Validation:** Branches must follow `{type}/{primary-noun}`
  (e.g. `feat/mcpass-plugin`). Allowed types: `feat`, `fix`, `docs`, `style`,
  `refactor`, `perf`, `test`, `build`, `ci`, `chore`, `revert`. Never use preset
  prefixes such as `claude/` or `codex/`; if such a branch is created, recreate
  it with a compliant name and delete the local non-compliant branch.
* **Commits:** Use Conventional Commits (`type[optional scope]: description`) in
  plain text with **no links** or issue IDs. Check the diff before committing.
* **Pull Requests:** Open only when asked. Provide a detailed report of
  added/modified/deleted features. PR titles and descriptions contain **no
  links**.
