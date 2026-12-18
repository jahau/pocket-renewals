# Privacy

Pocket Renewals is an offline app. It stores what you type on your phone and nowhere else.

## What the app stores

| Data | Where | Notes |
|---|---|---|
| Records: name, kind, price, currency, interval, renewal and end date, category, notes, reminder days, active flag | Room (SQLite) database in the app's private storage | Only what you enter. |
| Categories | Same database | |
| Theme, reminder time, last used currency, time of the last reminder check | Private SharedPreferences | |

Nothing is collected about you or your device. There are no identifiers, no usage statistics and
no logs sent anywhere.

## What the app never does

- **No network.** The app does not request the `INTERNET` permission, so Android does not let it
  open network connections. There are no ads, analytics, crash reporting, update checks or remote
  configuration, and no Google Play Services or Firebase libraries.
- **No accounts or bank access.** There is no registration and the app never asks for bank
  credentials, card numbers or online-banking access. Prices are numbers you type.
- **No storage access.** Backups are written and read through the system file picker (Storage
  Access Framework). The app only sees the one file you pick.
- **No exact alarms, contacts, calendar, location or other permissions.** See the permission table
  in the [README](../README.md#permissions).

## Android backup and device transfer

`android:allowBackup="false"`, `fullBackupContent` rules (Android 11 and older) and
`dataExtractionRules` (Android 12+) that exclude every domain. The app's data is therefore not
uploaded to a cloud backup and not copied by device-to-device transfer.

This is a deliberate trade-off: subscription data is personal financial information, and a
cloud backup would send it to a third party without an explicit decision by you. The cost is that
a new phone does not receive the data automatically; use the JSON backup instead.

## Exported backups

An exported backup contains all records, categories and the reminder time in **plain,
unencrypted JSON**. Anyone who can open the file can read it. The app shows a warning before every
export. Recommendations:

- Save backups to a location only you can access; avoid shared folders and messaging apps.
- Delete old backups you no longer need.
- If you store backups in a cloud drive, that provider can read them unless the drive is
  end-to-end encrypted.

Encrypted backups are a possible future addition.

## Notifications

Reminder notifications show the record's name, the renewal date and the price. They can appear on
the lock screen depending on your system settings; Android lets you hide sensitive notification
content on the lock screen per app or globally.

## Deleting data

Delete records in the app, or clear the app's storage in Android settings, or uninstall the app.
Exported backup files are not affected; delete them separately.
