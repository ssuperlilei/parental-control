package com.parentalcontrol.data.model

import java.io.Serializable

/**
 * Generic API response envelope returned by all backend endpoints.
 *
 * The backend uses HTTP status codes mirrored in [code]:
 *   200 / 201 → success
 *   4xx / 5xx → error
 *
 * [message] is optional on success responses; [data] may be null on error responses.
 */
data class ApiResponse<T>(
    val code: Int,
    val message: String? = null,
    val data: T? = null
) : Serializable {

    /** True when the server indicates success (HTTP 2xx range). */
    val isSuccess: Boolean get() = code in 200..299
}

/**
 * Result returned by batch-upload endpoints.
 * Field name matches backend: `{ "inserted": N }`.
 */
data class UploadResult(
    val inserted: Int
) : Serializable
