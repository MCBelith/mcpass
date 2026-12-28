# AI Tools

[← Back to README](../README.md)

When [MCAgents](https://github.com/MCPaimon/mcagents) is installed, MCPass
registers three read-only AI tools with it, so a player's AI agent can answer
questions about the player's passes. The tools need MCAgents 9.0.0 or newer,
which is a soft dependency: without it
MCPass runs exactly the same and registers nothing.

| Tool | Arguments | Answers |
|---|---|---|
| `mcpass_get_my_passes` | none | The calling player's own passes: id, whether it is active, points, level, and when it ends. |
| `mcpass_get_my_active_pass` | none | The calling player's active pass, or that they have none. |
| `mcpass_list_passes` | none | The ids of every pass the server defines, and the currency, price per level, and level cap of each pass that sells levels. Reads no player's data. |

All three are filed under the `mcpass` MCAgents category.

## Whose data a tool reads

The two `my` tools answer only for the caller. The caller must be an online
player; the server, the console, or an unreadable caller gets
`Error: This tool is only available to an in-game player.` The tools resolve the
caller's pass account exactly as the plugin does: always the player account. No tool takes a player argument, so no tool can read another
player's passes, and no tool writes.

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
| `pass.activated` | audit | A pass became the active one. |
| `pass.deactivated` | audit | The active pass was cleared. |
| `pass.points_added` | audit | Points were added or taken. |
| `pass.points_set` | audit | The points were set. |
| `pass.end_changed` | audit | The end of a pass changed. |
| `pass.level_changed` | audit | The level changed: before and after. |
| `pass_type.saved` | audit | A kind of pass was created or changed. |
| `pass_type.items_changed` | audit | A page of items was edited. |
| `pass_type.price_changed` | audit | The currency, the price or the highest level changed. |

Every use of a command, every menu a player opens, every use of an AI tool, each changed setting, failed and slow
database calls, warnings, the start and the stop are written too. The log never holds chat, passwords, tokens, keys,
addresses, coordinates or items. [The log of every plugin](https://github.com/MCEngine/mclibs/blob/master/wiki/guides/logs.md)
explains the filters and how long entries are kept.
