# Developer API Usage

[← Back to README](../README.md)

This guide explains how to integrate a plugin with **MCPass**. Every pass belongs
to an **account** — an `account_type` plus an `account_uuid`, the same key
MCEconomy uses. MCPass itself gives a player's passes to the **player** account,
whatever profession they wear in MCIdentity.

**Contents**

1. [Dependency Import](#1-dependency-import)
2. [Accounts](#2-accounts)
3. [API Usage](#3-api-usage)
4. [MCPassProvider method reference](#4-mcpassprovider-method-reference)

---

## 1. Dependency Import

MCPass's library modules are published to the **GitHub Packages** Maven registry
for the repository `MCBelith/mcpass`. GitHub Packages **always requires
authentication**, even to read public packages, so consumers must supply a
GitHub username and a Personal Access Token (classic) with the `read:packages`
scope.

```groovy
// build.gradle
repositories {
    mavenCentral()

    maven {
        name = "MCPassGitHubPackages"
        url = uri("https://maven.pkg.github.com/MCBelith/mcpass")
        credentials {
            username = project.findProperty("gpr.user") ?: System.getenv("GITHUB_ACTOR")
            password = project.findProperty("gpr.key")  ?: System.getenv("GITHUB_TOKEN")
        }
    }

    // MCLibs, which holds the Account type
    maven {
        name = "MCLibsGitHubPackages"
        url = uri("https://maven.pkg.github.com/MCEngine/mclibs")
        credentials {
            username = project.findProperty("gpr.user") ?: System.getenv("GITHUB_ACTOR")
            password = project.findProperty("gpr.key")  ?: System.getenv("GITHUB_TOKEN")
        }
    }
}

dependencies {
    // MCPass — provided by the server at runtime, so compileOnly only.
    compileOnly 'io.github.mcbelith:mcpass-api:0.20.0'     // models
    compileOnly 'io.github.mcbelith:mcpass-common:0.20.0'  // MCPassProvider
    compileOnly 'io.github.mcengine:mclibs-api:0.9.0' // Account

    // Your own server platform API (example)
    compileOnly 'org.spigotmc:spigot-api:26.4-R0.1-SNAPSHOT'
}
```

Declare MCPass as a dependency in your own `plugin.yml` so it initializes first:

```yaml
depend: [MCPass]   # use softdepend if MCPass is optional
```



---

## 2. Accounts

`io.github.mcengine.mclibs.api.account.Account`, from MCLibs, is a record of a
`type` and a `uuid`. `AccountTypes` names the one MCPass uses and the rule every type follows
(lower-case snake_case, starting with a letter, at most 50 characters):

| Type | UUID | Used when |
|---|---|---|
| `player` | The player UUID | Always, for a player's own passes. |
| any other, e.g. `clan` | Your own id | Your plugin gives passes to an owner of its own. |

To act for a player the way MCPass does, build the same account it would, the
player account: `Account.player(player.getUniqueId())`.

---

## 3. API Usage

`io.github.mcbelith.mcpass.common.MCPassProvider` is the whole API of MCPass.
MCPass registers it with Bukkit's services manager when it enables and
unregisters it when it disables. Look it up when you need it:

```java
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcengine.mclibs.api.account.Account;

MCPassProvider provider = getServer().getServicesManager().load(MCPassProvider.class);
if (provider == null) {
    return; // MCPass is not enabled
}
provider.addPoints(Account.player(player.getUniqueId()), "season1", 10);
```

> **Threading.** Every function may be called on any thread and never blocks.
> A future completes on a storage or MCEconomy thread. Hop back to the server
> thread (on Folia, the entity or region scheduler) before touching a player or
> a world.

> **Failures.** An operation that did not work completes its future
> exceptionally, reads included, so an empty answer always means that there is
> nothing. While storage is not reachable yet, calls fail this way.
> `buyNextLevel` never fails its future; its status says what happened.

### 3.1 Read passes

```java
// Every pass the account owns.
provider.getPasses(account).thenAccept(passes ->
    passes.forEach(p -> {
        p.getMcpassId();  // the pass code
        p.isActive();     // is this the active pass?
        p.getPoints();    // progress
        p.getTimeEnd();   // expiry Instant, or null
    }));

// The single active pass, if any.
provider.getActivePass(account).thenAccept(opt ->
    opt.ifPresent(active -> { /* ... */ }));

// A specific pass, and ownership.
provider.getPass(account, "season1").thenAccept(opt -> { /* ... */ });
provider.hasPass(account, "season1").thenAccept(owned -> { /* ... */ });
```

### 3.2 Activate and modify

```java
// Create (idempotent), activate, and deactivate the others — one call.
provider.setActivePass(account, "season1");

// Grant ownership without activating.
provider.createPass(account, "season2");

// Progress. addPoints is atomic and never drops below zero; setPoints is exact.
provider.addPoints(account, "season1", 25);
provider.setPoints(account, "season1", 100);

// Expiry, or null to clear it.
provider.setTimeEnd(account, "season1", java.time.Instant.now().plusSeconds(604800));

// Deactivate every pass this account owns.
provider.clearActivePass(account);
```

### 3.3 Levels and their currency

A pass definition can sell levels for an MCEconomy currency of its own; several
passes may share one. `PassCurrencies.RESERVED` (`coin`, `copper`, `silver`,
`gold`, `credit`, MCEconomy's base coins and top-up currency) is refused.

```java
// 25 "season_star" per level, up to level 50. A blank currency stops selling levels.
provider.savePassCurrency("season1", "season_star", 25L, 50);

MCPassDefinition definition = provider.getPassDefinition("season1").join().orElseThrow();
definition.getCurrency();   // "season_star"
definition.sellsLevels();   // true

// Claim the next level only if the pass is still at level 3.
boolean moved = provider.compareAndSetLevel(account, "season1", 3, 4).join();
```

`compareAndSetLevel` takes no money. To sell a level, call `buyNextLevel`, which
is what `/mcpass unlock` does: it claims the level, takes the payment through
MCEconomy, and sets the level back if the payment fails. `describeLevel` tells
the price without buying.



---

## 4. MCPassProvider method reference

Pass ids are accepted in any case. The Javadoc of `MCPassProvider` is the full
description of each function.

| Function | Result |
|---|---|
| `createPass(Account, String)` | `CompletableFuture<Void>` |
| `getPass(Account, String)` | `CompletableFuture<Optional<MCPass>>` |
| `getPasses(Account)` | `CompletableFuture<Collection<MCPass>>` |
| `getActivePass(Account)` | `CompletableFuture<Optional<MCPass>>` |
| `hasPass(Account, String)` | `CompletableFuture<Boolean>` |
| `setActivePass(Account, String)` | `CompletableFuture<Void>` |
| `clearActivePass(Account)` | `CompletableFuture<Void>` |
| `addPoints(Account, String, int)` | `CompletableFuture<Void>` |
| `setPoints(Account, String, int)` | `CompletableFuture<Void>` |
| `setTimeEnd(Account, String, Instant)` | `CompletableFuture<Void>` |
| `compareAndSetLevel(Account, String, int, int)` | `CompletableFuture<Boolean>` |
| `describeLevel(Account)` | `CompletableFuture<LevelPurchase>` |
| `buyNextLevel(Account)` | `CompletableFuture<LevelPurchase>` |
| `isEconomyAvailable()` | `boolean` |
| `hasCurrency(String)` | `boolean` |
| `savePassDefinition(String, String)` | `CompletableFuture<Void>` |
| `getPassDefinition(String)` | `CompletableFuture<Optional<MCPassDefinition>>` |
| `getPassDefinitions()` | `CompletableFuture<Collection<MCPassDefinition>>` |
| `savePassCurrency(String, String, long, int)` | `CompletableFuture<Void>` |
| `savePassItems(String, int, String)` | `CompletableFuture<Void>` |
| `getPassItems(String, int)` | `CompletableFuture<Optional<String>>` |
| `getPassItemPageCount(String)` | `CompletableFuture<Integer>` |
| `getRewards(Account, String)` | `CompletableFuture<PassRewards>` |
| `unlockReward(Account, String, RewardSlot)` | `CompletableFuture<RewardResult>` |
| `countTask(Account, TaskType, String, long)` | `void` |
| `getPassSeason(String)` | `CompletableFuture<PassSeason>` |
| `savePassSeason(String, PassSeason)` | `CompletableFuture<Void>` |
| `getRewardCosts(String)` | `CompletableFuture<Map<RewardSlot, String>>` |
| `saveRewardCost(String, Collection<RewardSlot>, String)` | `CompletableFuture<Void>` |
| `deletePass(String)` | `CompletableFuture<Void>` |
