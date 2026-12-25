---
name: Security Audit
description: Fixes from a security audit of pass ownership, level purchases, storage connections and stored items.
tags:
  - agents/history
date: 2026-12-25
---

# Security Audit

- Every player could take every pass and endless heads with `/mcpass get`. It now works for an owned pass only, and its head works only for that player. The node `mcpass.get.any` (default op) gets any pass. One head of a pass at a time.
- An ended pass could be activated and sold levels. `setActivePass` fails with `PassEndedException`, and a purchase answers `LevelPurchase.Status.ENDED`. `MCPass#hasEnded()` is new.
- A storage timeout during a purchase could leave a level nobody paid for. It is set back, with three tries.
- Two activations at once could leave two active passes on PostgreSQL and MongoDB. One statement does it now.
- Points stop at 2147483647 and no longer overflow.
- The end of a pass is the same moment for servers in different time zones: `TIMESTAMPTZ` on PostgreSQL, UTC connections on MySQL.
- MySQL and PostgreSQL connections encrypt when the server can, and the new key `ssl` also checks the certificate.
- `InventorySerialization` is gone. `StoredItems` of MCLibs reads stored items with a filter. Pages stored before cannot be read.
- MCLibs is raised to 0.8.0: an issued central key signs each request, and the central URL must be https. A refused URL or key stops the plugin with one clear line.
- Left out: a payment whose answer is lost, see [[known-issues#^lost-payment-answer]].
- Checked: `./gradlew build` passes. No live server, MySQL, PostgreSQL, MongoDB or central server was used.
- The MCLibs libraries are named `mclibs-*` from 0.8.0 on, because the owner renames the repository to `mclibs`.
