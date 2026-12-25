# Changelog: 0.16.0

**Released:** 2026-12-25

Fixes from a security check of the plugin. Passes and levels can no longer be had for free.

## Added

- Node `mcpass.get.any` (operators): get the head of a pass you do not own.

## Fixed

- `/mcpass get` gave every player the head of every pass. It now works only for a pass you own, the head works only for you, and you get one at a time.
- A pass that ended can no longer be activated, and sells no levels.
- A level stayed when the database did not answer in time and no money was taken. It is now set back.
- Two activations at the same moment left two active passes.
- Points stop at 2147483647 and no longer turn negative.
- A pass ends at the same moment in every time zone.

## Changed

- MySQL and PostgreSQL connections are encrypted when the database can do it. The new key `ssl: true` also checks the certificate.
- The central server must have an `https` address, unless it runs on the same machine. An issued key (`mcc_...`) signs each request and is never sent.

## Upgrading

Needs MCLibs 0.8.0 or newer. Update MCLibs first. Delete the old pass database, because its format changed, then replace the jar and restart.
