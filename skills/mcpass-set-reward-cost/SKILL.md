---
name: mcpass-set-reward-cost
description: Lets another plugin set what the rewards of a pass in MCPass cost (points, currencies, items, tasks) and when the pass starts and ends. Use it when your plugin defines passes with rewards.
metadata:
  tags: agents/skill plugin/mcpass
  updated: "2027-01-02"
---

# Set What a Pass Reward Costs in MCPass

Every item of a pass is a reward with a cost, and a pass can have a start and an end. This skill sets both.

## When to Use

- Your plugin creates a pass and fills its pages.
- An event of yours makes rewards cheaper, or ends a pass.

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
        url = 'https://maven.pkg.github.com/MCEngine/mclibs'
        credentials {
            username = System.getenv('GITHUB_ACTOR')
            password = System.getenv('GITHUB_TOKEN')
        }
    }
}

dependencies {
    compileOnly 'io.github.mcbelith:mcpass-api:0.24.0'
    compileOnly 'io.github.mcbelith:mcpass-common:0.24.0'
    compileOnly 'io.github.mcengine:mclibs-api:0.9.0'
}
```

- Never shade these libraries into your jar. The server already runs them.

## Steps

1. Add this class:

```java
package com.example.yourplugin;

import io.github.mcbelith.mcpass.api.model.PassSeason;
import io.github.mcbelith.mcpass.api.model.RewardSlot;
import io.github.mcbelith.mcpass.common.MCPassProvider;

import org.bukkit.Bukkit;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Sets what rewards cost. */
public final class PassRewardCosts {

    /** Runs the pass for 30 days at 500 points a reward, and asks for more at place 44 of page 1. */
    public CompletableFuture<Void> openSeason(String passId) {
        MCPassProvider mcpass = mcpass();
        if (mcpass == null) {
            return CompletableFuture.completedFuture(null);
        }
        Instant now = Instant.now();
        return mcpass.savePassSeason(passId, new PassSeason(now, now.plus(Duration.ofDays(30)), "points:500"))
                .thenCompose(saved -> mcpass.saveRewardCost(passId, List.of(new RewardSlot(1, 44)),
                        "points:1000 item:gold_block:30 kill:zombie:10"));
    }

    /** The API of MCPass, or null on a server without it. Looked up at every call. */
    private static MCPassProvider mcpass() {
        return Bukkit.getPluginManager().isPluginEnabled("MCPass")
                ? Bukkit.getServicesManager().load(MCPassProvider.class) : null;
    }
}
```

2. The signatures:

   - `CompletableFuture<Void> savePassSeason(String passId, PassSeason season)`
   - `CompletableFuture<PassSeason> getPassSeason(String passId)`
   - `CompletableFuture<Void> saveRewardCost(String passId, Collection<RewardSlot> slots, String cost)`: null uses the cost
     of the pass again.
   - `CompletableFuture<Map<RewardSlot, String>> getRewardCosts(String passId)`: only rewards with a cost of their own.
   - The two that save fail with `IllegalArgumentException` (as the cause of a `CompletionException`) for a pass that does not
     exist and for a cost that is not understood.

- `io.github.mcbelith.mcpass.api.model.PassSeason`: a record of `Instant starts`, `Instant ends` (null for no start or end)
  and `String cost` (blank for the cost in the settings of the server).
- `io.github.mcbelith.mcpass.api.model.RewardSlot`: a record of `int page`, from 1, and `int number`, 10 to 16 or 18 to 44.
- A cost is parts with spaces between them: `points:1000`, `currency:star:5`, `item:iron_ingot:22`, `kill:zombie:10`,
  `mine:iron_ore|deepslate_iron_ore:50`, `place:stone:20`, `collect:emerald:300`, `craft:bread:16`, `fish:any:5`, `eat:apple:3`,
  `walk_chunks:250`, `play_minutes:60`, and `task:your_name:3` for what your plugin counts. `free` costs nothing.

Every function may be called on any thread, a game thread included, and none blocks. A future completes on
a storage thread: do not touch a player, a world or an inventory there. Go back first, on Folia through the
scheduler of the entity. With MCLibs that is `PlatformSchedulers.create(plugin).runForEntity(player, task)` from
`io.github.mcengine.mclibs.bukkit.scheduler` (dependency `io.github.mcengine:mclibs-bukkit:0.9.0`), which
works on every server. Never call `join()` or `get()` on a game thread.

A future fails when storage did not work, so an empty answer always means that there is nothing. Handle it with
`whenComplete` or `exceptionally`.

## Without MCPass

The call answers at once and sets nothing.

## Verification

1. For a defined pass, call `openSeason("season1")`.
2. `/mcpass info season1` shows the end in 30 days and the cost of reward 44.
