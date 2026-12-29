package com.granulyx.fm.ui

import android.util.LruCache
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Presentation strings only; timestamps and scientific records remain unchanged. */
internal object ReportDates {
    private val cache = LruCache<String,String>(128)
    @Synchronized fun format(timestamp: Long): String {
        val locale = Locale.getDefault()
        val zone = TimeZone.getDefault()
        val key = "$timestamp:${locale.toLanguageTag()}:${zone.id}"
        return cache.get(key) ?: DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT,locale)
            .apply { timeZone = zone }.format(Date(timestamp)).also { cache.put(key,it) }
    }
}
