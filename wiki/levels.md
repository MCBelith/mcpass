# Pass Levels

[← Back to README](../README.md)

A pass can sell **levels** for an [MCEconomy](https://github.com/MCClauneck/mceconomy)
currency. Each pass picks its own currency: several passes may share one, or each may have a
currency of its own. A player buys the next level of their **active** pass with
`/pass unlock`, and the price comes out of the wallet of the same account that owns the
pass (the player account).

**Contents**

1. [Requirements](#1-requirements)
2. [Commands](#2-commands)
3. [Setting a pass's currency](#3-setting-a-passs-currency)
4. [Reserved currencies](#4-reserved-currencies)
5. [How a purchase works](#5-how-a-purchase-works)

---

## 1. Requirements

- **MCEconomy** 3.0.0 or newer, installed and enabled. It is a soft dependency: without it, MCPass runs as
  before and `/pass unlock` is not in help or tab completion, and typing it answers `Plugin MCEconomy isn't installed.`
- The currency must exist in MCEconomy: add it under `currencies:` in
  the settings of MCEconomy first (see MCEconomy's `wiki/currencies.md`).

---

## 2. Commands

`/pass` is an alias of `/mcpass`, so every command below works with either.

| Command | Who | Does |
|---|---|---|
| `/pass level` | `mcpass.level`, everyone | Shows the active pass's level, its cap, and the next level's price. |
| `/pass unlock` | `mcpass.unlock`, everyone | Buys the next level of the active pass. |
| `/pass currency <passId> <currency> <costPerLevel> <maxLevel>` | `mcpass.admin` | Makes a pass sell levels: `costPerLevel` of `currency` each, up to `maxLevel`. |
| `/pass currency <passId> none` | `mcpass.admin` | Stops a pass selling levels. Levels already bought are kept. |

---

## 3. Setting a pass's currency

```text
/pass currency season1 season_star 25 50
/pass currency event1 event_token 10 20
/pass currency event2 event_token 15 30
```

Here `season1` has a currency of its own, and the two event passes share `event_token`.
The price and the cap must each be at least 1, and the currency code is lower-case letters,
digits, and underscores. When MCEconomy is running, a currency it does not know is refused.

Every owned pass starts at level 0. The definition stores `currency`, `level_cost`, and
`max_level`; each owned pass stores its `level` (see [System Architecture](system.md)).

---

## 4. Reserved currencies

A pass never uses MCEconomy's four base coins or its top-up currency:

| Code | Why it is reserved |
|---|---|
| `coin`, `copper`, `silver`, `gold` | The server's own money; each is a separate currency with its own purpose. |
| `credit` | The top-up currency players buy. |

`/pass currency` refuses them, and a pass that holds one anyway is never charged: `/pass unlock`
answers that the pass needs a currency of its own. The list is `PassCurrencies.RESERVED` in
the API.

---

## 5. How a purchase works

1. MCPass reads the active pass and its definition, and checks that the pass has not ended, the currency, the price, the
   cap, and that MCEconomy knows the currency.
2. It **claims** the next level with a compare-and-set: the level moves only if it is still
   what was read. Only one purchase runs at a time for an account, so a second click while
   one is running buys and charges nothing.
3. It takes the price from the account's MCEconomy wallet, logged as `spend` with reference
   type `mcpass_level` and reference id `{passId}:{level}`.
4. If the payment fails, the level is set back. The player reads what the level costs when
   the wallet is short; any other cause is in the server log.
5. When the pass storage does not answer, nobody knows whether the level moved. MCPass takes
   no money, sets the level back, and tries that three times.
