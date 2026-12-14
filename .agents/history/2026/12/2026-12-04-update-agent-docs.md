---
name: 2026-12-04 Update Agent Docs
description: Rebuilt AGENTS.md and .agents/ into the domain, skills, state, history and decisions layout with the required frontmatter and wikilinks.
tags:
  - agents/history
  - area/agent-docs
date: 2026-12-04
related:
  - "[Maintain Agent Docs](../../../skills/maintain-agent-docs/SKILL.md)"
---

# 2026-12-04 Update Agent Docs

## Summary

The agent docs used index/, rules/, knowledge/, docs/, wiki/context/ and memory/ folders with relative Markdown links. They were rebuilt into domain folders named after the repository structure, plus skills, state, history and decisions, with the required frontmatter and wikilinks. No code, build file or version changed.

## Changes

- Created: `.agents/build/gradle-build.md`, `.agents/ci/release-workflows.md`, `.agents/platforms/plugin-descriptors.md`, `.agents/skills/build/build-and-test.md`, `.agents/skills/release/cut-a-release.md`, `.agents/skills/agent-docs/maintain-agent-docs.md`, `.agents/state/project-status.md`, `.agents/state/open-work.md`, `.agents/state/known-issues.md`, `.agents/decisions/decisions-index.md`, `.agents/decisions/0001-adopt-mcengine-convention-plugin.md`, `.agents/decisions/0002-key-passes-by-account.md`, `.agents/decisions/0003-bind-optional-hosts-by-reflection.md`, `.agents/decisions/0004-own-passes-by-player-account.md`, `.agents/decisions/0005-reference-shared-accounts-table.md`, `.agents/history/history-index.md`, this entry.
- Moved and updated: `.agents/wiki/context/repository-map.md` to `.agents/architecture/module-layout.md`; `.agents/knowledge/account-model.md` to `.agents/common/account-model.md`; `.agents/knowledge/host-bridges.md` to `.agents/bukkit/host-bridges.md`; `.agents/docs/wiki-sync-rules.md` to `.agents/wiki/wiki-sync-rules.md`.
- Moved: `.agents/memory/tasks/*.md` to `.agents/history/2026/11/{date}-{slug}.md` (five records, content kept, frontmatter and title updated).
- Updated: `AGENTS.md`, `.agents/skills/commands/add-subcommand.md`, `.agents/skills/storage/add-database-backend.md`, `.agents/skills/tools/add-ai-tool.md`.
- Removed: `.agents/index/root-index.md`, `.agents/index/agents-index.md`, `.agents/index/skills-index.md`, `.agents/index/memory-index.md` (replaced by `AGENTS.md`); `.agents/rules/repository.md` (split into the module layout, Gradle build, release workflows and wiki sync docs).

## Verification

- Duplicate file name, frontmatter, wikilink and `AGENTS.md` relative link checks: pass.
- `./gradlew build`: not run (the Java 25 toolchain could not be downloaded in this environment).

## Agent Docs Updated

- [Maintain Agent Docs](../../../skills/maintain-agent-docs/SKILL.md): created; describes this layout.
- [[project-status]]: created.

## Follow-ups

- [ ] Run `./gradlew build` and record the result in [[project-status]].
