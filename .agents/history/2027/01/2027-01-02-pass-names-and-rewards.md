---
name: Pass Names and Rewards
description: Passes got a renameable display name, grant, points, rename and list commands, and AI and reward tools, in 0.21.0.
tags:
  - agents/history
date: 2027-01-02
---

# Pass Names and Rewards

- The pass id stays the stable key. `mcpass_id` got a `name` column, without a migration.
- `commands/PassOrders` backs `/mcpass grant`, `points`, `rename` and the tools that change passes. Giving is also a `reward` tool.
- The central server needs `PUT /api/mcpass/definitions/{pass_id}/name`, which server-axum has on `feat/pass-ids`, not released.
