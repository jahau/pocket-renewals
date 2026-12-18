# Renewal dates, money and time zones

The rules live in the `core` module (`io.github.jahau.pocketrenewals.core`), which has no Android
dependency and is covered by plain JVM unit tests.

## Renewal dates

A record has a **renewal date** (the anchor), an **interval** (`count` × `DAYS`, `WEEKS`, `MONTHS`
or `YEARS`; monthly is 1 month, yearly 1 year, anything else is custom, `count` 1–1000) and an
optional **end date** (no renewals after it).

The *n*-th renewal is always computed from the anchor: `anchor + n × interval`. It is never
computed from the previous renewal. `java.time.LocalDate.plusMonths`/`plusYears` clamp to the last
valid day of the target month, so:

| Anchor | Interval | Renewals |
|---|---|---|
| 2026-01-31 | monthly | 01-31, 02-28, 03-31, 04-30, 05-31, … |
| 2028-01-31 | monthly | 01-31, 02-29, 03-31, … (leap year) |
| 2026-08-31 | every 3 months | 08-31, 11-30, 2027-02-28, 2027-05-31 |
| 2028-02-29 | yearly | 2028-02-29, 2029-02-28, 2030-02-28, 2031-02-28, 2032-02-29 |
| 2096-02-29 | yearly | …, 2100-02-28 (2100 is not a leap year) |
| 2026-12-28 | every 2 weeks | 12-28, 2027-01-11, 2027-01-25 (same weekday) |

The next renewal on or after a date is found by estimating the index arithmetically and stepping
at most a couple of times, so it is constant time even for anchors decades in the past. A
brute-force test compares it with the full series for many anchors and intervals. Listing renewals
in a range is capped at 10 000 entries.

Paused records have no renewals. Dates are limited to 1900-01-01 … 2199-12-31.

## Dates, times and time zones

Renewal dates are calendar dates without a time or a zone (`LocalDate`, stored as ISO-8601 text).
A renewal "on the 31st" stays on the 31st when you travel or the clocks change. "Today" is the
current date in the device's time zone.

Only reminders become instants: `renewal date − days before`, at the reminder time of day, in the
device's current zone (`LocalDate.atTime(time).atZone(zone)`):

- In a daylight-saving **gap** (for example 03:30 on the last Sunday of March in Helsinki) the
  reminder moves forward by the length of the gap (04:30).
- In an **overlap** (03:30 on the last Sunday of October) the earlier of the two instants is used.
- After a **time-zone change** the next reminder is planned again (the app listens for
  `TIMEZONE_CHANGED` and `TIME_SET`), so it follows the new local time; renewal dates do not move.

## Money

Amounts are `Long` **minor units** (cents, öre, yen) together with an ISO 4217 currency code. The
number of minor-unit digits comes from a table in `CurrencyCode` (0 for JPY, ISK, KRW and others,
3 for BHD, KWD, …, 4 for CLF, 2 otherwise), not from platform locale data, so a stored amount never
changes meaning because a phone ships different currency data. Codes without a minor unit (gold,
SDR, testing codes) are rejected.

- **Input** accepts `12,99` and `12.99`, spaces as thousands separators (`1 200,50`) and both
  `1.200,50` and `1,200.50`. More decimals than the currency allows is an error; input is never
  rounded.
- **Sums** use exact integer arithmetic with overflow checks and are only ever taken per currency.
  There is no conversion between currencies anywhere in the app.
- **Average per month** normalises each price to a month (yearly ÷ 12, weekly and daily with an
  average Gregorian year of 365.2425 days) with `BigDecimal`, adds the exact values per currency
  and rounds once, half-even, to the currency's minor unit.
- **Display** uses the device locale (`12,99 €` in Finnish, `€12.99` in English) with exactly the
  currency's number of decimals.
