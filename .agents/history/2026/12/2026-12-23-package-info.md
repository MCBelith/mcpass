---
name: 2026-12-23 Package Descriptions
description: Task record for adding package-info.java to every MCPass package that had none; closes with release 0.11.1.
tags:
  - agents/history
  - area/docs
date: 2026-12-23
---

# Package Descriptions

**Status:** done, merged through release 0.11.1

## Goal

The owner wants a `package-info.java` in every source package.

## Tasks

| # | Title | Branch |
|---|---|---|
| 1 | Describe every package | `docs/package-info` |
| 2 | Release 0.11.1 | `release/0.11.1` |

## Progress

### Task 1: docs/package-info

- 5 packages got a one-sentence description. A new package needs one too.
- No other code changed. `./gradlew build` passes.

### Task 2: release/0.11.1

- `project-version` is 0.11.1, a patch because behavior is the same.
