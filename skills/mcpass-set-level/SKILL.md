---
name: mcpass-set-level
description: Lets another plugin grant or remove a level of a pass in MCPass without payment. Use it when a reward, quest or admin tool of yours changes pass levels.
metadata:
  tags: agents/skill plugin/mcpass
  updated: "2026-12-24"
---

# Set a Pass Level in MCPass

Changes the level of a pass for free, only when it is still at the level you read.

## When to Use

- A quest rewards a level.

Not for selling a level: `buyNextLevel` takes the money safely.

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
    compileOnly 'io.github.mcbelith:mcpass-api:0.14.0'
    compileOnly 'io.github.mcbelith:mcpass-common:0.14.0'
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

/** Grants one level. */
public final class PassLevelReward {

    /** @return a future with true when the pass went up one level */
    public CompletableFuture<Boolean> levelUp(UUID playerId, String passId) {
        MCPassProvider mcpass = mcpass();
        if (mcpass == null) {
            return CompletableFuture.completedFuture(false);
        }
        Account player = Account.player(playerId);
        return mcpass.getPass(player, passId).thenCompose(pass -> pass.isEmpty()
                ? CompletableFuture.completedFuture(false)
                : mcpass.compareAndSetLevel(player, passId, pass.get().getLevel(), pass.get().getLevel() + 1));
    }

    /** The API of MCPass, or null on a server without it. Looked up at every call. */
    private static MCPassProvider mcpass() {
        return Bukkit.getPluginManager().isPluginEnabled("MCPass")
                ? Bukkit.getServicesManager().load(MCPassProvider.class) : null;
    }
}
```

2. The signature: `CompletableFuture<Boolean> compareAndSetLevel(Account account, String mcpassId, int expected,
   int next)`

   - `false` means that the pass is not at `expected` or the account does not own it. Read again if you retry.
   - A negative `next` is stored as 0 on SQL storage. Do not pass one.
   - It does not check the level cap of the pass and takes no money.

- A pass belongs to an `io.github.mcengine.mclibs.api.account.Account`, a record of `String type` and `UUID uuid`.
  MCPass gives the passes of a player to `Account.player(uuid)`. Another plugin may use a type of its own, such as
  `clan` (lower-case snake_case, at most 50 characters).
- A pass id is a code such as `season1`. Every function accepts it in any case and stores it lower-case.
- `MCPass` (`io.github.mcbelith.mcpass.api.model.MCPass`) gives `int getLevel()`.

Every function may be called on any thread, a game thread included, and none blocks. A future completes on
a storage thread: do not touch a player, a world or an inventory there. Go back first, on Folia through the
scheduler of the entity. With MCLibs that is `PlatformSchedulers.create(plugin).runForEntity(player, task)` from
`io.github.mcengine.mclibs.bukkit.scheduler` (dependency `io.github.mcengine:plugin-libs-bukkit:0.5.0`), which
works on every server. Never call `join()` or `get()` on a game thread.

A future fails when storage did not work, so an empty answer always means that there is nothing. Handle it with
`whenComplete` or `exceptionally`.

## Without MCPass

`levelUp` answers `false`.
The provider is also missing while `enable` is not `true` in `plugins/MCPass/config.yml`. While MCPass
cannot reach its storage yet, the futures fail.

## Verification

1. Call `levelUp(playerId, "season1")` for an owner of `season1`. It gives `true`.
2. `/mcpass level` with that pass active shows the new level.
