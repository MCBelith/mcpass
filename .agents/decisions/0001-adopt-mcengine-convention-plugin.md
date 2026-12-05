---
name: 0001 Adopt the MCEngine Convention Plugin
description: The build applies the shared io.github.mcengine.build-logic plugin and the release workflows call MCEngine/actions.
tags:
  - agents/decision
date: 2026-11-08
status: accepted
related:
  - "[[gradle-build]]"
  - "[[release-workflows]]"
---

# 0001 Adopt the MCEngine Convention Plugin

## Context

Build logic (toolchain, publishing, Shadow) and release workflows were maintained in this repository by hand.

## Decision

The root `build.gradle` applies `io.github.mcengine.build-logic` `0.1.0` and sets only what differs (`publishedModules` adds `tools`, `pomUrl`, the `mcbelith` developer). `.github/workflows/publish.yml` and `release.yml` are thin callers of `MCEngine/actions`.

## Consequences

- Toolchain, repositories and publishing change only by bumping the plugin version.
- Configuring the build needs `GITHUB_ACTOR` and `GITHUB_TOKEN` to resolve the plugin from GitHub Packages.

## Evidence

- `build.gradle`, `settings.gradle`, `.github/workflows/`
- [[2026-11-08-mcpass-modernize]] (tasks 2 and 3)
