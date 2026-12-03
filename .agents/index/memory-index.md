---
name: Memory Index
description: Lists the MCPass task records under .agents/memory/.
---

# Memory Index

Scope: `.agents/memory/`.
Parent: [Root Index](root-index.md).

Read this index every session and load only the rows that match the request.

| File | Purpose |
|---|---|
| [`tasks/mcpass-modernize.md`](../memory/tasks/mcpass-modernize.md) | Task record for bringing MCPass up to the MCAgents layout, the MCEngine build and CI, MCAgents tools, and optional MCIdentity with account_type/account_uuid keys. |
| [`tasks/pass-levels.md`](../memory/tasks/pass-levels.md) | Task record for pass levels bought with a per-pass MCEconomy currency, the /pass alias, and the reserved base-currency check; closes with release 0.8.0. |
| [`tasks/profession-wearing.md`](../memory/tasks/profession-wearing.md) | Task record for MCPass 0.9.0, every pass owned by the player account, the MCIdentity bridge removed, and the pre 0.6.0 identity_uuid migration deleted. |
| [`tasks/shared-accounts.md`](../memory/tasks/shared-accounts.md) | Task record for MCPass 0.10.0, every pass row keyed to the shared accounts table and MCMultiverse and MCRealm added as soft dependencies. |
| [`tasks/tool-permissions.md`](../memory/tasks/tool-permissions.md) | Task record for giving every MCPass AI tool a permission node that MCAgents 6.9.0 filters a player's tool list by, released as 0.7.0. |
