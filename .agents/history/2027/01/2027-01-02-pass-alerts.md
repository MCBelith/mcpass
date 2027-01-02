---
name: Pass Alerts and Player Lookup
description: Release 0.24.0, a chat message when a player is given a pass, keys or points, and the passes of any player for operators.
tags:
  - agents/history
date: 2027-01-02
---

# Pass Alerts and Player Lookup

- `PassOrders` tells the player through `PlayerAlerts` of MCLibs 0.20.0. The commands, the AI tools and the rewards of other plugins all go through it. A plugin that calls `MCPassProvider` itself tells the player itself.
- `mcpass_get_player_passes` comes from `PlayerLookupTool`; `PlayerPasses` writes the answer.
