---
name: mcpass-define-pass
description: Lets another plugin create a pass definition in MCPass, set its head texture, and list the passes the server defines. Use it when your plugin ships its own season or event pass.
metadata:
  tags: agents/skill plugin/mcpass
  updated: "2026-12-26"
---

# Define a Pass in MCPass

A definition names a pass for the whole server. Owning a pass is separate.

## When to Use

- Your plugin adds the pass of its own event.
- A menu of yours lists every pass of the server.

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
    compileOnly 'io.github.mcbelith:mcpass-api:0.20.0'
    compileOnly 'io.github.mcbelith:mcpass-common:0.20.0'
    compileOnly 'io.github.mcengine:mclibs-api:0.9.0'
}
```

- Never shade these libraries into your jar. The server already runs them.

## Steps

1. Add this class:

```java
package com.example.yourplugin;

import io.github.mcbelith.mcpass.api.model.MCPassDefinition;
import io.github.mcbelith.mcpass.common.MCPassProvider;

import org.bukkit.Bukkit;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Defines and lists passes. */
public final class PassCatalogue {

    /** Creates the pass when it is missing and keeps an existing one as it is. */
    public CompletableFuture<Void> ensure(String passId) {
        MCPassProvider mcpass = mcpass();
        if (mcpass == null) {
            return CompletableFuture.completedFuture(null);
        }
        return mcpass.getPassDefinition(passId).thenCompose(existing -> existing.isPresent()
                ? CompletableFuture.completedFuture(null)
                : mcpass.savePassDefinition(passId, ""));
    }

    /** @return a future with the ids of every defined pass */
    public CompletableFuture<List<String>> ids() {
        MCPassProvider mcpass = mcpass();
        if (mcpass == null) {
            return CompletableFuture.completedFuture(List.of());
        }
        return mcpass.getPassDefinitions().thenApply(all -> all.stream().map(MCPassDefinition::getId).toList());
    }

    /** The API of MCPass, or null on a server without it. Looked up at every call. */
    private static MCPassProvider mcpass() {
        return Bukkit.getPluginManager().isPluginEnabled("MCPass")
                ? Bukkit.getServicesManager().load(MCPassProvider.class) : null;
    }
}
```

2. The signatures:

   - `CompletableFuture<Void> savePassDefinition(String passId, String headTexture)`: creates the definition or
     replaces its head texture. The price of levels is kept. The texture is the Base64 value of a player head,
     or blank for a plain head. The menus of MCPass show a texture saved by another plugin after a restart.
   - `CompletableFuture<Optional<MCPassDefinition>> getPassDefinition(String passId)`
   - `CompletableFuture<Collection<MCPassDefinition>> getPassDefinitions()`
   - `CompletableFuture<Void> renamePass(String passId, String name)`: changes the name players see (MCPass
     0.21.0 or newer). The id stays, so keep ids, not names.

- `io.github.mcbelith.mcpass.api.model.MCPassDefinition`: `String getId()`, `String getHeadTexture()` (may be
  blank), `String getCurrency()` (blank when no levels are sold), `long getLevelCost()`, `int getMaxLevel()`,
  `boolean sellsLevels()`, `String getName()` (the display name, the id when none was given; 0.21.0 or newer).
- A pass id is a code such as `season1`. It is accepted in any case and stored lower-case.

Every function may be called on any thread, a game thread included, and none blocks. A future completes on
a storage thread: do not touch a player, a world or an inventory there. Go back first, on Folia through the
scheduler of the entity. With MCLibs that is `PlatformSchedulers.create(plugin).runForEntity(player, task)` from
`io.github.mcengine.mclibs.bukkit.scheduler` (dependency `io.github.mcengine:mclibs-bukkit:0.9.0`), which
works on every server. Never call `join()` or `get()` on a game thread.

A future fails when storage did not work, so an empty answer always means that there is nothing. Handle it with
`whenComplete` or `exceptionally`.

## Without MCPass

`ensure` does nothing and `ids` is empty.
While MCPass
cannot reach its storage yet, the futures fail.

## Verification

1. Call `ensure("harvest")`, then `ids()`. The list holds `harvest`.
2. `/mcpass editor` shows `harvest`.
