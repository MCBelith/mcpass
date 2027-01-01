---
name: 0011 Settings From MCLibs
description: There is no config.yml; MCLibs keeps the settings in a database that servers can share.
tags:
  - agents/decision
date: 2026-12-26
status: accepted
---

# 0011 Settings From MCLibs

## Context

The owner wants servers that share a database to share settings, an AI that changes settings, and prompts without the tools of every plugin.

## Decision

- `DefaultSettings` in `bukkit` holds the defaults and explanations, as YAML text that MCLibs 0.15.0 takes. No jar has a `settings.yml`. `PluginSettings.load` of MCLibs fills `getConfig()` before anything reads it.
- A shared database of MCLibs is the default database of this plugin too, when the plugin has a database.
- `AgentCommands.enable` adds `ask` and `chat`. The AI gets the tools this plugin registered through `AgentServices.register`, and of those the ones whose node the player has.
- A credential is typed by a person and never reaches the AI.

## Consequences

- MCLibs 0.9.0 is needed. MCAgents and MCAgentsChat stay as optional as before.
- A new setting needs only `DefaultSettings` and the code that reads it.
