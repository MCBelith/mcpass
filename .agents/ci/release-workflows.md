---
name: Release Workflows
description: The GitHub Actions workflows that publish and release MCPass, and every place the version is carried.
tags:
  - agents/domain
  - area/ci
related:
  - "[Cut a Release](../skills/cut-a-release/SKILL.md)"
  - "[[0001-adopt-mcengine-convention-plugin]]"
source-paths:
  - .github/workflows/
  - gradle.properties
  - wiki/logs/
updated: 2026-12-22
---

# Release Workflows

Both workflows are thin callers of the shared `MCEngine/actions` reusable workflows. No workflow runs on an ordinary push or pull request.

## Structure

| File | Trigger | What it does |
|---|---|---|
| `.github/workflows/publish.yml` | A merged pull request from a `release/{version}` branch into `master`, or `workflow_dispatch` | Calls `MCEngine/actions/.github/workflows/publish.yml@master`: checks `{version}` equals `project-version`, builds, tests, publishes the library modules to GitHub Packages, then tags `v{version}`. Stops if the tag exists. |
| `.github/workflows/release.yml` | Completion of a successful Publish run, or `workflow_dispatch` with an optional `tag` input | Calls `MCEngine/actions/.github/workflows/release.yml@master`: builds `MCPass-{version}.jar` from `platforms/engine` and attaches it to the GitHub release, with `wiki/logs/{Major}/{Minor}/{Patch}/CHANGELOG.md` as notes. |

## Version Carriers

Never change any of these without explicit approval from the owner.

| Carrier | Where |
|---|---|
| `project-version` | `gradle.properties` |
| `plugin.yml` version | `platforms/engine/src/main/resources/plugin.yml`, expanded from `${version}` |
| Changelog directories | `wiki/logs/{Major}/{Minor}/{Patch}/CHANGELOG.md` |
| Git tags `v{Major}.{Minor}.{Patch}` | Created by `.github/workflows/publish.yml` |

^version-carriers

## Related

- [Cut a Release](../skills/cut-a-release/SKILL.md): the release procedure.
