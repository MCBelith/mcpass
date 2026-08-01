# Developer API Usage

[← Back to README](../README.md)

This guide explains how to integrate a plugin with **MCPass**, and how MCPass
itself integrates with **MCIdentity**. Pass data is always keyed by the active
**identity UUID**, so the golden rule is the same one MCIdentity enforces: bind
your data to the identity, never to the base player UUID.

**Contents**

1. [Dependency Import](#1-dependency-import)
2. [The identity binding rule](#2-the-identity-binding-rule)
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
    compileOnly 'io.github.mcbelith:api:0.0.0'      // interfaces & models
    compileOnly 'io.github.mcbelith:common:0.0.0'   // MCPassProvider + data layer

    // Your own server platform API (example)
    compileOnly 'org.spigotmc:spigot-api:1.20.1-R0.1-SNAPSHOT'
}
```

Declare MCPass (and MCIdentity) as dependencies in your own `plugin.yml` so they
initialize first:

```yaml
depend: [MCPass, MCIdentity]   # use softdepend if MCPass is optional
```

---

## 2. The identity binding rule

> [!WARNING]
> **Each identity is a separate character. Bind pass data to the Identity UUID,
> never to the base Player UUID.**

A single player owns many identities (via MCIdentity), and each has its own
UUID. Only one identity is active at a time. MCPass keys every pass by that
active identity UUID, so a player's passes on one character never leak onto
another. Resolve the identity through MCIdentity first, then call MCPass:

```java
import io.github.mcoriax.mcidentity.common.MCIdentityProvider;
import io.github.mcbelith.mcpass.common.MCPassProvider;

if (!MCIdentityProvider.hasDatabase() || !MCPassProvider.hasDatabase()) {
    return; // systems not ready yet
}

UUID playerUuid = player.getUniqueId();
MCIdentityProvider.instance.getActiveIdentity(playerUuid).thenAccept(optIdentity -> {
    if (optIdentity.isEmpty()) {
        return; // no active identity — hold the operation, never fall back to the player UUID
    }
    UUID identityUuid = optIdentity.get();
    MCPassProvider.instance.addPoints(identityUuid, "season1", 10);
});
```

That sample compiles against MCIdentity. MCPass itself no longer does: it binds
to MCIdentity at runtime with `java.lang.invoke.MethodHandle`s and reads the
active identity from MCIdentity's RAM session cache
(`MCIdentityManager.getSession`), which answers synchronously instead of taking a
database round trip. If you would rather not add an MCIdentity artifact to your
own build either, `io.github.mcbelith.mcpass.bukkit.identity.MCIdentityBridge` in
this repository is a working reference for that binding.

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

// Every pass the identity owns.
provider.getPasses(identityUuid).thenAccept(passes ->
    passes.forEach(p -> {
        p.getMcpassId();  // the pass code
        p.isActive();     // is this the active pass?
        p.getPoints();    // progress
        p.getTimeEnd();   // expiry Instant, or null
    }));

// The single active pass, if any.
provider.getActivePass(identityUuid).thenAccept(opt ->
    opt.ifPresent(active -> { /* ... */ }));

// A specific pass, and ownership.
provider.getPass(identityUuid, "season1").thenAccept(opt -> { /* ... */ });
provider.hasPass(identityUuid, "season1").thenAccept(owned -> { /* ... */ });
```

### 3.2 Activate and modify

```java
// Create (idempotent), activate, and deactivate the others — one call.
provider.setActivePass(identityUuid, "season1");

// Grant ownership without activating.
provider.createPass(identityUuid, "season2");

// Progress. addPoints is atomic and never drops below zero; setPoints is exact.
provider.addPoints(identityUuid, "season1", 25);
provider.setPoints(identityUuid, "season1", 100);

// Expiry, or null to clear it.
provider.setTimeEnd(identityUuid, "season1", java.time.Instant.now().plusSeconds(604800));

// Deactivate every pass this identity owns.
provider.clearActivePass(identityUuid);
```

### 3.3 Hot-path active pass (RAM)

`getCachedActivePass(identityUuid)` returns the active pass code from the RAM
cache — synchronous and safe on hot paths. The cache is populated when an
identity is equipped and when `setActivePass` runs.

```java
Optional<String> activeCode = provider.getCachedActivePass(identityUuid);
```

---

## 4. MCPassProvider method reference

<details>
<summary><code>createPass(UUID identityUuid, String mcpassId)</code></summary>

- **Description**: Grants an identity ownership of a pass (idempotent). Starts
  inactive with zero points.
- **Return Type**: `CompletableFuture<Void>`
</details>

<details>
<summary><code>getPass(UUID identityUuid, String mcpassId)</code></summary>

- **Description**: Retrieves a specific pass owned by an identity.
- **Return Type**: `CompletableFuture<Optional<MCPass>>`
</details>

<details>
<summary><code>getPasses(UUID identityUuid)</code></summary>

- **Description**: Retrieves every pass owned by an identity.
- **Return Type**: `CompletableFuture<Collection<MCPass>>`
</details>

<details>
<summary><code>getActivePass(UUID identityUuid)</code></summary>

- **Description**: Retrieves the identity's single active pass, if any.
- **Return Type**: `CompletableFuture<Optional<MCPass>>`
</details>

<details>
<summary><code>hasPass(UUID identityUuid, String mcpassId)</code></summary>

- **Description**: Reports whether an identity owns a pass.
- **Return Type**: `CompletableFuture<Boolean>`
</details>

<details>
<summary><code>setActivePass(UUID identityUuid, String mcpassId)</code></summary>

- **Description**: Creates the pass if needed, makes it active, and deactivates
  every other pass the identity owns, then refreshes the RAM cache.
- **Return Type**: `CompletableFuture<Void>`
</details>

<details>
<summary><code>clearActivePass(UUID identityUuid)</code></summary>

- **Description**: Deactivates every pass owned by an identity.
- **Return Type**: `CompletableFuture<Void>`
</details>

<details>
<summary><code>addPoints(UUID identityUuid, String mcpassId, int amount)</code></summary>

- **Description**: Atomically adds points (negative to subtract); never drops
  below zero.
- **Return Type**: `CompletableFuture<Void>`
</details>

<details>
<summary><code>setPoints(UUID identityUuid, String mcpassId, int points)</code></summary>

- **Description**: Sets a pass's points to an exact value (clamped to ≥ 0).
- **Return Type**: `CompletableFuture<Void>`
</details>

<details>
<summary><code>setTimeEnd(UUID identityUuid, String mcpassId, Instant timeEnd)</code></summary>

- **Description**: Sets a pass's expiry, or clears it with `null`.
- **Return Type**: `CompletableFuture<Void>`
</details>

<details>
<summary><code>getCachedActivePass(UUID identityUuid)</code></summary>

- **Description**: Reads the active pass code from the RAM cache. Synchronous.
- **Return Type**: `Optional<String>`
</details>
