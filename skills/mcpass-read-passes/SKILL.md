---
name: mcpass-read-passes
description: Lets another plugin read the passes of a player in MCPass, such as the active pass, its points and level. Use it when your plugin shows or rewards pass progress.
metadata:
  tags: agents/skill plugin/mcpass
  updated: "2026-12-24"
---

# Read Passes of MCPass

A player of MCPass owns many passes, and at most one of them is active. This skill reads them.

## When to Use

- Your plugin shows the active pass, points or level of a player.
- A feature of yours is open only to owners of a pass.

## Prerequisites

- Java 25, and a plugin for SpigotMC, PaperMC or Folia.
- `plugin.yml` of your plugin. MCPass needs MCLibs, and you use types of both:

```yaml
softdepend: [MCLibs, MCPass]
```

- `build.gradle` of your plugin, next to your server API. The environment variables `GITHUB_ACTOR` and
  `GITHUB_TOKEN` hold a GitHub account and a token with `read:packages`.

```groovy
repositories {
    maven {
        url = 'https://maven.pkg.github.com/MCBelith/mcpass'
        credentials {
            username = System.getenv('GITHUB_ACTOR')
            password = System.getenv('GITHUB_TOKEN')
        }
    }
    maven {
        url = 'https://maven.pkg.github.com/MCEngine/plugin-libs'
        credentials {
            username = System.getenv('GITHUB_ACTOR')
            password = System.getenv('GITHUB_TOKEN')
        }
    }
}

dependencies {
    compileOnly 'io.github.mcbelith:mcpass-api:0.13.0'
    compileOnly 'io.github.mcbelith:mcpass-common:0.13.0'
    compileOnly 'io.github.mcengine:plugin-libs-api:0.5.0'
}
```

- Never shade these libraries into your jar. The server already runs them.

## Steps

1. Add this class:

```java
package com.example.yourplugin;

import io.github.mcbelith.mcpass.api.model.MCPass;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcengine.mclibs.api.account.Account;

import org.bukkit.Bukkit;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Reads passes of a player. */
public final class PassReader {

    /** @return a future with the points of the active pass, 0 when there is none or no MCPass */
    public CompletableFuture<Integer> activePoints(UUID playerId) {
        MCPassProvider mcpass = mcpass();
        if (mcpass == null) {
            return CompletableFuture.completedFuture(0);
        }
        return mcpass.getActivePass(Account.player(playerId))
                .thenApply(active -> active.map(MCPass::getPoints).orElse(0));
    }

    /** @return a future with true when the player owns the pass and it has not expired */
    public CompletableFuture<Boolean> owns(UUID playerId, String passId) {
        MCPassProvider mcpass = mcpass();
        if (mcpass == null) {
            return CompletableFuture.completedFuture(false);
        }
        return mcpass.getPass(Account.player(playerId), passId).thenApply((Optional<MCPass> pass) -> pass
                .map(p -> p.getTimeEnd() == null || p.getTimeEnd().isAfter(java.time.Instant.now()))
                .orElse(false));
    }

    /** The API of MCPass, or null on a server without it. Looked up at every call. */
    private static MCPassProvider mcpass() {
        return Bukkit.getPluginManager().isPluginEnabled("MCPass")
                ? Bukkit.getServicesManager().load(MCPassProvider.class) : null;
    }
}
```

2. The signatures:

   - `CompletableFuture<Optional<MCPass>> getActivePass(Account account)`
   - `CompletableFuture<Optional<MCPass>> getPass(Account account, String mcpassId)`
   - `CompletableFuture<Collection<MCPass>> getPasses(Account account)`: empty when the account owns none.
   - `CompletableFuture<Boolean> hasPass(Account account, String mcpassId)`: ownership only, expired passes count.

- A pass belongs to an `io.github.mcengine.mclibs.api.account.Account`, a record of `String type` and `UUID uuid`.
  MCPass gives the passes of a player to `Account.player(uuid)`. Another plugin may use a type of its own, such as
  `clan` (lower-case snake_case, at most 50 characters).
- A pass id is a code such as `season1`. Every function accepts it in any case and stores it lower-case.
- `io.github.mcbelith.mcpass.api.model.MCPass`: `long getId()`, `Account getAccount()`, `String getMcpassId()`,
  `boolean isActive()`, `int getPoints()`, `Instant getTimeEnd()` (null when it never expires), `int getLevel()`
  (0 until a level is bought).

Every function may be called on any thread, a game thread included, and none blocks. A future completes on
a storage thread: do not touch a player, a world or an inventory there. Go back first, on Folia through the
scheduler of the entity. With MCLibs that is `PlatformSchedulers.create(plugin).runForEntity(player, task)` from
`io.github.mcengine.mclibs.bukkit.scheduler` (dependency `io.github.mcengine:plugin-libs-bukkit:0.5.0`), which
works on every server. Never call `join()` or `get()` on a game thread.

A future fails when storage did not work, so an empty answer always means that there is nothing. Handle it with
`whenComplete` or `exceptionally`.

## Without MCPass

The methods answer 0 and `false`.
The provider is also missing while `enable` is not `true` in `plugins/MCPass/config.yml`. While MCPass
cannot reach its storage yet, the futures fail.

## Verification

1. Run `/mcpass get season1` and right-click the head. The pass is now active.
2. `owns` gives `true` for `season1` and `false` for an unknown id.
