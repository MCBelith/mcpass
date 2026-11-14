# Changelog — 0.9.0

**Released:** 2026-11-14

A minor release with breaking changes. MCIdentity 5.0.0 gives each player one character
that wears one profession at a time, so every pass now belongs to the player account
(`player` plus the player UUID) and MCPass no longer reads MCIdentity.

## Changed

- Every player's passes belong to the `player` account (#22).
- The active pass cache is loaded when a player joins and dropped when they quit, in place
  of the MCIdentity equip and unequip events (#22).
- Pass heads are tagged `player`, and an untagged head counts as `player` (#22).
- MCIdentity leaves `softdepend` in every `plugin.yml` (#22).

## Removed

- `Account.identity(UUID)` and `AccountTypes.IDENTITY` from the API (#22).
- `IdentitySource`, `AccountResolver.identities` and `AccountResolver.unavailable` from
  `common` (#22).
- The `bukkit/identity` package: `AccountBinding`, `MCIdentityBridge` and
  `ActiveIdentity` (#22).
- The in place migration of 0.5.x rows keyed by `identity_uuid`, on every backend (#22).

## Upgrading

Drop in the new jar. Plugins that built an identity account through the API use
`Account.player(UUID)` instead. Rows written as `identity` accounts are not converted.
