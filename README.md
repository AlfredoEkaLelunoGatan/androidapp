# Inventory System (Android)

Native Android port (Kotlin + Jetpack Compose) of the desktop Tkinter inventory app.

- Same SQLite schema (`stok`, `t_jual`) and same business rules:
  - Adding a sale reduces stock; rejected if stock is insufficient.
  - Editing a sale recalculates the stock difference (including when the item is changed).
  - Deleting a sale returns the stock.
  - Items with sales history cannot be deleted.
  - Every write runs in a transaction (all-or-nothing).
- Screens: Barang (CRUD + search), Penjualan (CRUD + search + live stock), Laporan (preview + PDF export).
- PDF reports (A4, paginated, zebra rows, totals, signature block) are generated with Android's built-in
  `PdfDocument` and saved wherever you choose via the system file picker (no storage permission needed).
- Database file: private app storage (`inventory.db`). No internet or permissions required.

## Build

1. Install Android Studio (Koala / 2024.1 or newer).
2. File > Open > select this folder, wait for Gradle sync (first sync downloads Gradle 8.9 and dependencies).
3. Run on a device/emulator (Android 8.0 / API 26+), or Build > Build APK(s).
   Command line (after Studio generated the wrapper, or with a local Gradle 8.9): `./gradlew assembleDebug`
   -> `app/build/outputs/apk/debug/app-debug.apk`
