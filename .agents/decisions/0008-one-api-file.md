---
name: 0008 One API File
description: MCPassProvider in common is the only declaration of the MCPass API, registered with Bukkit's services manager.
tags:
  - agents/decision
date: 2026-12-24
status: accepted
related:
  - "[[module-layout]]"
---

# 0008 One API File

## Context

The API was spread over the `PassProvider` interface in `api`, a facade with a static `instance`, and `PassLevelService`, which other plugins could not reach.

## Decision

`common/.../MCPassProvider` declares and documents every function. Each makes one call to the class that does the work. `PassProvider` is removed and its account operations moved into `IMCPassDB`, which five backends implement. The plugin registers the provider with Bukkit's `ServicesManager` and unregisters it on disable.

## Consequences

- Plugins built against `PassProvider` or `MCPassProvider.instance` or `hasDatabase()` must load the provider from the services manager. This breaks the published API.
- `shutdown` left the API; only the plugin closes the storage.
- Level buying is part of the API (`describeLevel`, `buyNextLevel`).
- A new function needs its Javadoc in the provider and its work in another class.

## Evidence

- `common/src/main/java/io/github/mcbelith/mcpass/common/MCPassProvider.java`, `common/src/test/java/io/github/mcbelith/mcpass/common/MCPassProviderTest.java`
