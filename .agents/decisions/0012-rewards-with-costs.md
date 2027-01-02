---
name: 0012 Rewards With Costs
description: Each item of a pass is a reward a player unlocks once, and its cost is one line of text that may ask for points, money, items and tasks.
tags:
  - agents/decision
date: 2027-01-02
status: accepted
---

# 0012 Rewards With Costs

## Context

The owner wants pass items that are unlocked in any order, for points, several currencies, several items and things to do, all
of it changeable while a pass runs, by command and by AI.

## Decision

- A cost is text that `RewardCost` reads. Commands, AI tools, settings and the storage use the same text, so a new kind of task is one value of `TaskType`.
- A reward is claimed in the storage before it is paid. The claim is atomic, so two servers never charge twice. A failed payment is paid back in reverse order and the claim is released.
- Points are taken first, then currencies, then items. A paid reward that does not fit in the inventory stays unlocked and is handed out later for free.
- Tasks are counted in memory for the active pass of an online player and saved every minute, so an event never waits for a database.
- Places 9 and 17 are not rewards, because MCRealm and MCMultiverse use them in the inventory of a player.
- Without a cost the setting `rewards.default_cost` counts, read at the time, so passes made before this cost something too.

## Consequences

- Items an older version stored at 0 to 9 or 17 are not shown, and the next save drops them.
- Points are spent, so a player who pays shows fewer points when a pass has ended.
- `PassTaskTracker` reads costs again every five minutes, for changes made on another server.
- The central server needs `MCEngine/server-axum` 1.17.0.
