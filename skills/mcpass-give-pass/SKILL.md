---
name: mcpass-give-pass
description: Lets another plugin give a player a pass of MCPass without activating it. Use it when a purchase, quest or event of yours grants a pass.
metadata:
  tags: agents/skill plugin/mcpass
  updated: "2026-12-24"
---

# Give a Pass with MCPass

Grants ownership of a pass. The player keeps their current active pass.

## When to Use

- A shop, quest or event of yours hands out a pass.

Not for switching the active pass: that is `setActivePass`.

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

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Gives passes. */
public final class PassGiver {

    /** @return a future with false on a server without MCPass */
    public CompletableFuture<Boolean> give(UUID playerId, String passId) {
        MCPassProvider mcpass = mcpass();
        if (mcpass == null) {
            return CompletableFuture.completedFuture(false);
        }
        return mcpass.createPass(Account.player(playerId), passId).thenApply(done -> true);
    }

    /** The API of MCPass, or null on a server without it. Looked up at every call. */
    private static MCPassProvider mcpass() {
        return Bukkit.getPluginManager().isPluginEnabled("MCPass")
                ? Bukkit.getServicesManager().load(MCPassProvider.class) : null;
    }
}
```

2. The signature: `CompletableFuture<Void> createPass(Account account, String mcpassId)`

   - The new pass is inactive, has 0 points and level 0, and never expires.
   - A pass the account already owns is left as it is, so calling twice is safe.
   - It does not check that a pass definition with this id exists.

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

`give` answers `false`. Do not take payment from a player in that case.
The provider is also missing while `enable` is not `true` in `plugins/MCPass/config.yml`. While MCPass
cannot reach its storage yet, the futures fail.

## Verification

1. Call `give(playerId, "season1")`.
2. `/mcpass list` of that player shows `season1`, not active.
