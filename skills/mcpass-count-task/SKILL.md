---
name: mcpass-count-task
description: Lets another plugin count something a player did, such as a won boss fight, toward the rewards of their active pass in MCPass. Use it when a pass reward should ask for an action only your plugin knows.
metadata:
  tags: agents/skill plugin/mcpass
  updated: "2027-01-02"
---

# Count a Task of Your Plugin for a Pass in MCPass

A reward of a pass can ask for things to do. MCPass counts mobs, blocks, items, steps and time itself. This skill counts
what only your plugin knows.

## When to Use

- A reward should cost a won match, a finished dungeon or another action of your plugin.
- Not for points: those are added with `addPoints`.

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

import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcbelith.mcpass.common.reward.TaskType;
import io.github.mcengine.mclibs.api.account.Account;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** Tells MCPass about won boss fights. */
public final class PassTasks {

    /** Call it once for each fight the player won. */
    public void wonBossFight(Player player) {
        MCPassProvider mcpass = mcpass();
        if (mcpass != null) {
            mcpass.countTask(Account.player(player.getUniqueId()), TaskType.TASK, "boss_fight", 1);
        }
    }

    /** The API of MCPass, or null on a server without it. Looked up at every call. */
    private static MCPassProvider mcpass() {
        return Bukkit.getPluginManager().isPluginEnabled("MCPass")
                ? Bukkit.getServicesManager().load(MCPassProvider.class) : null;
    }
}
```

2. The signatures:

   - `void countTask(Account account, TaskType type, String target, long amount)`
     - `target` is your own name: letters, digits and underscores, in any case. Tell operators this name.
     - It returns at once and saves later. It counts only while the player is online, their active pass is running, and a
       reward of that pass asks for `task:boss_fight`.

3. An operator sets the cost of a reward with the same name: `/mcpass cost season1 1 44 task:boss_fight:3`.

Every function may be called on any thread, a game thread included, and none blocks. A future completes on
a storage thread: do not touch a player, a world or an inventory there. Go back first, on Folia through the
scheduler of the entity. With MCLibs that is `PlatformSchedulers.create(plugin).runForEntity(player, task)` from
`io.github.mcengine.mclibs.bukkit.scheduler` (dependency `io.github.mcengine:mclibs-bukkit:0.9.0`), which
works on every server. Never call `join()` or `get()` on a game thread.

A future fails when storage did not work, so an empty answer always means that there is nothing. Handle it with
`whenComplete` or `exceptionally`.

## Without MCPass

Nothing is counted, and your plugin runs as before.

## Verification

1. Give a player the pass `season1`, make it active, and set the cost above.
2. Win a fight. `/mcpass info season1` shows 1 of 3 for reward 44.
