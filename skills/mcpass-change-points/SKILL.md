---
name: mcpass-change-points
description: Lets another plugin add, take or set the points of a pass in MCPass. Use it when something in your plugin earns or costs pass progress.
metadata:
  tags: agents/skill plugin/mcpass
  updated: "2026-12-24"
---

# Change Pass Points in MCPass

Every pass has a point total that never goes below 0. This skill changes it.

## When to Use

- A kill, quest or vote in your plugin earns pass points.
- An admin command of yours corrects a total.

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
    compileOnly 'io.github.mcbelith:mcpass-api:0.12.0'
    compileOnly 'io.github.mcbelith:mcpass-common:0.12.0'
    compileOnly 'io.github.mcengine:plugin-libs-api:0.2.0'
}
```

- Never shade these libraries into your jar. The server already runs them.

## Steps

1. Add this class. It rewards the active pass:

```java
package com.example.yourplugin;

import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcengine.mclibs.api.account.Account;

import org.bukkit.Bukkit;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Changes pass points. */
public final class PassPoints {

    /** @return a future with true when points went to the active pass */
    public CompletableFuture<Boolean> reward(UUID playerId, int amount) {
        MCPassProvider mcpass = mcpass();
        if (mcpass == null) {
            return CompletableFuture.completedFuture(false);
        }
        Account player = Account.player(playerId);
        return mcpass.getActivePass(player).thenCompose(active -> active.isEmpty()
                ? CompletableFuture.completedFuture(false)
                : mcpass.addPoints(player, active.get().getMcpassId(), amount).thenApply(done -> true));
    }

    /** Sets the total of an owned pass to 0. */
    public CompletableFuture<Void> reset(UUID playerId, String passId) {
        MCPassProvider mcpass = mcpass();
        return mcpass == null ? CompletableFuture.completedFuture(null)
                : mcpass.setPoints(Account.player(playerId), passId, 0);
    }

    /** The API of MCPass, or null on a server without it. Looked up at every call. */
    private static MCPassProvider mcpass() {
        return Bukkit.getPluginManager().isPluginEnabled("MCPass")
                ? Bukkit.getServicesManager().load(MCPassProvider.class) : null;
    }
}
```

2. The signatures:

   - `CompletableFuture<Void> addPoints(Account account, String mcpassId, int amount)`: a negative amount takes
     points. Use it instead of reading and setting, so two rewards at once both count.
   - `CompletableFuture<Void> setPoints(Account account, String mcpassId, int points)`: an exact total.

   Both change nothing when the account does not own the pass, and the future still succeeds. Use `createPass` or
   `hasPass` first when that matters.

- A pass belongs to an `io.github.mcengine.mclibs.api.account.Account`, a record of `String type` and `UUID uuid`.
  MCPass gives the passes of a player to `Account.player(uuid)`. Another plugin may use a type of its own, such as
  `clan` (lower-case snake_case, at most 50 characters).
- A pass id is a code such as `season1`. Every function accepts it in any case and stores it lower-case.
- `MCPass` (`io.github.mcbelith.mcpass.api.model.MCPass`) gives `String getMcpassId()` and `int getPoints()`.

Every function may be called on any thread, a game thread included, and none blocks. A future completes on
a storage thread: do not touch a player, a world or an inventory there. Go back first, on Folia through the
scheduler of the entity. With MCLibs that is `PlatformSchedulers.create(plugin).runForEntity(player, task)` from
`io.github.mcengine.mclibs.bukkit.scheduler` (dependency `io.github.mcengine:plugin-libs-bukkit:0.2.0`), which
works on every server. Never call `join()` or `get()` on a game thread.

A future fails when storage did not work, so an empty answer always means that there is nothing. Handle it with
`whenComplete` or `exceptionally`.

## Without MCPass

`reward` answers `false` and `reset` does nothing.
The provider is also missing while `enable` is not `true` in `plugins/MCPass/config.yml`. While MCPass
cannot reach its storage yet, the futures fail.

## Verification

1. Give a player an active pass, then call `reward(playerId, 10)`.
2. `/mcpass active` shows 10 more points.
