---
name: mcpass-set-expiry
description: Lets another plugin set or remove the expiry date of a pass in MCPass. Use it when your plugin sells timed passes or ends a season.
metadata:
  tags: agents/skill plugin/mcpass
  updated: "2026-12-24"
---

# Set When a Pass Expires in MCPass

An expired pass is listed as ended in the MCPass menu.

## When to Use

- Your plugin sells a pass for a number of days.
- A season of yours ends at a fixed time.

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
    compileOnly 'io.github.mcbelith:mcpass-common:0.14.1'
    compileOnly 'io.github.mcengine:plugin-libs-api:0.5.0'
}
```

- Never shade these libraries into your jar. The server already runs them.

## Steps

1. Add this class:

```java
package com.example.yourplugin;

import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcengine.mclibs.api.account.Account;

import org.bukkit.Bukkit;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Sets the end of a pass. */
public final class PassExpiry {

    /** Gives a pass that ends after the given time. */
    public CompletableFuture<Boolean> grantFor(UUID playerId, String passId, Duration time) {
        MCPassProvider mcpass = mcpass();
        if (mcpass == null) {
            return CompletableFuture.completedFuture(false);
        }
        Account player = Account.player(playerId);
        return mcpass.createPass(player, passId)
                .thenCompose(done -> mcpass.setTimeEnd(player, passId, Instant.now().plus(time)))
                .thenApply(done -> true);
    }

    /** The API of MCPass, or null on a server without it. Looked up at every call. */
    private static MCPassProvider mcpass() {
        return Bukkit.getPluginManager().isPluginEnabled("MCPass")
                ? Bukkit.getServicesManager().load(MCPassProvider.class) : null;
    }
}
```

2. The signature: `CompletableFuture<Void> setTimeEnd(Account account, String mcpassId, Instant timeEnd)`

   - `null` removes the expiry.
   - It changes nothing when the account does not own the pass, and the future still succeeds.
   - An expired pass is not deleted, and `getActivePass` can still return it. Compare `getTimeEnd()` with
     `Instant.now()` when you read it.

- A pass belongs to an `io.github.mcengine.mclibs.api.account.Account`, a record of `String type` and `UUID uuid`.
  MCPass gives the passes of a player to `Account.player(uuid)`. Another plugin may use a type of its own, such as
  `clan` (lower-case snake_case, at most 50 characters).
- A pass id is a code such as `season1`. Every function accepts it in any case and stores it lower-case.

Every function may be called on any thread, a game thread included, and none blocks. A future completes on
a storage thread: do not touch a player, a world or an inventory there. Go back first, on Folia through the
scheduler of the entity. With MCLibs that is `PlatformSchedulers.create(plugin).runForEntity(player, task)` from
`io.github.mcengine.mclibs.bukkit.scheduler` (dependency `io.github.mcengine:plugin-libs-bukkit:0.5.0`), which
works on every server. Never call `join()` or `get()` on a game thread.

A future fails when storage did not work, so an empty answer always means that there is nothing. Handle it with
`whenComplete` or `exceptionally`.

## Without MCPass

`grantFor` answers `false`.
The provider is also missing while `enable` is not `true` in `plugins/MCPass/config.yml`. While MCPass
cannot reach its storage yet, the futures fail.

## Verification

1. Call `grantFor(playerId, "season1", Duration.ofSeconds(5))`.
2. After 5 seconds the pass shows under the unavailable passes of `/mcpass`.
