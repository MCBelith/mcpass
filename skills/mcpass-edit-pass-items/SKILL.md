---
name: mcpass-edit-pass-items
description: Lets another plugin read and write the pages of reward items that the in-game editor of MCPass stores for a pass. Use it when your plugin hands out or generates pass rewards.
metadata:
  tags: agents/skill plugin/mcpass
  updated: "2026-12-26"
---

# Edit the Items of a Pass in MCPass

Operators lay out the items of a pass in pages of 45 slots. This skill reads and writes those pages.
Players can unlock only the items at 10 to 16 and 18 to 44. Leave the other slots empty.

## When to Use

- Your plugin gives players the items of a pass page.
- Your plugin fills pass pages from its own data.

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
    compileOnly 'io.github.mcbelith:mcpass-common:0.20.0'
    compileOnly 'io.github.mcengine:mclibs-bukkit:0.9.0' // StoredItems
}
```

- Never shade these libraries into your jar. The server already runs them.

## Steps

1. Add this class. Call its methods from any thread:

```java
package com.example.yourplugin;

import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcengine.mclibs.bukkit.item.StoredItems;

import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;

import java.util.concurrent.CompletableFuture;

/** Reads and writes pass item pages. */
public final class PassItems {

    private static final int SLOTS = 45;

    /** @return a future with the items of a page, empty when the page was never saved */
    public CompletableFuture<ItemStack[]> read(String passId, int page) {
        MCPassProvider mcpass = mcpass();
        if (mcpass == null) {
            return CompletableFuture.completedFuture(new ItemStack[0]);
        }
        return mcpass.getPassItems(passId, page)
                .thenApply(stored -> StoredItems.decode(stored.orElse(null), SLOTS));
    }

    /** Appends a new page of at most 45 items after the last saved one. */
    public CompletableFuture<Integer> append(String passId, ItemStack[] items) {
        MCPassProvider mcpass = mcpass();
        if (mcpass == null) {
            return CompletableFuture.completedFuture(0);
        }
        String contents = StoredItems.encode(items);
        return mcpass.getPassItemPageCount(passId).thenCompose(count ->
                mcpass.savePassItems(passId, count + 1, contents).thenApply(done -> count + 1));
    }

    /** The API of MCPass, or null on a server without it. Looked up at every call. */
    private static MCPassProvider mcpass() {
        return Bukkit.getPluginManager().isPluginEnabled("MCPass")
                ? Bukkit.getServicesManager().load(MCPassProvider.class) : null;
    }
}
```

2. The signatures:

   - `CompletableFuture<Optional<String>> getPassItems(String passId, int page)`: pages start at 1.
   - `CompletableFuture<Integer> getPassItemPageCount(String passId)`: the highest saved page, 0 for none.
   - `CompletableFuture<Void> savePassItems(String passId, int page, String contentsBase64)`: replaces the page.
     On MySQL a page larger than 64 KB is refused.
   - `io.github.mcengine.mclibs.bukkit.item.StoredItems`: `static String encode(ItemStack[] items)` and
     `static ItemStack[] decode(String contents, int maxSlots)`. Null is an empty slot, and null or empty text is
     no items. Both throw `IllegalStateException` when the items cannot be written or read; a future then fails.
     MCPass newer than 0.15.0 is needed: older versions store pages in another format.

   An operator who has a page open in the editor, or opened it a few minutes ago, may still see the old contents
   and overwrite your change when saving. `append` is not safe against two callers at once.

- A pass id is accepted in any case and stored lower-case.

Every function may be called on any thread, a game thread included, and none blocks. A future completes on
a storage thread: do not touch a player, a world or an inventory there. Go back first, on Folia through the
scheduler of the entity. With MCLibs that is `PlatformSchedulers.create(plugin).runForEntity(player, task)` from
`io.github.mcengine.mclibs.bukkit.scheduler` (dependency `io.github.mcengine:mclibs-bukkit:0.9.0`), which
works on every server. Never call `join()` or `get()` on a game thread.

A future fails when storage did not work, so an empty answer always means that there is nothing. Handle it with
`whenComplete` or `exceptionally`.

## Without MCPass

`read` gives no items and `append` gives 0.
While MCPass
cannot reach its storage yet, the futures fail.

## Verification

1. Lay out items with `/mcpass editor season1` and save. `read("season1", 1)` gives them.
2. `append("season1", items)` gives the next page number, and the editor shows that page.
