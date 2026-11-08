# Changelog — 0.6.0

**Released:** 2026-11-08

Passes now belong to an **account**, an `account_type` plus an `account_uuid`,
instead of an identity UUID. MCIdentity and MCAgents are optional soft
dependencies, the build uses the shared MCEngine convention plugin against
Minecraft 26.3, and releases ship through the MCEngine/actions workflows.

## Breaking

- `PassProvider`, `IMCPassDB` and `MCPass` take and return an `Account` in place
  of `UUID identityUuid`; `MCPass.getIdentityUuid()` is now `getAccount()` (#10).
- Published artifactIds are `mcpass-api`, `mcpass-common`, `mcpass-bukkit`
  (were `api`, `common`, `bukkit`) (#8).
- The central client calls `/v1/accounts/{type}/{uuid}/passes[...]` (#10).

## Added

- `Account` and `AccountTypes` in `mcpass-api` (#10).
- MCIdentity as a soft dependency: with it, passes belong to the active identity;
  without it, to the player; installed but unreadable, pass features stay off (#10).
- In-place migration of 0.5.x data keyed by `identity_uuid`, on every backend (#10).
- Read-only MCAgents tools `mcpass_get_my_passes`, `mcpass_get_my_active_pass` and
  `mcpass_list_passes` in the new `mcpass-tools` module, registered by reflection
  when MCAgents is installed; see [AI tools](../../../ai-tools.md) (#11).
- Publish and Release workflows calling MCEngine/actions (#9).

## Changed

- Build applies `io.github.mcengine.build-logic` 0.1.0; every platform compiles
  against Minecraft 26.3 (#8).
