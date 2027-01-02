# AI Tools

[← Back to README](../README.md)

When [MCAgents](https://github.com/MCPaimon/mcagents) is installed, MCPass
registers its AI tools with it: six that read and eleven that change passes. The tools need MCAgents 9.0.0 or newer,
which is a soft dependency: without it
MCPass runs exactly the same and registers nothing.

| Tool | Arguments | Answers |
|---|---|---|
| `mcpass_get_my_passes` | none | The calling player's own passes: id, whether it is active, points, level, and when it ends. |
| `mcpass_get_my_active_pass` | none | The calling player's active pass, or that they have none. |
| `mcpass_list_passes` | none | The ids of every pass the server defines, and the currency, price per level, and level cap of each pass that sells levels. Reads no player's data. |
| `mcpass_read_pass` | `pass`, `page` | What a pass holds on a page, what each reward costs, when it started and when it ends or that it has no end, and how far the caller is. |
| `mcpass_unlock_reward` | `page`, `number` | Unlocks a reward of the caller's own active pass and takes what it costs. |
| `mcpass_unlock_level` | none | Buys the next level of the caller's own active pass. |
| `mcpass_activate_pass` | `pass` | Makes a pass the caller owns their active one. |
| `mcpass_get_player_passes` | `player` | The passes of any player, by name or UUID, also offline: the active one, points, level, end and how many rewards they unlocked. |
| `mcpass_give_pass` | `player`, `pass` | Gives an online player a pass. Also a reward of other plugins. |
| `mcpass_give_key` | `player`, `pass`, `amount` | Gives an online player tradable keys of a pass; `amount` is 1 to 64, 1 when left out. Also a reward of other plugins. |
| `mcpass_give_points` | `player`, `pass`, `amount` | Adds points to a pass an online player owns. Also a reward of other plugins. |
| `mcpass_create_pass` | `pass`, `name`, `head_texture`, `starts`, `ends`, `cost`, `items`, `from_inventory` | Creates a pass, with the rewards named in `items`. With `from_inventory` the items of the caller's inventory become its first page. |
| `mcpass_edit_pass` | `pass`, `name`, `head_texture`, `starts`, `ends`, `cost` | Changes what is given and leaves the rest. The id stays. |
| `mcpass_list_reward_items` | none | The items of plugins a reward can be, such as backpacks, and what is in the caller's inventory. |
| `mcpass_add_rewards` | `pass`, `page`, `items`, `cost` | Adds the rewards named in `items` at free numbers, and never replaces one. Without `items` it copies the caller's inventory to a new page, or to the page named. |
| `mcpass_edit_reward` | `pass`, `page`, `numbers`, `cost`, `item` | Changes the cost or the item of rewards. The item is named as for a new reward, or removed. |
| `mcpass_delete_pass` | `pass` | Deletes a pass for everybody. |

[Pass rewards](rewards.md) explains numbers, costs and times. You can ask like this:

```
/mcpass ask Create a pass summer with the items in my inventory that ends in 30 days
/mcpass ask Add a backpack with 27 slots and 5 diamonds to the pass summer for 500 points each
/mcpass ask Put a diamond sword named Excalibur with sharpness 5 at number 44 of the pass summer
/mcpass ask What is in the pass summer and when does it end?
/mcpass ask Make number 44 of the pass summer cost 30 gold blocks and 10 zombies
/mcpass ask Delete the pass summer
```

All are filed under the `mcpass` MCAgents category, and the three rewards also under `reward`.
A person confirms every tool that changes something.

## Whose data a tool reads

The two `my` tools answer only for the caller. The caller must be an online
player; the server, the console, or an unreadable caller gets
`Error: This tool is only available to an in-game player.` The tools resolve the
caller's pass account exactly as the plugin does: always the player account. Only `mcpass_get_player_passes` reads another
player's passes, and like every tool that takes a player it is for operators.

## How they are bound

MCPass does not compile against MCAgents. The pure-Java `tools` module
implements the `AgentTool` contract of the MCLibs plugin. On enable MCPass asks
MCLibs for the running agent service, which MCAgents provides, and registers the
category and the tools there. The server log names the tools it registered, or
says that MCAgents is not running.

MCAgents cannot unregister a tool. After reloading MCPass alone, the tools from
the previous load answer with an error until MCAgents restarts too.

## Permissions

Every tool has a permission node. MCAgents only offers a player the
tools they are OP for or hold the node of, so nobody spends tokens on a tool they cannot
use, and it checks the node again when the tool runs. The server caller is never
restricted.

| Tool | Node | Default |
|---|---|---|
| `mcpass_list_passes` | `mcpass.tool.mcpass_list_passes` | `true` |
| `mcpass_get_my_passes` | `mcpass.tool.mcpass_get_my_passes` | `true` |
| `mcpass_get_my_active_pass` | `mcpass.tool.mcpass_get_my_active_pass` | `true` |
| `mcpass_read_pass` | `mcpass.tool.mcpass_read_pass` | `true` |
| `mcpass_unlock_reward` | `mcpass.tool.mcpass_unlock_reward` | `true` |
| `mcpass_unlock_level` | `mcpass.tool.mcpass_unlock_level` | `true` |
| `mcpass_activate_pass` | `mcpass.tool.mcpass_activate_pass` | `true` |
| `mcpass_get_player_passes` | `mcpass.tool.mcpass_get_player_passes` | `op` |
| `mcpass_give_pass` | `mcpass.tool.mcpass_give_pass` | `op` |
| `mcpass_give_key` | `mcpass.tool.mcpass_give_key` | `op` |
| `mcpass_give_points` | `mcpass.tool.mcpass_give_points` | `op` |
| `mcpass_create_pass` | `mcpass.tool.mcpass_create_pass` | `op` |
| `mcpass_edit_pass` | `mcpass.tool.mcpass_edit_pass` | `op` |
| `mcpass_add_rewards` | `mcpass.tool.mcpass_add_rewards` | `op` |
| `mcpass_list_reward_items` | `mcpass.tool.mcpass_list_reward_items` | `op` |
| `mcpass_edit_reward` | `mcpass.tool.mcpass_edit_reward` | `op` |
| `mcpass_delete_pass` | `mcpass.tool.mcpass_delete_pass` | `op` |

`mcpass.tool.*` grants every tool with a `true` default; deny one node to hide that tool from a player.

## Ask the AI

| Command | Permission | What it does |
| --- | --- | --- |
| `/mcpass ask <text>` | `mcpass.ask` | Asks the AI one question or gives it one task. |
| `/mcpass chat [text]` | `mcpass.chat` | Starts a conversation. Write in the chat, and type `exit` to end it. |

These need MCAgents and MCAgentsChat. The AI gets only the tools of this plugin that you may use yourself, so an answer
costs few tokens. It asks before it changes something, as your `/agents mode` says. Wait for an answer before you send
the next message. Everyone has both permissions.
Changing settings also needs `mcpass.settings`, which operators have.
## Event and audit log

MCPass writes what happens to the log of MCLibs. `/mcpass log events` shows it, and `/mcpass log audit` shows who changed what.
Both need `mcpass.log`, which operators have. Whoever has it can also ask the AI, with `/mcpass ask`.

| Entry | Log | What it says |
| --- | --- | --- |
| `pass.level_bought` | event | A player bought a level: the pass, the level, the price, and why it was refused. |
| `pass.given` | audit | A player got a pass. |
| `pass.key_given` | audit | A player got pass keys: the pass and how many. |
| `pass.key_used` | audit | A player claimed a pass with a key. |
| `pass.activated` | audit | A pass became the active one. |
| `pass.deactivated` | audit | The active pass was cleared. |
| `pass.points_added` | audit | Points were added or taken. |
| `pass.points_set` | audit | The points were set. |
| `pass.end_changed` | audit | The end of a pass changed. |
| `pass.level_changed` | audit | The level changed: before and after. |
| `pass_type.saved` | audit | A kind of pass was created or changed. |
| `pass_type.items_changed` | audit | A page of items was edited. |
| `pass_type.price_changed` | audit | The currency, the price or the highest level changed. |
| `pass_type.season_changed` | audit | The start, the end or the cost of a pass changed. |
| `pass_type.reward_cost_changed` | audit | A reward got a cost, or uses the one of its pass again. |
| `pass_type.deleted` | audit | A pass was deleted. |
| `pass.reward_unlocked` | audit | A reward was paid: the pass, the page and the number. |
| `pass.reward_locked` | audit | A payment failed, so the reward was locked again. |
| `pass.reward_collected` | audit | The item was handed out. |
| `pass.reward_kept_for_later` | audit | The inventory was full, so the item waits. |
| `pass.points_spent` | audit | Points were paid for a reward. |
| `pass.reward_taken` | event | A player asked for a reward, and how it went. |

Every use of a command, every menu a player opens, every use of an AI tool, each changed setting, failed and slow
database calls, warnings, the start and the stop are written too. The log never holds chat, passwords, tokens, keys,
addresses, coordinates or items. [The log of every plugin](https://github.com/MCEngine/mclibs/blob/master/wiki/guides/logs.md)
explains the filters and how long entries are kept.
