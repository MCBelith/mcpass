# Changelog — 0.8.0

**Released:** 2026-11-13

A minor release. Passes can sell levels for an MCEconomy currency of their own, and every
command also answers to `/pass`.

## Added

- `/pass`, an alias of `/mcpass`, in every `plugin.yml` (#19).
- Pass levels: an owned pass has a `level`, and a definition a `currency`, `level_cost` and
  `max_level` (#18).
- `/mcpass level` and `/mcpass unlock` to see and buy the next level of the active pass,
  paid through MCEconomy; a failed payment gives the level back (#19).
- `/mcpass currency <passId> <currency> <costPerLevel> <maxLevel>` and
  `/mcpass currency <passId> none` (`mcpass.admin`) (#19).
- `PassCurrencies` in the API: MCEconomy's base coins (`coin`, `copper`, `silver`, `gold`)
  and `credit` are refused as a pass currency (#18).
- API: `MCPass#getLevel`, `MCPassDefinition#getCurrency/getLevelCost/getMaxLevel/sellsLevels`,
  `PassProvider#compareAndSetLevel`, `MCPassProvider#savePassCurrency`, all as default
  methods where they are on an interface (#18).
- `MCEconomy` joins `softdepend` (#19).

## Changed

- The AI tools report each pass's level, and `mcpass_list_passes` the price of passes that
  sell levels. Permission nodes are unchanged (#19).

## Upgrading

Drop in the new jar. On the first start each SQL backend adds the new columns in place, and
existing passes start at level 0 with no currency. MongoDB documents without a level read as
level 0. A central server must add `PUT /v1/definitions/{id}/currency` and
`POST /v1/accounts/{type}/{uuid}/passes/{id}/level` before levels can be set or bought there.
See `wiki/levels.md`.
