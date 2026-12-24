---
name: mcpass-set-level-price
description: Lets another plugin set which MCEconomy currency, price and level cap a pass in MCPass sells its levels for. Use it when your plugin defines passes with levels.
metadata:
  tags: agents/skill plugin/mcpass
  updated: "2026-12-24"
---

# Set the Level Price of a Pass in MCPass

Each pass sells its levels for a currency of its own choice. This skill sets it or stops the sale.

## When to Use

- Your plugin creates a pass that has levels.
- A sale of yours changes the price for a while.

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

import org.bukkit.Bukkit;

import java.util.concurrent.CompletableFuture;

/** Sets level prices. */
public final class PassPrices {

    /** @return a future with false when nothing was saved */
    public CompletableFuture<Boolean> sell(String passId, String currency, long cost, int maxLevel) {
        MCPassProvider mcpass = mcpass();
        if (mcpass == null || mcpass.isEconomyAvailable() && !mcpass.hasCurrency(currency)) {
            return CompletableFuture.completedFuture(false);
        }
        return mcpass.getPassDefinition(passId).thenCompose(definition -> definition.isEmpty()
                ? CompletableFuture.completedFuture(false)
                : mcpass.savePassCurrency(passId, currency, cost, maxLevel).thenApply(done -> true));
    }

    /** The API of MCPass, or null on a server without it. Looked up at every call. */
    private static MCPassProvider mcpass() {
        return Bukkit.getPluginManager().isPluginEnabled("MCPass")
                ? Bukkit.getServicesManager().load(MCPassProvider.class) : null;
    }
}
```

2. The signatures:

   - `CompletableFuture<Void> savePassCurrency(String passId, String currency, long levelCost, int maxLevel)`
     - A blank currency stops the sale; cost and cap are then ignored.
     - The future fails with `IllegalArgumentException` (as the cause of a `CompletionException`) for `coin`,
       `copper`, `silver`, `gold` or `credit`, for a code that is not lower-case letters, digits and underscores
       (at most 64), and for a cost or cap below 1.
     - It does not create the definition. For an unknown pass it succeeds and stores nothing.
   - `boolean isEconomyAvailable()` and `boolean hasCurrency(String currency)`: answer at once. `hasCurrency`
     wants the lower-case code and is false while MCEconomy is not running.
   - `CompletableFuture<Optional<MCPassDefinition>> getPassDefinition(String passId)`

- `io.github.mcbelith.mcpass.api.model.MCPassDefinition`: `String getId()`, `String getHeadTexture()` (may be
  blank), `String getCurrency()` (blank when no levels are sold), `long getLevelCost()`, `int getMaxLevel()`,
  `boolean sellsLevels()`.
- A pass id is accepted in any case and stored lower-case.

Every function may be called on any thread, a game thread included, and none blocks. A future completes on
a storage thread: do not touch a player, a world or an inventory there. Go back first, on Folia through the
scheduler of the entity. With MCLibs that is `PlatformSchedulers.create(plugin).runForEntity(player, task)` from
`io.github.mcengine.mclibs.bukkit.scheduler` (dependency `io.github.mcengine:plugin-libs-bukkit:0.5.0`), which
works on every server. Never call `join()` or `get()` on a game thread.

A future fails when storage did not work, so an empty answer always means that there is nothing. Handle it with
`whenComplete` or `exceptionally`.

## Without MCPass

`sell` answers `false`.
The provider is also missing while `enable` is not `true` in `plugins/MCPass/config.yml`. While MCPass
cannot reach its storage yet, the futures fail.

## Verification

1. For a defined pass, call `sell("season1", "season_star", 25, 50)`. It gives `true`.
2. `sell("season1", "coin", 25, 50)` never saves: it answers `false` or fails with `IllegalArgumentException`.
