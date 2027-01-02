---
name: Pass Rewards
description: Release 0.23.0, rewards unlocked in any order for points, money, items and tasks, with AI tools.
tags:
  - agents/history
date: 2027-01-02
---

# Pass Rewards

- `PassRewardStore` keeps seasons, costs, unlocked rewards and progress in every backend. The central server needs MCEngine/server-axum 1.17.0.
- `PassRewardService` unlocks, `PassTaskTracker` counts what players do, `PassCatalog` changes passes. See [[0012-rewards-with-costs]].
- `RewardMenu` is the menu of a pass, `PassRewardOrders` does what the commands and the seven AI tools of `PassRewardTools` ask.
- `mcpass_rename_pass` is now part of `mcpass_edit_pass`.
- The storage tests also passed on PostgreSQL 16 and against a running central server. MySQL, MongoDB and a live Minecraft server were not tested.
