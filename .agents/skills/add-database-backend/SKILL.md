---
name: add-database-backend
description: Add an IMCPassDB storage backend with its database.type value, driver, config block and test. Use when MCPass must store passes in a new database.
metadata:
  tags: agents/skill area/common/db
  related: "account-model plugin-descriptors"
  updated: "2026-12-24"
---

# Add a Database Backend

Outcome: a new `database.type` value backed by an `IMCPassDB` implementation, with its driver, config block, tests and docs.

## When to Use

- A new storage backend must implement `api/db/IMCPassDB`. The rules it must keep:

- Passes are keyed by `(account_type, account_uuid, mcpass_id)`. Pass definitions are keyed by pass id, item pages by `(pass_id, index)`.
- SQL tables are `mcpass_accounts`, `mcpass_id` and `mcpass_items`, plus the shared `accounts` table that MCLibs `SharedAccounts` creates and fills. Never write its statement here. `mcpass_accounts` has a foreign key onto `accounts`, so insert the account row before a pass is first written.

## Steps

1. **Implement the contract.** Create the backend in `common/src/main/java/io/github/mcbelith/mcpass/common/db/` implementing every method of `IMCPassDB`, returning a `CompletableFuture` that never blocks the server thread and fails when the call did not work. For a SQL server extend `AbstractSqlDB` and pass it the dialect, the driver class and how to open a connection, as `MySQLDB` does. A server with statements of its own needs a `SqlDialect` constant, and MCLibs must know its `accounts` table first.
2. **Register the type.** Add a case, with any aliases, to `MCPassManager.createDatabase`, reading each setting through `stringOption` or `intOption` with a default.
3. **Map the config section.** If an alias does not match its section name, add it to the `switch` in `StorageBootstrap.options`, and add the type to the "supported" list `MCPassLifecycle` logs.
4. **Declare the driver.** A driver that MCLibs does not list yet goes into the `plugin.yml` of MCLibs (`MCEngine/plugin-libs`) first, and MCLibs is released. It goes in `common/build.gradle` as `compileOnly`, at the version MCLibs lists, when `common` compiles against it. Never add a `libraries` block here and never shade a driver.
5. **Add the config block.** Add the `database.{type}` section to `platforms/engine/src/main/resources/config.yml`.
6. **Test.** Extend `MCPassManagerCreateDatabaseTest` with the type and its aliases, add the backend to `StorageFailureTest`, and add round-trip coverage beside the `SQLite*Test` classes in `common/src/test/java`.
7. **Docs.** Update the storage backend section of `wiki/environment.md`, "Storage layer" in `wiki/system.md`, and `.agents/platforms/plugin-descriptors.md`.

## Verification

- Run `./gradlew build` (it needs `GITHUB_ACTOR` and `GITHUB_TOKEN` with `read:packages` in the environment); `MCPassManagerCreateDatabaseTest` must pass.

## Related

- [[account-model|Account Model]]
