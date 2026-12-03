---
name: Repository Rules
description: The standing rules for any change in the MCPass repository.
---

# Repository Rules

Layout and commands live in the [Repository Map](../wiki/context/repository-map.md).

## Code

* **Module boundaries.** `api`, `common` and `tools` are pure Java and never
  import a Bukkit, platform, MCIdentity, MCEconomy or MCAgents type. Platform
  code lives only in `bukkit` and `platforms:*`.
* **No host at build time.** MCAgents and MCEconomy are reached only through the
  reflective bridges in `bukkit` (see [Host Bridges](../knowledge/host-bridges.md)).
  MCIdentity is not used at all.
* **Account keys.** All pass data is keyed by `(account_type, account_uuid)`
  through `AccountResolver`. See [Account Model](../knowledge/account-model.md).
* **Folia.** World and player work goes through `PlatformScheduler` from the
  `Schedulers` registry, never the Bukkit scheduler directly.
* **One jar.** Only `platforms:engine` produces a distributed jar, with one
  `plugin.yml`.

## Verify

A change is verified when `./gradlew build` passes, and a security check of the
modified files finds nothing.

## README

The first section of `README.md` keeps the project hosting links exactly:
platform [github.com](https://github.com), organization `MCBelith`, repository
`mcpass`, each as a clickable link.

## Version carriers

Never change any of these without explicit approval from the owner.

| Carrier | Where |
|---|---|
| `project-version` | `gradle.properties` |
| `plugin.yml` version | `platforms/*/src/main/resources/plugin.yml`, resolved as `${version}` |
| Log directories | `wiki/logs/{Major}/{Minor}/{Patch}/` |
| Git tags `v{Major}.{Minor}.{Patch}` | Created by `.github/workflows/publish.yml` |
