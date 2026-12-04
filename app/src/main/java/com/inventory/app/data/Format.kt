package com.inventory.app.data

import java.util.Locale

/** Format rupiah, contoh: Rp 15.000 */
fun rupiah(value: Long): String =
    "Rp " + String.format(Locale("id", "ID"), "%,d", value)
