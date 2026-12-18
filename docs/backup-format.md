# Backup format

**Settings → Backup → Export backup** writes one UTF-8 JSON file to a location you pick in the
system file picker (Storage Access Framework; the app needs no storage permission and cannot see
other files). **Restore backup** reads such a file, validates all of it, shows how many records it
contains and, after you confirm, replaces all records and categories in one database transaction.
If anything is wrong with the file, nothing is changed.

> The file contains personal financial information in plain text. The app shows this warning
> before every export. Keep backups where only you can read them.

## Version 1

```json
{
    "format": "pocket-renewals-backup",
    "schemaVersion": 1,
    "exportedAt": "2026-12-18T10:15:30Z",
    "appVersion": "0.1.0",
    "categories": [
        { "id": 1, "name": "Streaming" }
    ],
    "subscriptions": [
        {
            "id": 1,
            "name": "Video service",
            "kind": "SUBSCRIPTION",
            "amount": "12.99",
            "currency": "EUR",
            "intervalCount": 1,
            "intervalUnit": "MONTHS",
            "firstRenewal": "2026-01-31",
            "endDate": null,
            "categoryId": 1,
            "notes": "Family plan",
            "reminderDaysBefore": 3,
            "active": true
        }
    ],
    "settings": {
        "reminderTime": "08:30"
    }
}
```

| Field | Rules |
|---|---|
| `format` | Always `pocket-renewals-backup`. |
| `schemaVersion` | Integer. This app reads version 1 and refuses newer versions ("made by a newer version of the app"). |
| `exportedAt`, `appVersion` | Informational. |
| `categories[].id` | Positive, unique. |
| `categories[].name` | 1–50 characters. |
| `subscriptions[].id` | Positive, unique. Restored as is. |
| `name` | 1–100 characters. |
| `kind` | `SUBSCRIPTION` or `MEMBERSHIP`. |
| `amount` | Plain decimal string (`"12.99"`, `"4800"`), no sign, no exponent, at most the currency's number of decimals. Written as a string so that no JSON parser turns it into a binary floating-point number. |
| `currency` | Upper-case ISO 4217 code with a minor unit (`EUR`, `USD`, `JPY`, …). |
| `intervalCount`, `intervalUnit` | 1–1000; `DAYS`, `WEEKS`, `MONTHS` or `YEARS`. |
| `firstRenewal`, `endDate` | ISO-8601 dates between 1900-01-01 and 2199-12-31; `endDate` may be `null` and must not be before `firstRenewal`. |
| `categoryId` | `null` or the id of a category in the same file. |
| `notes` | Up to 1000 characters. |
| `reminderDaysBefore` | `null` (no reminder) or 0–60. |
| `active` | `false` for paused records. |
| `settings.reminderTime` | `HH:MM`, optional. Theme and other device preferences are not included. |

Limits: at most 5 000 000 characters (20 MB), 10 000 records and 1 000 categories. A UTF-8 byte
order mark is accepted; other encodings are not.

## Compatibility

Unknown fields are rejected rather than ignored. A future version that adds fields will raise
`schemaVersion`; older apps then refuse the file with a clear message instead of silently dropping
data, and newer apps keep reading version 1 files. The exact output is pinned by a golden file
test (`core/src/test/resources/backup-v1.json`).
