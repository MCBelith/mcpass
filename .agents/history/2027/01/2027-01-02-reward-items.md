---
name: Reward Items by Name
description: Release 0.25.0, the AI adds rewards by name, and an item of a plugin such as a backpack stays what it is.
tags:
  - agents/history
date: 2027-01-02
---

# Reward Items by Name

- Cause: an AI tool could only name a material or copy the inventory. A backpack is a player head with data of MCBackpack, so the AI wrote `player_head`. No tool said that it adds a named reward either.
- `WantedItems` finds the item: `PluginItemLookup` of MCLibs 0.21.0, `ItemFactory#createItemStack` for data in brackets, a material, the hand or a slot.
- `mcpass_add_rewards` and `mcpass_create_pass` take `items`; `RewardPlaces` picks free numbers. `mcpass_list_reward_items` is new.
- An item that exists once is refused, by the tools, `/mcpass capture` and the editor.
