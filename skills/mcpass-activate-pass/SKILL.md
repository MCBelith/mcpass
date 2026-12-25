---
name: mcpass-activate-pass
description: Lets another plugin switch or clear the active pass of a player in MCPass. Use it when your plugin chooses which pass counts, for example at the start of a season.
metadata:
  tags: agents/skill plugin/mcpass
  updated: "2026-12-24"
---

# Activate a Pass with MCPass

An account has at most one active pass. This skill switches it or clears it.

## When to Use

- Your plugin starts a season and makes its pass the active one.
- Your plugin turns every pass of a player off.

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
    compileOnly 'io.github.mcbelith:mcpass-common:0.15.0'
    compileOnly 'io.github.mcengine:plugin-libs-api:0.7.0'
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

/** Switches the active pass. */
public final class PassSwitcher {

    /** @return a future with false on a server without MCPass */
    public CompletableFuture<Boolean> activate(UUID playerId, String passId) {
        MCPassProvider mcpass = mcpass();
        if (mcpass == null) {
            return CompletableFuture.completedFuture(false);
        }
        return mcpass.setActivePass(Account.player(playerId), passId).thenApply(done -> true);
    }

    /** @return a future with false on a server without MCPass */
    public CompletableFuture<Boolean> deactivate(UUID playerId) {
        MCPassProvider mcpass = mcpass();
        if (mcpass == null) {
            return CompletableFuture.completedFuture(false);
        }
        return mcpass.clearActivePass(Account.player(playerId)).thenApply(done -> true);
    }

    /** The API of MCPass, or null on a server without it. Looked up at every call. */
    private static MCPassProvider mcpass() {
        return Bukkit.getPluginManager().isPluginEnabled("MCPass")
                ? Bukkit.getServicesManager().load(MCPassProvider.class) : null;
    }
}
```

2. The signatures:

   - `CompletableFuture<Void> setActivePass(Account account, String mcpassId)`: gives the pass first when the
     account does not own it, so check ownership yourself if only owners may switch. Every other pass of the
     account is deactivated. For a pass that has ended the future fails with
     `io.github.mcbelith.mcpass.common.PassEndedException`, and the active pass stays. Versions up to 0.15.0
     activate an ended pass.
   - `CompletableFuture<Void> clearActivePass(Account account)`: passes stay owned.

- A pass belongs to an `io.github.mcengine.mclibs.api.account.Account`, a record of `String type` and `UUID uuid`.
  MCPass gives the passes of a player to `Account.player(uuid)`. Another plugin may use a type of its own, such as
  `clan` (lower-case snake_case, at most 50 characters).
- A pass id is a code such as `season1`. Every function accepts it in any case and stores it lower-case.

Every function may be called on any thread, a game thread included, and none blocks. A future completes on
a storage thread: do not touch a player, a world or an inventory there. Go back first, on Folia through the
scheduler of the entity. With MCLibs that is `PlatformSchedulers.create(plugin).runForEntity(player, task)` from
`io.github.mcengine.mclibs.bukkit.scheduler` (dependency `io.github.mcengine:plugin-libs-bukkit:0.7.0`), which
works on every server. Never call `join()` or `get()` on a game thread.

A future fails when storage did not work, so an empty answer always means that there is nothing. Handle it with
`whenComplete` or `exceptionally`.

## Without MCPass

Both methods answer `false`.
While MCPass
cannot reach its storage yet, the futures fail.

## Verification

1. Call `activate(playerId, "season1")`. `/mcpass active` of that player shows `season1`.
2. Call `deactivate(playerId)`. It shows no active pass.
