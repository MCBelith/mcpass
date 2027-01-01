---
name: maintain-agent-docs
description: How the MCPass agent docs are organized and how to keep them current. Use at the start and end of every task that changes this repository.
metadata:
  tags: agents/skill area/agent-docs
  related: "project-status history-index"
  updated: "2026-12-26"
---

# Maintain Agent Docs

Outcome: `AGENTS.md` and `.agents/**` stay accurate after every change to this repository.

## Audience and Scope

- `AGENTS.md` and everything under `.agents/` are written for AI agents. Human-facing docs are `README.md`, `DESIGN.md` and `wiki/`; reference them by path, never copy them into `.agents/`.
- These docs describe only the MCPass repository. Other plugins (MCAgents, MCEconomy, MCMultiverse, MCRealm) appear only at the contract level (package names, class names, shared table names), with no links into their repositories.
- `.agents/plans/` is local scratch, ignored by `.gitignore`, and never committed.

## Folder Map

| Folder | Holds |
|---|---|
| `.agents/architecture/` | Module layout and boundaries |
| `.agents/gradle/` | Gradle build configuration |
| `.agents/ci/` | GitHub Actions workflows and version carriers |
| `.agents/common/` | The `common` module: accounts and storage |
| `.agents/bukkit/` | The `bukkit` module: host bridges |
| `.agents/platforms/` | `plugin.yml` and the setting defaults |
| `.agents/wiki/` | Rules for keeping `README.md` and `wiki/` in sync |
| `.agents/skills/{skill-name}/SKILL.md` | Procedures, one folder per skill. |
| `.agents/state/` | `project-status.md`, `open-work.md`, `known-issues.md` (present tense only) |
| `.agents/history/{YYYY}/{MM}/` | Append-only change records, plus `history-index.md` |
| `.agents/decisions/` | `{NNNN}-{slug}.md` records, plus `decisions-index.md` |

## Naming and Links

- File names are lowercase kebab-case `.md` and unique across all of `.agents/`.
- History entries are `{YYYY-MM-DD}-{slug}.md`; decisions are `{NNNN}-{slug}.md`, numbered sequentially and never reused.
- Inside `.agents/`, link with wikilinks by file name only: `[[account-model]]`, `[[account-model#Tables]]`, `[[account-model\|Account Model]]` inside tables. Quote wikilinks in YAML.
- `AGENTS.md` uses relative Markdown links such as `.agents/common/account-model.md`, never wikilinks.

## Skills

- `.agents/skills/` is for changing this repository. `skills/{plugin}-{verb}-{noun}/SKILL.md` at the root is for developers of other plugins and is published on the website, so only the public contract goes in.
- Every skill does one job and stands alone: an agent needs no other file to follow it. Links are only optional "Related".
- When a function of `MCPassProvider` changes, the `skills/` file that shows it changes in the same commit.

## Frontmatter

- Every file starts on line 1 with YAML frontmatter whose first two keys are `name` (Title Case title) and `description` (one or two sentences).
- Optional keys: `tags`, `aliases`, `related`, `updated`, `date`, `status`, `source-paths`.
- Exactly one type tag: `agents/entry`, `agents/overview`, `agents/domain`, `agents/skill`, `agents/state`, `agents/history` or `agents/decision`.

## Steps

1. At the start of a task, read `AGENTS.md`, [[project-status]], [[open-work]] and [[known-issues]], then the docs and skills whose `source-paths` cover the paths you will touch.
2. While working, update the owning doc as soon as a change makes it wrong: module or directory changes update [[module-layout]] and the Repository Map in `AGENTS.md`; command or workflow changes update the owning skill; dependency or version changes update [[project-status]].
3. Record unfinished work in [[open-work]] and new bugs or limits in [[known-issues]]; remove items once they are done or fixed.
4. Record a significant technical choice as a new decision and add it to [[decisions-index]].
5. When you create, rename or remove an `.agents/` file, update `AGENTS.md` and every wikilink to it.
6. At the end, add `.agents/history/{YYYY}/{MM}/{YYYY-MM-DD}-{slug}.md`, put it at the top of [[history-index]], update [[project-status]] (snapshot, health, Last Change), and set `updated` on every file you changed or re-verified.
7. Check: no duplicate file names under `.agents/`, every file starts with `---`, every wikilink resolves, and every relative link in `AGENTS.md` resolves.
