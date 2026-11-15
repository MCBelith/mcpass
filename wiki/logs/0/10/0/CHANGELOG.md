# Changelog — 0.10.0

**Released:** 2026-11-20

A minor release. Every pass row references the shared `accounts` table that MCMultiverse,
MCRealm and the other account-keyed plugins create with the same statement, and MCPass loads
after MCMultiverse and MCRealm when they are installed.

## Added

- The shared `accounts` table, created on every SQL backend with the canonical statement of
  its dialect, read from `schema/accounts/{dialect}.sql` by `SharedAccounts` (#25).
- `SharedAccountsTest`, pinning the SHA-256 of each dialect's statement, and
  `SQLiteSharedAccountsTest` (#25).
- `MCMultiverse` and `MCRealm` in every `softdepend`, after `MCAgents` and `MCEconomy` (#26).

## Changed

- `mcpass_accounts` references `accounts (account_type, account_uuid)` with
  `ON DELETE CASCADE`, and its account columns use the shared types: `TEXT` on SQLite,
  `VARCHAR(50)` for the type on MySQL and PostgreSQL, and `UUID` on PostgreSQL (#25).
- The account row is inserted if missing before a pass is created; MongoDB inserts it into
  the `accounts` collection (#25).
- SQLite connections enforce foreign keys (#25).

## Upgrading

There is no migration: the plugin was not in production. The central backend is unchanged.
