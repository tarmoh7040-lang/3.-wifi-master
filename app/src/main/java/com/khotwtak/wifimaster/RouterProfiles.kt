package com.khotwtak.wifimaster

/**
 * Vendor/model catalog. A profile identifies a family; it does not imply that
 * every firmware exposes the same authentication or management API.
 */
data class RouterProfile(
    val id: String,
    val displayName: String,
    val vendor: String,
    val fingerprints: List<String>,
    val loginMode: LoginMode,
    val capabilities: Set<RouterCapability> = emptySet()
)

enum class LoginMode {
    HUAWEI_HG531_SHA256_BASE64,
    WEB_FORM_UNVERIFIED,
    JAVASCRIPT_OR_FIRMWARE_SPECIFIC
}

enum class RouterCapability {
    LOCAL_REACHABILITY,
    DEVICE_INFORMATION,
    WIFI_SETTINGS,
    CONNECTED_CLIENTS,
    ACCESS_CONTROL,
    REBOOT
}

object RouterProfiles {
    val all = listOf(
        RouterProfile("zte-h168n-v35-orange", "ZTE ZXHN H168N V3.5 (Orange)", "ZTE",
            listOf("h168n v3.5", "v3.5.0_eg0_t8"),
            LoginMode.JAVASCRIPT_OR_FIRMWARE_SPECIFIC,
            setOf(RouterCapability.LOCAL_REACHABILITY, RouterCapability.DEVICE_INFORMATION)),
        RouterProfile("zte-h168n", "ZTE ZXHN H168N", "ZTE",
            listOf("zxhn h168n", "h168n"), LoginMode.WEB_FORM_UNVERIFIED),
        RouterProfile("zte-h188a", "ZTE ZXHN H188A", "ZTE",
            listOf("zxhn h188a", "h188a"), LoginMode.WEB_FORM_UNVERIFIED),
        RouterProfile("zte-other", "ZTE (يلزم تأكيد الموديل)", "ZTE",
            listOf("zte", "zxhn"), LoginMode.JAVASCRIPT_OR_FIRMWARE_SPECIFIC),
        RouterProfile("huawei-hg531", "Huawei HG531 V1", "Huawei",
            listOf("hg531"), LoginMode.HUAWEI_HG531_SHA256_BASE64),
        RouterProfile("huawei-other", "Huawei (يلزم تأكيد الموديل)", "Huawei",
            listOf("huawei"), LoginMode.JAVASCRIPT_OR_FIRMWARE_SPECIFIC),
        RouterProfile("tp-link", "TP-Link (يلزم تأكيد الموديل)", "TP-Link",
            listOf("tp-link", "tplink"), LoginMode.JAVASCRIPT_OR_FIRMWARE_SPECIFIC),
        RouterProfile("d-link", "D-Link (يلزم تأكيد الموديل)", "D-Link",
            listOf("d-link", "dlink"), LoginMode.JAVASCRIPT_OR_FIRMWARE_SPECIFIC),
        RouterProfile("nokia", "Nokia (يلزم تأكيد الموديل)", "Nokia",
            listOf("nokia"), LoginMode.JAVASCRIPT_OR_FIRMWARE_SPECIFIC),
        RouterProfile("fiberhome", "FiberHome (يلزم تأكيد الموديل)", "FiberHome",
            listOf("fiberhome"), LoginMode.JAVASCRIPT_OR_FIRMWARE_SPECIFIC),
        RouterProfile("zyxel", "Zyxel (يلزم تأكيد الموديل)", "Zyxel",
            listOf("zyxel"), LoginMode.JAVASCRIPT_OR_FIRMWARE_SPECIFIC),
        RouterProfile("sercomm", "Sercomm (يلزم تأكيد الموديل)", "Sercomm",
            listOf("sercomm"), LoginMode.JAVASCRIPT_OR_FIRMWARE_SPECIFIC),
        RouterProfile("arcadyan", "Arcadyan (يلزم تأكيد الموديل)", "Arcadyan",
            listOf("arcadyan"), LoginMode.JAVASCRIPT_OR_FIRMWARE_SPECIFIC),
        RouterProfile("asus", "ASUS (يلزم تأكيد الموديل)", "ASUS",
            listOf("asus"), LoginMode.JAVASCRIPT_OR_FIRMWARE_SPECIFIC),
        RouterProfile("tenda", "Tenda (يلزم تأكيد الموديل)", "Tenda",
            listOf("tenda"), LoginMode.JAVASCRIPT_OR_FIRMWARE_SPECIFIC),
        RouterProfile("mercusys", "Mercusys (يلزم تأكيد الموديل)", "Mercusys",
            listOf("mercusys"), LoginMode.JAVASCRIPT_OR_FIRMWARE_SPECIFIC),
        RouterProfile("netis", "Netis (يلزم تأكيد الموديل)", "Netis",
            listOf("netis"), LoginMode.JAVASCRIPT_OR_FIRMWARE_SPECIFIC)
    )

    fun detect(fingerprint: String): RouterProfile? {
        val value = fingerprint.lowercase()

        // Exact model identifiers always take priority over generic vendor names.
        val exact = listOf(
            all.first { it.id == "zte-h168n-v35-orange" },
            all.first { it.id == "zte-h168n" },
            all.first { it.id == "zte-h188a" },
            all.first { it.id == "huawei-hg531" }
        ).firstOrNull { profile ->
            profile.fingerprints.any { marker ->
                marker.length >= 5 && value.contains(marker)
            }
        }
        if (exact != null) return exact

        // Generic vendor detection must not choose the first matching list item.
        // If the same page/resources contain conflicting vendor names, return null.
        val vendorProfiles = all.filter { profile ->
            profile.fingerprints.any { marker ->
                marker.length >= 4 && value.contains(marker)
            }
        }
        val vendors = vendorProfiles.map { it.vendor }.distinct()
        if (vendors.size != 1) return null
        return vendorProfiles.firstOrNull()
    }
}
