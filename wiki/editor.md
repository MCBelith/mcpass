# In-Game Pass Editor

[← Back to README](../README.md)

MCPass ships an in-game editor for building a pass's item layout and setting its
head texture, so operators no longer edit a config file to design a pass. Pass
definitions and their items live in the database (`mcpass_id` and `mcpass_items`)
rather than the settings.

**Contents**

1. [Permissions](#1-permissions)
2. [Commands](#2-commands)
3. [Editing workflow](#3-editing-workflow)
4. [How items are stored](#4-how-items-are-stored)
5. [Head textures](#5-head-textures)
6. [Account types](#6-account-types)
7. [In-memory page retention](#7-in-memory-page-retention)

---

## 1. Permissions

| Permission | Default | Grants |
|---|---|---|
| `mcpass.gui` | everyone | Opening the pass menu with `/mcpass gui`. |
| `mcpass.get` | everyone | Getting the head of a pass you own with `/mcpass get`. |
| `mcpass.list` | everyone | Listing your passes with `/mcpass list`. |
| `mcpass.active` | everyone | Showing your active pass with `/mcpass active`. |
| `mcpass.level` | everyone | Showing the level of your active pass with `/mcpass level`. |
| `mcpass.unlock` | everyone | Buying the next level with `/mcpass unlock`. |
| `mcpass.all` | everyone | Listing every pass of the server with `/mcpass all`. |
| `mcpass.grant` | op | `/mcpass grant <player> <passId>`: gives an online player a pass. |
| `mcpass.points` | op | `/mcpass points <player> <passId> <amount>`: adds points to a pass the player owns. |
| `mcpass.rename` | op | `/mcpass rename <passId> <new name>`: changes the name players see. The id stays. |
| `mcpass.editor` | op | Opening the pass editor (`/mcpass editor`) and editing existing passes. |
| `mcpass.create` | op | Creating a new pass id through the editor (`/mcpass editor <newPassId>`). |
| `mcpass.get.any` | op | Getting the head of a pass you do not own with `/mcpass get`, which also needs `mcpass.get`. That head works for everybody. |
| `mcpass.rewards`, `mcpass.info` | everyone | Seeing what a pass holds, see [Pass rewards](rewards.md). |
| `mcpass.capture`, `mcpass.cost`, `mcpass.season`, `mcpass.delete` | op | Filling, pricing, timing and deleting a pass by command, see [Pass rewards](rewards.md). |
| `mcpass.admin` | op | Admin commands, including `/mcpass texture` and `/mcpass currency` (see [Pass levels](levels.md)). |

`/mcpass help` and tab completion show a player only the commands they may use, and the server hides
`/mcpass` from a player who has none of the permissions. Splitting
`mcpass.create` from `mcpass.editor` lets a server grant staff the ability to
edit existing passes while reserving the creation of new pass ids for admins.

---

## 2. Commands

| Command | Description |
|---|---|
| `/mcpass create <passId> [headTexture]` | Create a pass definition. The head texture is optional; omit it to use the default plain Player Head. Requires `mcpass.create`. |
| `/mcpass editor` | Open the selection menu listing every pass definition. |
| `/mcpass editor <passId>` | Open the item editor for a pass. Creating the definition when it does not exist requires `mcpass.create`. |
| `/mcpass texture <passId> <base64>` | Set a pass's head texture to a Base64 profile-property value. |

---

## 3. Editing workflow

1. **Selection menu.** `/mcpass editor` opens a read-only, paginated list of every
   pass, titled `Pass Editor - Page {n}`. Each pass shows as its head; click one
   to edit it. When no passes exist yet, create one with `/mcpass create <passId>`
   or `/mcpass editor <passId>`.
2. **Item editor.** The editor is a six-row menu titled
   `Pass {Id} Editor - Page {n}` (for example `Pass Vip Editor - Page 1`), so the
   page number lives in the title rather than an item. The places 10 to 16 and
   18 to 44 hold the rewards; every other place is locked. Empty places show a
   tooltip-less black stained glass filler, and the bottom row is a control bar:
   - **In-memory countdown (slot 45)** — a clock showing how long this page stays
     in memory after operators leave it (see [In-memory page retention](#7-in-memory-page-retention)).
   - **Save (slot 46)** — an emerald block. Saving writes the page and immediately
     re-opens it, so what you see always matches what is stored.
   - **Previous Page (slot 48) / Next Page (slot 50)** — move between pages. The
     arrows appear only when there is a page to turn to: Previous once you are
     past page one, and Next when a later saved page exists or the current page
     holds at least one item (starting a new, empty page that is created in
     storage when saved).
   - **Set Custom Head (slot 49)** — hold a player head and click to copy its
     texture onto the pass, so the pass renders with that head in every menu. It
     is the in-game equivalent of `/mcpass texture` and needs no Base64 string.
3. **Multiple pages.** A pass can hold any number of item pages. Each page is one
   `mcpass_items` row keyed by `(pass_id, index)`.

> The editor is intended for operators, typically in creative mode. Placing an
> item consumes it into the pass layout, exactly like a kit editor. Closing the
> menu without pressing **Save** discards unsaved changes — always Save.

---

## 4. How items are stored

On **Save**, the rewards (10 to 16 and 18 to 44) is serialized slot-for-slot to a Base64
string and written to the page's `contents` column, so every item keeps its
exact position and custom layouts are preserved. Filler placeholders are stripped
before saving — a pane you genuinely place (with its normal tooltip) is kept,
while the tooltip-less filler is not. Serialization uses `StoredItems`
of MCLibs, which compresses Bukkit's object stream, so the same payload round-trips on SpigotMC,
PaperMC, and Folia. A page that cannot be read is not opened, and one that
cannot be saved is reported, so a stored page is never replaced by an empty one.
On MySQL a page can hold up to 64 KB; spread larger items over more pages.

---

## 5. Head textures

Head textures are in the `mcpass_id.head_texture`
column as a Base64 profile-property value. Set one either from the editor's
**Set Custom Head** button (slot 49) by holding a player head, or with
`/mcpass texture <passId> <base64>`; passes without a texture render as a plain
Player Head. The **Set Custom Head** button reads the held head's own skin and
stores it in the same Base64 form, so both paths write identical values. The
menus read textures from a small RAM cache that is loaded at startup and
refreshed whenever a texture is saved.

---

## 6. Account types

The `mcpass_accounts` table is keyed by `account_type` and `account_uuid`. MCPass
writes `player` with the player UUID. The same key can describe other owners — a
world, a guild, or a clan — through the API, without a schema change.

Each activation head carries the same `account_type` in its persistent data
container (alongside the `mcpass_id` it activates). Right-clicking a head reads
only that container — never the item's name or lore, which players can change —
and activates the pass for the clicking player's account when the type is
`player`; a head without the tag counts as `player`. A head from `/mcpass get` also
carries `bound_to`, the UUID of the one player it works for.

---

## 7. In-memory page retention

The editor never loads every page of every pass into RAM. It loads **only the
page an operator opens**, and keeps that page in memory while at least one
operator is viewing it and for a short window after the last one leaves.

- Changing page or closing the menu starts the page's countdown; it is dropped
  from memory once the countdown elapses.
- If another operator opens the same page while it is counting down, the
  countdown is cancelled and only restarts when that operator leaves too.
- The clock at slot 45 shows the configured window, and saving refreshes the
  retained copy so a re-open never re-reads the database.

The window is set in the settings (minutes):

```yaml
GUI:
  # Minutes an editor item page is kept in memory after the last operator
  # viewing it changes page or closes the menu.
  in_memory_count_down: 5
```
