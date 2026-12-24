---
name: mcpass-buy-level
description: Lets another plugin show the price of the next level of an active pass in MCPass and buy it with MCEconomy money. Use it when your plugin has its own unlock button or menu.
metadata:
  tags: agents/skill plugin/mcpass
  updated: "2026-12-24"
---

# Buy a Pass Level with MCPass

MCPass sells the levels of the active pass for the currency of that pass. It takes the money and raises the level; your plugin takes nothing itself.

## When to Use

- A menu or NPC of yours offers the next level.

Not for giving a level for free: that is `compareAndSetLevel`.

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

1. Add this class:

```java
package com.example.yourplugin;

import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcbelith.mcpass.common.level.LevelPurchase;
import io.github.mcengine.mclibs.api.account.Account;

import org.bukkit.Bukkit;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Sells the next pass level. */
public final class PassLevels {

    /** @return a future with a line that tells the player the price, without buying */
    public CompletableFuture<String> price(UUID playerId) {
        MCPassProvider mcpass = mcpass();
        if (mcpass == null || !mcpass.isEconomyAvailable()) {
            return CompletableFuture.completedFuture("Pass levels are not sold here.");
        }
        return mcpass.describeLevel(Account.player(playerId)).thenApply(state ->
                state.status() == LevelPurchase.Status.FOR_SALE
                        ? "Level " + (state.level() + 1) + " costs " + state.cost() + " " + state.currency()
                        : "No level for sale: " + state.status());
    }

    /** @return a future with true when the level was bought and paid */
    public CompletableFuture<Boolean> buy(UUID playerId) {
        MCPassProvider mcpass = mcpass();
        if (mcpass == null) {
            return CompletableFuture.completedFuture(false);
        }
        return mcpass.buyNextLevel(Account.player(playerId))
                .thenApply(result -> result.status() == LevelPurchase.Status.BOUGHT);
    }

    /** The API of MCPass, or null on a server without it. Looked up at every call. */
    private static MCPassProvider mcpass() {
        return Bukkit.getPluginManager().isPluginEnabled("MCPass")
                ? Bukkit.getServicesManager().load(MCPassProvider.class) : null;
    }
}
```

2. The signatures:

   - `CompletableFuture<LevelPurchase> describeLevel(Account account)`: `FOR_SALE` with the price, or why not. The
     future fails when storage did not work.
   - `CompletableFuture<LevelPurchase> buyNextLevel(Account account)`: the future does not fail; read the status.
     One purchase runs at a time for an account on a server. MCPass claims the level, takes the money, and sets the
     level back when the payment fails, so never charge the player yourself.
   - `boolean isEconomyAvailable()`: answers at once; false while MCEconomy is not running.

- `io.github.mcbelith.mcpass.common.level.LevelPurchase(Status status, String passId, int level, int maxLevel,
  String currency, long cost)`. `level` is the level afterwards. `passId` is null when no pass is named.
- `LevelPurchase.Status`: `BOUGHT`, `FOR_SALE`, `NO_ACTIVE_PASS`, `NOT_FOR_SALE`, `RESERVED_CURRENCY` (the pass
  names `coin`, `copper`, `silver`, `gold` or `credit`), `MAX_LEVEL`, `ECONOMY_UNAVAILABLE`, `UNKNOWN_CURRENCY`,
  `PAYMENT_FAILED` (not enough money), `CONFLICT` (another purchase ran first, nothing charged), `FAILED`.

- A pass belongs to an `io.github.mcengine.mclibs.api.account.Account`, a record of `String type` and `UUID uuid`.
  MCPass gives the passes of a player to `Account.player(uuid)`. Another plugin may use a type of its own, such as
  `clan` (lower-case snake_case, at most 50 characters).
- A pass id is a code such as `season1`. Every function accepts it in any case and stores it lower-case.

Every function may be called on any thread, a game thread included, and none blocks. A future completes on a
storage thread or an MCEconomy thread: do not touch a player there. Go back first, on Folia through the scheduler
of the entity, for example `PlatformSchedulers.create(plugin).runForEntity(player, task)` of MCLibs
(`io.github.mcengine:plugin-libs-bukkit:0.2.0`). Never call `join()` or `get()` on a game thread.

## Without MCPass

`price` says that levels are not sold and `buy` answers `false`.
The provider is also missing while `enable` is not `true` in `plugins/MCPass/config.yml`. While MCPass
cannot reach its storage yet, the futures fail.

## Verification

1. Give a pass a price: `/mcpass currency season1 season_star 25 10` (the currency must exist in MCEconomy).
2. Activate `season1`, give yourself 25 `season_star`, call `buy`. It gives `true` and the money is gone.
3. Call `buy` again without money. It gives `false` and the level stays.
