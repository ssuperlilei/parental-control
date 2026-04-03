package com.parentalcontrol.data.model

import java.io.Serializable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * POST /api/browse-history/batch — flat JSON array element.
 */
data class BrowseHistoryItem(
    val url: String,
    val title: String,
    val packageName: String,
    val visitedAt: String
) : Serializable {

    companion object {
        private val DATE_FORMAT = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

        fun fromLocal(
            url: String,
            title: String,
            packageName: String,
            timestampMs: Long
        ): BrowseHistoryItem = BrowseHistoryItem(
            url = url,
            title = title,
            packageName = packageName,
            visitedAt = DATE_FORMAT.format(Date(timestampMs))
        )
    }
}
