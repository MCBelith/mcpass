# Developer API Usage

[← Back to README](../README.md)

This guide explains how to integrate a plugin with **MCPass**. Every pass belongs
to an **account** — an `account_type` plus an `account_uuid`, the same key
MCEconomy uses. MCPass itself gives a player's passes to their active
**MCIdentity identity** when MCIdentity is installed, and to the **player** when it
is not.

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
}

dependencies {
    // MCPass — provided by the server at runtime, so compileOnly only.
    compileOnly 'io.github.mcbelith:mcpass-api:0.6.0'      // interfaces & models
    compileOnly 'io.github.mcbelith:mcpass-common:0.6.0'   // MCPassProvider + data layer

    // Your own server platform API (example)
    compileOnly 'org.spigotmc:spigot-api:1.20.1-R0.1-SNAPSHOT'
}
```

Declare MCPass as a dependency in your own `plugin.yml` so it initializes first:

```yaml
depend: [MCPass]   # use softdepend if MCPass is optional
```

Before 0.6.0 the artifacts were published as `io.github.mcbelith:api` and
`io.github.mcbelith:common`.

---

## 2. Accounts

`io.github.mcbelith.mcpass.api.model.Account` is a record of a `type` and a
`uuid`. `AccountTypes` names the two MCPass uses and the rule every type follows
(lower-case snake_case, starting with a letter, at most 50 characters):

| Type | UUID | Used when |
|---|---|---|
| `identity` | The identity UUID | MCIdentity is installed; the player's equipped identity owns the passes. |
| `player` | The player UUID | MCIdentity is not installed. |
| any other, e.g. `clan` | Your own id | Your plugin gives passes to an owner of its own. |

To act for a player the way MCPass does, build the same account it would. With
MCIdentity installed, resolve the active identity first and hold the operation
when there is none — never fall back to the player account, or the pass lands on
an account the player cannot see while an identity is equipped:

```java
import io.github.mcbelith.mcpass.api.model.Account;
import io.github.mcbelith.mcpass.common.MCPassProvider;

if (!MCPassProvider.hasDatabase()) {
    return; // MCPass is not ready yet
}

// Without MCIdentity:
Account account = Account.player(player.getUniqueId());

// With MCIdentity (account read from MCIdentityProvider or its session cache):
Account account = Account.identity(account);

MCPassProvider.instance.addPoints(account, "season1", 10);
```

MCPass does not compile against MCIdentity: it binds to it at runtime with
`java.lang.invoke.MethodHandle`s and reads the active identity from MCIdentity's
RAM session cache (`MCIdentityManager.getSession`).
`io.github.mcbelith.mcpass.bukkit.identity.MCIdentityBridge` and
`AccountBinding` in this repository are a working reference for that binding.

---

## 3. API Usage

All pass data flows through
`io.github.mcbelith.mcpass.common.MCPassProvider`, a singleton exposed as a
public static field and initialized by MCPass when its database comes up.

> **Threading.** Every database operation returns a `CompletableFuture<…>` and
> completes on an asynchronous thread. Hop back to the server thread (Bukkit
> scheduler, or the region/global scheduler on Folia) before touching
> thread-confined Bukkit API such as inventories or entities.

### 3.1 Read passes

```java
MCPassProvider provider = MCPassProvider.instance;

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

`compareAndSetLevel` changes nothing, so it charges nothing: `/mcpass unlock`
claims the level with it and then takes the payment through MCEconomy, giving the
level back if the payment fails.

### 3.4 Hot-path active pass (RAM)

`getCachedActivePass(account)` returns the active pass code from the RAM
cache — synchronous and safe on hot paths. The cache is populated when an
identity is equipped and when `setActivePass` runs.

```java
Optional<String> activeCode = provider.getCachedActivePass(account);
```

---

## 4. MCPassProvider method reference

<details>
<summary><code>createPass(Account account, String mcpassId)</code></summary>

- **Description**: Grants an account ownership of a pass (idempotent). Starts
  inactive with zero points.
- **Return Type**: `CompletableFuture<Void>`
</details>

<details>
<summary><code>getPass(Account account, String mcpassId)</code></summary>

- **Description**: Retrieves a specific pass owned by an account.
- **Return Type**: `CompletableFuture<Optional<MCPass>>`
</details>

<details>
<summary><code>getPasses(Account account)</code></summary>

- **Description**: Retrieves every pass owned by an account.
- **Return Type**: `CompletableFuture<Collection<MCPass>>`
</details>

<details>
<summary><code>getActivePass(Account account)</code></summary>

- **Description**: Retrieves the account's single active pass, if any.
- **Return Type**: `CompletableFuture<Optional<MCPass>>`
</details>

<details>
<summary><code>hasPass(Account account, String mcpassId)</code></summary>

- **Description**: Reports whether an account owns a pass.
- **Return Type**: `CompletableFuture<Boolean>`
</details>

<details>
<summary><code>setActivePass(Account account, String mcpassId)</code></summary>

- **Description**: Creates the pass if needed, makes it active, and deactivates
  every other pass the account owns, then refreshes the RAM cache.
- **Return Type**: `CompletableFuture<Void>`
</details>

<details>
<summary><code>clearActivePass(Account account)</code></summary>

- **Description**: Deactivates every pass owned by an account.
- **Return Type**: `CompletableFuture<Void>`
</details>

<details>
<summary><code>addPoints(Account account, String mcpassId, int amount)</code></summary>

- **Description**: Atomically adds points (negative to subtract); never drops
  below zero.
- **Return Type**: `CompletableFuture<Void>`
</details>

<details>
<summary><code>setPoints(Account account, String mcpassId, int points)</code></summary>

- **Description**: Sets a pass's points to an exact value (clamped to ≥ 0).
- **Return Type**: `CompletableFuture<Void>`
</details>

<details>
<summary><code>setTimeEnd(Account account, String mcpassId, Instant timeEnd)</code></summary>

- **Description**: Sets a pass's expiry, or clears it with `null`.
- **Return Type**: `CompletableFuture<Void>`
</details>

<details>
<summary><code>compareAndSetLevel(Account account, String mcpassId, int expected, int next)</code></summary>

- **Description**: Sets the pass's level to `next` only while it is at
  `expected`, so two racing purchases cannot both succeed.
- **Return Type**: `CompletableFuture<Boolean>` — true when the level changed.
</details>

<details>
<summary><code>savePassCurrency(String passId, String currency, long levelCost, int maxLevel)</code></summary>

- **Description**: Sets the currency, price per level, and level cap a pass sells
  levels for; a blank currency stops selling levels. Fails with
  `IllegalArgumentException` for a reserved or malformed currency, or a price or
  cap below 1.
- **Return Type**: `CompletableFuture<Void>`
</details>

<details>
<summary><code>getCachedActivePass(Account account)</code></summary>

- **Description**: Reads the active pass code from the RAM cache. Synchronous.
- **Return Type**: `Optional<String>`
</details>
