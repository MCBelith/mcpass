---
name: Add an AI Tool
description: Add an MCAgents AI tool to the tools module with its permission node and tests. Use when MCPass exposes a new read to MCAgents.
tags:
  - agents/skill
  - area/tools
related:
  - "[[host-bridges]]"
  - "[[0004-own-passes-by-player-account]]"
updated: 2026-12-04
---

# Add an AI Tool

Outcome: a new `mcpass_...` tool registered with MCAgents, guarded by its own permission node and covered by tests.

## When to Use

- A new MCAgents AI tool is added to the `tools` module. How tools reach MCAgents is in [[host-bridges]].

## Steps

1. **Write the tool.** Create `tools/src/main/java/io/github/mcbelith/mcpass/tools/{Name}Tool.java` implementing `PluginTool`, modelled on `MyActivePassTool`. Name it `mcpass_...`, return `PassTools.CATEGORIES` from `getCategories()`, and use `PassTools.NO_ARGUMENTS` when it takes none. A tool that reads the caller's data wraps its read in `PassTools.forCaller`, which refuses anyone but an online player; never take a player or account argument.
2. **Need other data?** Add the read to `PassToolPort`, implement it in `bukkit/agents/BukkitPassToolPort`, and add it to the test `FakePort`.
3. **Register it.** Add the tool to `PassTools.all`. `AbstractMCPassPlugin` hands that list to `MCAgentsBridge.register`.
4. **Permission node.** Add `mcpass.tool.{name}` under `permissions:` and as a child of `mcpass.tool.*` in all four `plugin.yml` files ([[plugin-descriptors#^four-descriptors]]).
5. **Test.** Add cases to `PassToolsTest`.
6. **Docs.** Add the tool to the tool and permission tables in `wiki/ai-tools.md`.

## Verification

- Run the build from [[build-and-test]]; `PassToolsTest.namesAreUniqueAndCategorized` and `ToolPermissionTest` must pass.

## Related

- [[host-bridges|Host Bridges]]
