# Changelog — 0.7.0

**Released:** 2026-11-12

A minor release. Every MCPass AI tool names a permission node, so MCAgents 6.9.0 and
later only offer a player the tools they may use and no tokens go on the rest.

## Added

- `PluginTool#getPermission()`, answered to MCAgents through the tool adapter (#15).
- `mcpass.tool.mcpass_list_passes` (`default: true`) for `mcpass_list_passes` (#15).
- `mcpass.tool.mcpass_get_my_passes` (`default: true`) for `mcpass_get_my_passes` (#15).
- `mcpass.tool.mcpass_get_my_active_pass` (`default: true`) for `mcpass_get_my_active_pass` (#15).

## Upgrading

Drop in the new jar. Players keep the tools they have today; deny a node to hide one.
Older MCAgents versions ignore the nodes.
