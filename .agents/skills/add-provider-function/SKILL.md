---
name: add-provider-function
description: Adds one public function to MCPassProvider, the API file of MCPass, with its test and its user skill. Use when another plugin, command, menu or tool needs something the provider does not offer yet.
metadata:
  tags: agents/skill area/api
  related: "0008-one-api-file"
  updated: "2026-12-24"
---

# Add a Provider Function

Outcome: one new function in `MCPassProvider` that other plugins and MCPass itself can call.

## When to Use

- Another plugin needs data or an action of MCPass.
- A command, menu, listener or tool would otherwise reach the storage for something other plugins need too.

Not for something only one internal class uses.

## Steps

1. **Pick the class that does the work.** The provider only calls it. Main sources are under `src/main/java/io/github/mcbelith/mcpass/` of each module.

   | The function | The work goes in |
   |---|---|
   | reads or writes stored data | a method of `api/db/IMCPassDB` that returns a `CompletableFuture`, implemented in `common/db/AbstractSqlDB`, `common/db/MongoDB` and `common/central/MCPassCentralServer` |
   | sells or prices a level | `common/level/PassLevelService` |
   | needs a rule or several storage calls | its own class in `common`, as `PassActivation` and `PassCurrencySaver` |
   | needs a player or a menu | a small interface in `common`, implemented in `bukkit` and given to the constructor |

2. **Add the function** to `common/src/main/java/io/github/mcbelith/mcpass/common/MCPassProvider.java`. It checks at most one condition, then makes one call. No loop, stream, cache, lock, log, request or scheduling. Lower-case a pass id with `PassCodes.lower`. Example:
   ```java
   public CompletableFuture<Boolean> hasPass(Account account, String mcpassId) {
       return database.hasPass(account, PassCodes.lower(mcpassId));
   }
   ```
3. **Document it there and nowhere else.** The Javadoc says what the function does, each parameter and whether it may be `null`, what the future holds and when it fails. The class comment already covers threads: every function may be called on any thread and never blocks.
4. **Refused values** give `CompletableFuture.failedFuture(new IllegalArgumentException(...))` from the class that checks them.
5. **Use it.** Commands, menus, listeners and `bukkit/agents/BukkitPassToolPort` get the provider through their constructor from `MCPassLifecycle`.
6. **Test the class that does the work.** `MCPassProviderTest` covers the provider over SQLite, and its `apiFileOnly` test fails when a loop, stream, lock, thread or static instance is put in the provider.
7. **Update the user skill** in the same commit. `skills/` holds one folder for each job another plugin has. Add the exact signature to the skill of that job, or add `skills/mcpass-{verb}-{noun}/SKILL.md` for a new job in the shape of the others. The website publishes these files, so write only what a caller needs, and compile each Java example.
8. **Update the rest**: the function table in `wiki/api.md`. A changed or removed function breaks other plugins, so write it in the history entry under `.agents/history/`.

## Verification

- `./gradlew build` ends with `BUILD SUCCESSFUL`. It needs `GITHUB_ACTOR` and `GITHUB_TOKEN` (a token with `read:packages`) in the environment, because the MCLibs and MCEconomy libraries come from GitHub Packages.
- Every public function of `MCPassProvider` is named in a file under `skills/`.
