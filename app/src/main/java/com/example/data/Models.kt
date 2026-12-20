package com.example.data

enum class RuleType {
    BLOCK,
    ALLOW,
}

enum class BlockCategory(
    val title: String,
    val subtitle: String,
    val shortLabel: String,
) {
    ADULT(
        title = "Adult Websites",
        subtitle = "Blocks 18+ domains, explicit TLDs & adult directories",
        shortLabel = "18+ Sites",
    ),
    LIVE_CAMS(
        title = "Live Cams & Chat",
        subtitle = "Stops webcam streams, escort & adult chat platforms",
        shortLabel = "Cams",
    ),
    EXPLICIT_CDN(
        title = "Explicit Media CDNs",
        subtitle = "Blocks in-app video & image hosts inside browsers & feeds",
        shortLabel = "Media CDN",
    ),
    GAMBLING(
        title = "Gambling & Betting",
        subtitle = "Filters high-risk casino, sportsbook & adult wagering sites",
        shortLabel = "Gambling",
    ),
    CUSTOM(
        title = "Custom Rule",
        subtitle = "User-defined domain and subdomain filter",
        shortLabel = "Custom",
    ),
}

enum class UpstreamDns(
    val id: String,
    val label: String,
    val primaryIp: String,
    val secondaryIp: String,
    val description: String,
) {
    CLEAN_BROWSING(
        id = "cleanbrowsing",
        label = "CleanBrowsing Adult",
        primaryIp = "185.228.168.168",
        secondaryIp = "185.228.169.168",
        description = "Dedicated adult filter covering millions of 18+ domains & SafeSearch",
    ),
    CLOUDFLARE_FAMILY(
        id = "cloudflare_family",
        label = "Cloudflare Family",
        primaryIp = "1.1.1.3",
        secondaryIp = "1.0.0.3",
        description = "Ultra-fast global DNS blocking adult content and malware",
    ),
    ADGUARD_FAMILY(
        id = "adguard_family",
        label = "AdGuard Family",
        primaryIp = "94.140.14.15",
        secondaryIp = "94.140.15.16",
        description = "Blocks adult websites, trackers, ads & enforces SafeSearch",
    ),
    LOCAL_ONLY(
        id = "local_only",
        label = "Local Rules Only",
        primaryIp = "1.1.1.1",
        secondaryIp = "1.0.0.1",
        description = "Applies only on-device SafeGuard categories & custom rules",
    );

    companion object {
        fun fromId(id: String): UpstreamDns = entries.firstOrNull { it.id == id } ?: CLEAN_BROWSING
    }
}

enum class LogAction(val label: String) {
    BLOCKED("BLOCKED"),
    SAFESEARCH("SAFE"),
    ALLOWED("ALLOWED"),
}

enum class VpnStatus {
    STOPPED,
    CONNECTING,
    RUNNING,
    ERROR,
}

enum class AppCategory(val label: String) {
    BROWSER("BROWSER"),
    SOCIAL("SOCIAL"),
    VIDEO("VIDEO"),
    APP("APP"),
}

data class VpnRuntimeState(
    val status: VpnStatus = VpnStatus.STOPPED,
    val startedAtMillis: Long = 0L,
    val sessionBlockedCount: Int = 0,
    val sessionQueriesCount: Int = 0,
    val lastLatencyMs: Int = 0,
    val errorMessage: String? = null,
)

data class ProtectionSettings(
    val blockAdult: Boolean = true,
    val blockLiveCams: Boolean = true,
    val blockExplicitCdn: Boolean = true,
    val blockGambling: Boolean = false,
    val enforceSafeSearch: Boolean = true,
    val interceptHardcodedDns: Boolean = true,
    val upstreamDns: UpstreamDns = UpstreamDns.CLEAN_BROWSING,
    val pinEnabled: Boolean = false,
)

data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val category: AppCategory,
    val isProtected: Boolean,
)

data class BlockDecision(
    val action: LogAction,
    val category: BlockCategory,
    val reason: String,
    val safeSearchIp: String? = null,
)
