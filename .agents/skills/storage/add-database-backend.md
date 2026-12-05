---
name: Add a Database Backend
description: Add an IMCPassDB storage backend with its database.type value, driver, config block and test. Use when MCPass must store passes in a new database.
tags:
  - agents/skill
  - area/common/db
related:
  - "[[account-model]]"
  - "[[plugin-descriptors]]"
updated: 2026-12-04
---

# Add a Database Backend

Outcome: a new `database.type` value backed by an `IMCPassDB` implementation, with its driver, config block, tests and docs.

## When to Use

- A new storage backend must implement `api/db/IMCPassDB`. The tables, keys and shared `accounts` rules it must keep are in [[account-model]].

## Steps

1. **Implement the contract.** Create the backend in `common/src/main/java/io/github/mcbelith/mcpass/common/db/` implementing every method of `IMCPassDB`, returning a `CompletableFuture` that never blocks the server thread. For a SQL dialect extend `AbstractSqlDB` and supply `openConnection()`, `sharedAccounts()`, `schemaStatements()`, `insertPassIgnoreSql()`, `addPointsSql()`, `upsertPassDefinitionSql()` and `upsertPassItemsSql()`, as `MySQLDB` does. A new SQL dialect also needs a `SharedAccounts` constant and its canonical `common/src/main/resources/schema/accounts/{dialect}.sql`, copied byte for byte.
2. **Register the type.** Add a case, with any aliases, to `MCPassManager.createDatabase`, reading each setting through `stringOption` or `intOption` with a default.
3. **Map the config section.** If an alias does not match its section name, add it to the `switch` in `AbstractMCPassPlugin.databaseOptions`, and add the type to the "supported" list logged in `setupDatabase`.
4. **Declare the driver.** A driver the server does not ship goes in `platforms/engine/build.gradle` as `compileOnly` (and in `common/build.gradle` when `common` compiles against it), plus under `libraries:` in all four `plugin.yml` files. Never shade it.
5. **Add the config block.** Add the `database.{type}` section to all four `config.yml` files ([[plugin-descriptors]]).
6. **Test.** Extend `MCPassManagerCreateDatabaseTest` with the type and its aliases, and add round-trip coverage beside the `SQLite*Test` classes in `common/src/test/java`.
7. **Docs.** Update the storage backend section of `wiki/environment.md`, "Storage layer" in `wiki/system.md`, and the `database.type` list in [[plugin-descriptors#config.yml]].

## Verification

- Run the build from [[build-and-test]]; `MCPassManagerCreateDatabaseTest` and `SharedAccountsTest` must pass.

## Related

- [[account-model|Account Model]]
