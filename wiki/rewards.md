# Pass Rewards

[← Back to README](../README.md)

Every item in a pass is a reward. A player unlocks rewards one by one and in any order, once for each pass, and each
reward can cost points, money, items and things to do.

## Where rewards are

A pass has as many pages as you like, and you can add pages while it runs. A page has 34 rewards, numbered like the
inventory of a player: **10 to 16** and **18 to 44**. 9 and 17 stay free, because MCRealm and MCMultiverse use them for
their page buttons. Every empty place in the menus is black glass without a tooltip.

## For players

| Command | Permission | What it does |
|---|---|---|
| `/mcpass rewards [passId]` | `mcpass.rewards` | Opens the rewards of your active pass, or looks at another pass. |
| `/mcpass info <passId> [page]` | `mcpass.info` | Writes what a pass holds, what each reward costs, and when the pass starts and ends. |

Click a reward to unlock it. You need to own the pass, and it must be your active one. You can own many passes at the same
time, but only one is active. Click the head in the middle to make the pass you look at the active one.

- Costs are taken all together or not at all. When something is missing, the answer says what.
- An item you pay with must be a plain one. A renamed or enchanted item is never taken.
- Points you pay with are gone from the pass.
- When your inventory is full, the reward stays unlocked. Make room and click it again, which costs nothing.

## For operators

| Command | Permission | What it does |
|---|---|---|
| `/mcpass capture <passId> [page]` | `mcpass.capture` | Copies the items at 10 to 16 and 18 to 44 of your inventory to a new page, or to the page you name. Each goes to the same number. You keep the items. |
| `/mcpass cost <passId> <page> <numbers> <cost>` | `mcpass.cost` | Prices rewards. Numbers are `10`, `10,12`, `18-44` or `all`. |
| `/mcpass cost <passId> <page> <numbers> default` | `mcpass.cost` | Uses the cost of the pass again. |
| `/mcpass cost <passId> default <cost>` | `mcpass.cost` | Sets what every reward without its own cost costs. |
| `/mcpass season <passId> <start> <end>` | `mcpass.season` | Sets when a pass runs. |
| `/mcpass delete <passId> confirm` | `mcpass.delete` | Deletes a pass for everybody. This cannot be undone. |

`/mcpass editor` changes the items by hand, see [the editor](editor.md). The AI can do all of this too, see
[AI tools](ai-tools.md).

## Items the AI can use

The AI names an item, and the server makes it. So an item of a plugin is the real one with all its data, and the AI never
writes that data itself.

| Item | Example |
|---|---|
| A plain item | `diamond:5` |
| An item of a plugin | `mcbackpack:backpack_27`. It works for every plugin that offers its items through MCLibs, such as MCBackpack 4.14.0 or newer. |
| An item with data, as in the give command | `diamond_sword[custom_name='Excalibur',enchantments={sharpness:5}]` |
| An item you have, copied exactly | the one in your hand, or `slot:10` in your inventory |

Every player gets a copy of a reward. A backpack that somebody used cannot be a reward, because every copy would open the
same backpack. Use a new one: each player who opens it gets a backpack of their own.

## Costs

A cost is a list of parts with spaces between them, as many as you need:

```
/mcpass cost season1 1 44 points:1000 currency:star:5 item:iron_ingot:22 item:gold_block:30 kill:zombie:10
```

| Part | Example | Meaning |
|---|---|---|
| `points` | `points:1000` | Points of the pass |
| `currency` | `currency:star:5` | An MCEconomy currency |
| `item` | `item:iron_ingot:22` | Items from the inventory |
| `kill` | `kill:zombie:10` | Kill mobs |
| `mine` | `mine:iron_ore\|deepslate_iron_ore:50` | Break blocks. A block a player placed does not count. |
| `place` | `place:stone:20` | Place blocks |
| `collect` | `collect:emerald:300` | Pick items up. What a player threw away does not count. |
| `craft` | `craft:bread:16` | Craft items |
| `fish` | `fish:any:5` | Catch items |
| `eat` | `eat:apple:3` | Eat or drink |
| `walk_chunks` | `walk_chunks:250` | Walk into other chunks. Flying, gliding, riding and walking back and forth do not count. |
| `play_minutes` | `play_minutes:60` | Be online |
| `task` | `task:boss_fight:3` | Something another plugin counts through the [API](api.md) |

A `|` between names means any of them, `any` means everything, and `free` costs nothing. Things to do count only for the
active pass, only while it runs, and from the moment the cost is set.

A reward without its own cost uses the cost of its pass. A pass without one uses the setting `rewards.default_cost`, which
is `points:1000`.

## When a pass runs

A start or an end is `now`, `none`, a time from now such as `30d` or `1d12h`, a date such as `2027-02-01`, or
`2027-02-01T18:00` in the time of the server. Nobody unlocks a reward before the start or after the end. A reward that was
paid in time can still be taken.

## Chat alerts

MCPass tells players in the chat what happened to them. Each alert is a setting that you can turn off, with
`/mclibs settings set MCPass alerts.<name> false` or by asking the AI. It counts at once.

| Setting | The player is told |
| --- | --- |
| `alerts.pass_received` | They were given a pass or keys of a pass. |
| `alerts.points_received` | They were given points. |

## Good to know

- Blocks that players placed are remembered until the next restart.
- Servers that share a database hear a changed cost within five minutes.
- With the central server, rewards need `MCEngine/server-axum` 1.17.0 or newer.
