package com.parentalcontrol.service

import android.view.accessibility.AccessibilityNodeInfo

/**
 * Reads the visible URL from browser windows via accessibility view IDs and fallbacks.
 * OEM / Chinese browsers use different resource IDs; we try several per package.
 */
object BrowserUrlCapture {

    private val HOST_LIKE = Regex(
        "^[a-zA-Z0-9][a-zA-Z0-9.-]*\\.[a-zA-Z]{2,63}(/.*)?$"
    )

    fun isBrowserPackage(packageName: String): Boolean {
        if (KNOWN_BROWSER_PREFIXES.any { packageName.startsWith(it) }) return true
        if (KNOWN_BROWSER_EXACT.contains(packageName)) return true
        // Heuristic: many OEM / third-party browsers use ".browser" in package name
        if (packageName.contains(".browser") &&
            !packageName.contains("filebrowser") &&
            !packageName.contains("cloud.browser")
        ) {
            return true
        }
        return false
    }

    private val KNOWN_BROWSER_PREFIXES = listOf(
        "com.android.chrome",
        "com.chrome.",
        "org.chromium.chrome",
        "com.microsoft.emmx",
        "org.mozilla.firefox",
        "com.sec.android.app.browser",
        "com.opera.browser",
        "com.brave.browser",
        "com.baidu.browser",
        "com.tencent.mtt",
        "com.UCMobile",
        "com.ucmobile",
        "com.quark.browser",
        "mark.via",
        "com.huawei.browser",
        "com.heytap.browser",
        "com.coloros.browser",
        "com.android.browser",
        "com.mi.globalbrowser",
        "com.miui.globalbrowser",
        "com.baidu.searchbox",
    )

    private val KNOWN_BROWSER_EXACT = setOf(
        "com.microsoft.emmx",
        "com.sec.android.app.browser",
        "com.opera.browser",
    )

    fun extractUrl(root: AccessibilityNodeInfo, packageName: String): String? {
        for (viewId in urlBarViewIdCandidates(packageName)) {
            val nodes = root.findAccessibilityNodeInfosByViewId(viewId)
            if (nodes != null) {
                for (node in nodes) {
                    try {
                        val fromNode = textFromNode(node)
                        val normalized = normalizeCandidate(fromNode)
                        if (normalized != null) return normalized
                    } finally {
                        node.recycle()
                    }
                }
            }
        }
        return dfsFindUrl(root, maxDepth = 18, depth = 0)
    }

    private fun textFromNode(node: AccessibilityNodeInfo): String {
        val t = node.text?.toString()?.trim().orEmpty()
        if (t.isNotEmpty()) return t
        return node.contentDescription?.toString()?.trim().orEmpty()
    }

    private fun urlBarViewIdCandidates(packageName: String): List<String> {
        val ids = mutableListOf<String>()
        fun add(id: String) {
            if (!ids.contains(id)) ids.add(id)
        }

        when {
            packageName.startsWith("com.android.chrome") ||
                packageName.startsWith("com.chrome.") ||
                packageName.startsWith("org.chromium.chrome") ||
                packageName.startsWith("com.brave.browser") -> {
                add("$packageName:id/url_bar")
                add("$packageName:id/location_bar")
            }
            packageName == "com.microsoft.emmx" -> {
                add("com.microsoft.emmx:id/url_bar")
            }
            packageName.startsWith("org.mozilla.firefox") -> {
                add("$packageName:id/mozac_browser_toolbar_url_view")
                add("$packageName:id/url_bar")
            }
            packageName == "com.sec.android.app.browser" -> {
                add("com.sec.android.app.browser:id/location_bar_edit_text")
            }
            packageName == "com.opera.browser" -> {
                add("com.opera.browser:id/url_field")
            }
            packageName.startsWith("com.baidu.browser") -> {
                add("$packageName:id/address_bar")
                add("$packageName:id/url")
                add("$packageName:id/url_bar")
            }
            packageName == "com.baidu.searchbox" -> {
                add("com.baidu.searchbox:id/url")
                add("com.baidu.searchbox:id/address")
                add("com.baidu.searchbox:id/search_box")
                add("com.baidu.searchbox:id/title_bar_url")
            }
            packageName.startsWith("com.tencent.mtt") -> {
                add("$packageName:id/url_bar")
                add("$packageName:id/addressbar")
            }
            packageName.startsWith("com.UCMobile") || packageName.startsWith("com.ucmobile") -> {
                add("$packageName:id/url_bar")
                add("$packageName:id/address_bar")
            }
            packageName.startsWith("com.huawei.browser") -> {
                add("$packageName:id/urlbar")
                add("$packageName:id/url_bar")
            }
            packageName.startsWith("com.heytap.browser") ||
                packageName.startsWith("com.coloros.browser") -> {
                add("$packageName:id/url_bar")
                add("$packageName:id/address_bar")
            }
            packageName.startsWith("com.mi.globalbrowser") ||
                packageName.startsWith("com.miui.globalbrowser") -> {
                add("$packageName:id/url_bar")
            }
            packageName == "com.android.browser" -> {
                add("com.android.browser:id/url")
                add("com.android.browser:id/url_bar")
            }
            packageName == "mark.via" -> {
                add("mark.via:id/url")
                add("mark.via:id/address")
            }
            packageName.startsWith("com.quark.browser") -> {
                add("$packageName:id/url_bar")
            }
        }

        add("$packageName:id/url_bar")
        add("$packageName:id/url_edit_text")
        add("$packageName:id/address_bar")
        add("$packageName:id/location_bar")

        return ids
    }

    private fun normalizeCandidate(raw: String): String? {
        if (raw.isBlank() || raw.contains(' ')) return null
        if (raw.startsWith("http://", ignoreCase = true) ||
            raw.startsWith("https://", ignoreCase = true)
        ) {
            return raw
        }
        if (looksLikeDomainOrPath(raw)) {
            return "https://$raw"
        }
        return null
    }

    private fun looksLikeDomainOrPath(text: String): Boolean =
        text.contains('.') && HOST_LIKE.matches(text)

    private fun dfsFindUrl(node: AccessibilityNodeInfo?, maxDepth: Int, depth: Int): String? {
        if (node == null || depth > maxDepth) return null
        val raw = textFromNode(node)
        if (raw.isNotEmpty()) {
            normalizeCandidate(raw)?.let { return it }
            if (raw.startsWith("http", ignoreCase = true) && raw.contains("://") && !raw.contains(' ')) {
                return raw
            }
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            try {
                val found = dfsFindUrl(child, maxDepth, depth + 1)
                if (found != null) return found
            } finally {
                child.recycle()
            }
        }
        return null
    }
}
