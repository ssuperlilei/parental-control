package com.parentalcontrol.data.model

import com.google.gson.annotations.SerializedName
import java.io.Serializable

/**
 * A single rule returned by GET /api/rules/:deviceId.
 *
 * Backend column names use snake_case; Gson maps them via @SerializedName.
 *
 * [ruleType] values: "app" | "keyword" | "domain" | "time"
 * [target]   – for "domain" rules: the blocked domain string
 *            – for "app" rules: the package name
 *            – for "time" rules: the blocked time window spec
 */
data class RuleItem(
    val id: Int,
    @SerializedName("device_id") val deviceId: Int,
    @SerializedName("rule_type") val ruleType: String,
    val target: String,
    @SerializedName("schedule_start") val scheduleStart: String?,
    @SerializedName("schedule_end") val scheduleEnd: String?,
    @SerializedName("is_active") val isActive: Boolean
) : Serializable

/**
 * Processed view of the rule set for future on-device enforcement.
 * Derived from [List<RuleItem>] in [UploadRepository.refreshBlockRules].
 */
data class ProcessedRules(
    val blockedDomains: List<String>,
    val blockedApps: List<String>,
    val appTimeLimits: List<AppTimeLimit>
) : Serializable

data class AppTimeLimit(
    val packageName: String,
    val dailyLimitMinutes: Int,
    val allowedHoursStart: Int,
    val allowedHoursEnd: Int
) : Serializable
