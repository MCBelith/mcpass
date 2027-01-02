---
name: add-ai-tool
description: Add an MCAgents AI tool to the tools module with its permission node and tests. Use when MCPass exposes a new read to MCAgents.
metadata:
  tags: agents/skill area/tools
  related: "host-bridges 0004-own-passes-by-player-account"
  updated: "2026-12-24"
---

# Add an AI Tool

Outcome: a new `mcpass_...` tool registered with MCAgents, guarded by its own permission node and covered by tests.

## When to Use

- A new MCAgents AI tool is added to the `tools` module. `MCPassLifecycle` registers the tools through the MCLibs `AgentServices`; MCAgents is optional, so never import an MCAgents class.

## Steps

1. **Write the tool.** Create `tools/src/main/java/io/github/mcbelith/mcpass/tools/{Name}Tool.java` extending `PassTool`, modelled on `MyActivePassTool`. Name it `mcpass_...`. `PassTool` supplies the category, the permission node and an empty argument schema. A tool that reads the caller's data wraps its read in `PassTools.forCaller`, which refuses anyone but an online player; never take a player or account argument. A tool that changes passes is a `PassOrderTool` in `PassTools.orders`.
2. **Need other data?** Add the read to `PassToolPort`, implement it in `bukkit/agents/BukkitPassToolPort` by calling `MCPassProvider`, and add it to the test `FakePort`.
3. **Register it.** Add the tool to `PassTools.all`. `MCPassLifecycle` hands that list to the MCLibs `AgentServices`.
4. **Permission node.** Add `mcpass.tool.{name}` under `permissions:` and as a child of `mcpass.tool.*` in `bukkit/src/main/resources/plugin.yml`, with `default: true` for a read every player may use.
5. **Test.** Add cases to `PassToolsTest`.
6. **Docs.** Add the tool to the tool and permission tables in `wiki/ai-tools.md`.

## Verification

- Run `./gradlew build` (it needs `GITHUB_ACTOR` and `GITHUB_TOKEN` with `read:packages` in the environment); `PassToolsTest.namesAreUniqueAndCategorized` and `ToolPermissionTest` must pass.

## Related

- [[host-bridges|Host Bridges]]
