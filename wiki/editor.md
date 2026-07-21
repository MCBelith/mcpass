# In-Game Pass Editor

[← Back to README](../README.md)

MCPass ships an in-game editor for building a pass's item layout and setting its
head texture, so operators no longer edit a config file to design a pass. Pass
definitions and their items live in the database (`mcpass_id` and `mcpass_items`)
rather than `config.yml`.

**Contents**

1. [Permissions](#1-permissions)
2. [Commands](#2-commands)
3. [Editing workflow](#3-editing-workflow)
4. [How items are stored](#4-how-items-are-stored)
5. [Head textures](#5-head-textures)
6. [Account types](#6-account-types)

---

## 1. Permissions

| Permission | Default | Grants |
|---|---|---|
| `mcpass.editor` | op | Opening the pass editor (`/mcpass editor`). |
| `mcpass.admin` | op | Admin commands, including `/mcpass texture`. |

Both default to **op**, so an operator has them without extra setup.

---

## 2. Commands

| Command | Description |
|---|---|
| `/mcpass editor` | Open the selection menu listing every pass definition. |
| `/mcpass editor <passId>` | Open the item editor for a pass, creating the definition first if it does not exist. |
| `/mcpass texture <passId> <base64>` | Set a pass's head texture to a Base64 profile-property value. |

---

## 3. Editing workflow

1. **Selection menu.** `/mcpass editor` opens a read-only, paginated list of every
   pass. Each pass shows as its head; click one to edit it. When no passes exist
   yet, create one with `/mcpass editor <passId>`.
2. **Item editor.** The editor is a six-row menu. The top five rows (slots 0–44)
   are a freely editable canvas; empty slots show a tooltip-less black stained
   glass filler, and the bottom row is a control bar:
   - **Previous / Next** — move between pages. Opening a page beyond the last
     saved page starts a new, empty page; it is created in storage when saved.
   - **Save** — an emerald block. Saving writes the page and immediately re-opens
     it, so what you see always matches what is stored.
3. **Multiple pages.** A pass can hold any number of item pages. Each page is one
   `mcpass_items` row keyed by `(pass_id, index)`.

> The editor is intended for operators, typically in creative mode. Placing an
> item consumes it into the pass layout, exactly like a kit editor. Closing the
> menu without pressing **Save** discards unsaved changes — always Save.

---

## 4. How items are stored

On **Save**, the canvas (slots 0–44) is serialized slot-for-slot to a Base64
string and written to the page's `contents` column, so every item keeps its
exact position and custom layouts are preserved. Filler placeholders are stripped
before saving — a pane you genuinely place (with its normal tooltip) is kept,
while the tooltip-less filler is not. Serialization uses Bukkit's
platform-agnostic object stream, so the same payload round-trips on SpigotMC,
PaperMC, and Folia.

---

## 5. Head textures

Head textures moved out of `config.yml` and into the `mcpass_id.head_texture`
column as a Base64 profile-property value. Set one with
`/mcpass texture <passId> <base64>`; passes without a texture render as a plain
Player Head. The menus read textures from a small RAM cache that is loaded at
startup and refreshed whenever a texture is saved.

---

## 6. Account types

The `mcpass_accounts` table records an `account_type` and `account_uuid`
alongside the identity binding. MCPass always writes `account_type = "identity"`
with the active identity UUID, keeping every pass bound to its identity. The
columns exist so the same schema can describe other owners — a world, a guild, or
a clan — letting the system grow beyond per-identity passes without another
migration.
