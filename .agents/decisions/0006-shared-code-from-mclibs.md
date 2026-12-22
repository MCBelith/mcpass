---
name: 0006 Shared Code from MCLibs
description: MCPass uses the MCLibs server plugin for the account key, the accounts table, the agent contract, scheduling, head textures and the central client, and keeps no copies.
tags:
  - agents/decision
date: 2026-12-22
status: accepted
related:
  - "[[module-layout]]"
  - "[[host-bridges]]"
---

# 0006 Shared Code from MCLibs

## Context

MCPass carried its own copies of code every MCEngine family plugin needs: the account key, the shared `accounts` statements, a mirror of the MCAgents tool interface with a reflective adapter, a scheduler per server, head textures and a central server client.

## Decision

Depend on the MCLibs plugin at runtime (`depend` in `plugin.yml`) and compile against its published `plugin-libs-*` libraries as `compileOnly`. MCAgents stays a `softdepend`: it provides the MCLibs `AgentService`, and MCPass looks it up there. This supersedes the MCAgents half of [[0003-bind-optional-hosts-by-reflection]].

## Consequences

- A change to the agent contract fails the build instead of failing at runtime.
- MCPass needs MCLibs 0.1.0 or newer on the server. The AI tools need MCAgents 7.0.0 or newer.
- One class, `MCPassPlugin`, is the entry point on every server.
- The libraries resolve from GitHub Packages, so a build needs `GITHUB_ACTOR` and `GITHUB_TOKEN`.

## Evidence

- `build.gradle`, `platforms/engine/src/main/resources/plugin.yml`, [[2026-12-22-optimize-plugin]]
