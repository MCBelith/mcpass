# Changelog: 0.21.0

**Released:** 2027-01-02

## Added

- `/mcpass all` lists every pass of the server.
- Operators can give a pass (`/mcpass grant`), add points to it (`/mcpass points`) and change the name players see (`/mcpass rename`). The pass id stays, so nobody loses a pass to a rename.
- AI tools to give a pass and points, create and rename a pass, buy the next level and change the active pass. A person confirms each one. Giving a pass or points can also be the reward of another plugin.

## Changed

- Without MCEconomy, `/pass unlock` is not in help or tab completion, and typing it answers `Plugin MCEconomy isn't installed.`

## Upgrading

Stop the server, replace the jar and start the server. A SQL database from an older version needs one column first: `ALTER TABLE mcpass_id ADD COLUMN name VARCHAR(64) NOT NULL DEFAULT ''`. With the central storage, renaming needs a central server that has the pass name route.
