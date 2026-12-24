---
name: cut-a-release
description: Prepare an MCPass release branch so the Publish and Release workflows ship it. Use only when the owner has approved a new version.
metadata:
  tags: agents/skill area/ci
  related: "release-workflows"
  updated: "2026-12-24"
---

# Cut a Release

Outcome: a merged `release/{version}` pull request that makes Publish tag `v{version}` and Release attach `MCPass-{version}.jar`.

## When to Use

- The owner has approved a version number. Never pick or change a version on your own. The version lives in `project-version` of `gradle.properties`, which `plugin.yml` expands; the changelog folder and the tag follow it.

## Steps

1. Branch `release/{version}` from `master` (`{version}` is `Major.Minor.Patch`, no `v`).
2. Set `project-version={version}` in `gradle.properties`.
3. Add `wiki/logs/{Major}/{Minor}/{Patch}/CHANGELOG.md`, following the shape of the latest existing changelog under `wiki/logs/`.
4. Run `./gradlew build` (it needs `GITHUB_ACTOR` and `GITHUB_TOKEN` in the environment).
5. Open the pull request into `master`. Merging it runs `.github/workflows/publish.yml`, then `.github/workflows/release.yml`.

## Verification

- The Publish run is green and the tag `v{version}` exists.
- The Release run is green and the GitHub release carries `MCPass-{version}.jar`.

## Troubleshooting

> [!failure] Publish stops without tagging
> The branch name's `{version}` does not equal `project-version`, or the tag already exists. Fix the version, or rerun Publish with `workflow_dispatch` on `master` after a failed run.

## Related

- [[release-workflows|Release Workflows]]
