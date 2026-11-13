# AI Tools

[← Back to README](../README.md)

When [MCAgents](https://github.com/MCPaimon/mcagents) is installed, MCPass
registers three read-only AI tools with it, so a player's AI agent can answer
questions about the player's passes. MCAgents is a soft dependency: without it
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
caller's pass account exactly as the plugin does: the active identity when
MCIdentity is installed (a player with none equipped is told to equip one), the
player otherwise. No tool takes a player argument, so no tool can read another
player's passes, and no tool writes.

## How they are bound

MCPass does not compile against MCAgents. The pure-Java `tools` module defines
the tools against a local `PluginTool` contract and `MCAgentsToolAdapter`, which
builds a `java.lang.reflect.Proxy` of `io.github.mcpaimon.mcagents.tools.AITool`
from MCAgents' own class loader. On enable, `bukkit/agents/MCAgentsBridge` reads
MCAgents' provider, registers the category where MCAgents supports it, and
registers one proxy per tool. The server log names the tools it registered, or
why it registered none.

MCAgents cannot unregister a tool. After reloading MCPass alone, the tools from
the previous load answer with an error until MCAgents restarts too.

## Permissions

Every tool has a permission node. MCAgents 6.9.0 and later only offer a player the
tools they are OP for or hold the node of, so nobody spends tokens on a tool they cannot
use, and they check the node again when the tool runs. The server caller is never
restricted. Older MCAgents versions ignore the nodes.

| Tool | Node | Default |
|---|---|---|
| `mcpass_list_passes` | `mcpass.tool.mcpass_list_passes` | `true` |
| `mcpass_get_my_passes` | `mcpass.tool.mcpass_get_my_passes` | `true` |
| `mcpass_get_my_active_pass` | `mcpass.tool.mcpass_get_my_active_pass` | `true` |

`mcpass.tool.*` grants every tool with a `true` default; deny one node to hide that tool from a player.
