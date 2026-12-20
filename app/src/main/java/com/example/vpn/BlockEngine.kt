package com.example.vpn

import com.example.data.BlockCategory
import com.example.data.BlockDecision
import com.example.data.BlockRuleEntity
import com.example.data.LogAction
import com.example.data.ProtectionSettings
import com.example.data.RuleType
import java.util.concurrent.atomic.AtomicReference

class BlockEngine {

    private data class RuleSnapshot(
        val settings: ProtectionSettings = ProtectionSettings(),
        val customBlocks: Set<String> = emptySet(),
        val customAllows: Set<String> = emptySet(),
    )

    private val snapshotRef = AtomicReference(RuleSnapshot())

    fun updateRules(settings: ProtectionSettings, rules: List<BlockRuleEntity>) {
        val blocks = HashSet<String>()
        val allows = HashSet<String>()
        for (rule in rules) {
            if (!rule.enabled) continue
            val normalized = normalizeDomain(rule.domain)
            if (normalized.isEmpty()) continue
            when (rule.ruleType) {
                RuleType.BLOCK.name -> blocks.add(normalized)
                RuleType.ALLOW.name -> allows.add(normalized)
            }
        }
        snapshotRef.set(RuleSnapshot(settings = settings, customBlocks = blocks, customAllows = allows))
    }

    fun evaluate(rawDomain: String): BlockDecision {
        val domain = normalizeDomain(rawDomain)
        if (domain.isEmpty()) {
            return BlockDecision(LogAction.ALLOWED, BlockCategory.CUSTOM, "Empty domain")
        }

        val snap = snapshotRef.get()
        val settings = snap.settings

        // 1. User allowlist always wins
        if (matchesDomainSet(domain, snap.customAllows)) {
            return BlockDecision(LogAction.ALLOWED, BlockCategory.CUSTOM, "Allowlisted rule")
        }

        // 2. User custom blocklist (blocks domain + all subdomains)
        if (matchesDomainSet(domain, snap.customBlocks)) {
            return BlockDecision(LogAction.BLOCKED, BlockCategory.CUSTOM, "Custom block rule")
        }

        // 3. SafeSearch enforcement across browsers & embedded WebViews
        if (settings.enforceSafeSearch) {
            SAFE_SEARCH_TARGETS[domain]?.let { (safeIp, label) ->
                return BlockDecision(
                    action = LogAction.SAFESEARCH,
                    category = BlockCategory.ADULT,
                    reason = "SafeSearch ($label)",
                    safeSearchIp = safeIp,
                )
            }
        }

        val tld = domain.substringAfterLast('.', "")
        val labels = domain.split('.')

        // 4. Adult Websites category (TLDs, curated domains & strict token rules)
        if (settings.blockAdult) {
            if (ADULT_TLDS.contains(tld)) {
                return BlockDecision(LogAction.BLOCKED, BlockCategory.ADULT, "Restricted .$tld domain")
            }
            if (matchesDomainSet(domain, ADULT_DOMAINS)) {
                return BlockDecision(LogAction.BLOCKED, BlockCategory.ADULT, "Adult site filter")
            }
            if (labels.any { label -> ADULT_EXACT_TOKENS.contains(label) } && !ALLOWLISTED_TECH_HOSTS.contains(domain)) {
                return BlockDecision(LogAction.BLOCKED, BlockCategory.ADULT, "18+ keyword match")
            }
        }

        // 5. Live Cams & Chat category
        if (settings.blockLiveCams) {
            if (CAM_TLDS.contains(tld)) {
                return BlockDecision(LogAction.BLOCKED, BlockCategory.LIVE_CAMS, "Restricted .$tld cam domain")
            }
            if (matchesDomainSet(domain, LIVE_CAM_DOMAINS)) {
                return BlockDecision(LogAction.BLOCKED, BlockCategory.LIVE_CAMS, "Live cam filter")
            }
        }

        // 6. Explicit Media CDNs (catches in-app embeds & feeds)
        if (settings.blockExplicitCdn) {
            if (matchesDomainSet(domain, EXPLICIT_CDN_DOMAINS)) {
                return BlockDecision(LogAction.BLOCKED, BlockCategory.EXPLICIT_CDN, "Explicit CDN host")
            }
            if (domain.startsWith("nsfw.") || domain.contains(".nsfw.") || domain.startsWith("adult.")) {
                return BlockDecision(LogAction.BLOCKED, BlockCategory.EXPLICIT_CDN, "Explicit subdomain")
            }
        }

        // 7. Gambling & Betting category
        if (settings.blockGambling) {
            if (GAMBLING_TLDS.contains(tld) || matchesDomainSet(domain, GAMBLING_DOMAINS)) {
                return BlockDecision(LogAction.BLOCKED, BlockCategory.GAMBLING, "Gambling filter")
            }
        }

        return BlockDecision(LogAction.ALLOWED, BlockCategory.CUSTOM, "Passed local rules")
    }

    private fun matchesDomainSet(domain: String, set: Set<String>): Boolean {
        if (set.isEmpty()) return false
        if (set.contains(domain)) return true
        var index = domain.indexOf('.')
        while (index != -1 && index + 1 < domain.length) {
            val parent = domain.substring(index + 1)
            if (set.contains(parent)) return true
            index = domain.indexOf('.', index + 1)
        }
        return false
    }

    companion object {
        fun normalizeDomain(input: String): String {
            return input.trim()
                .lowercase()
                .removePrefix("https://")
                .removePrefix("http://")
                .substringBefore('/')
                .substringBefore('?')
                .substringBefore('#')
                .substringBefore(':')
                .removePrefix("*.")
                .trimEnd('.')
        }

        fun isValidDomain(input: String): Boolean {
            val d = normalizeDomain(input)
            if (d.length < 3 || d.length > 253 || !d.contains('.')) return false
            val regex = Regex("^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?)+$")
            return regex.matches(d)
        }

        private val ADULT_TLDS = setOf("xxx", "adult", "porn", "sex", "sexy", "nsfw", "erotica")
        private val CAM_TLDS = setOf("cam", "cams", "webcam", "dating", "escort")
        private val GAMBLING_TLDS = setOf("bet", "casino", "poker")

        private val ADULT_EXACT_TOKENS = setOf(
            "nsfw", "porn", "porno", "hentai", "xxx", "erotica", "onlyfans",
            "xvideos", "xnxx", "pornhub", "xhamster", "redtube", "youporn",
            "spankbang", "brazzers", "bangbros", "eporner", "tnaflix",
        )

        private val ALLOWLISTED_TECH_HOSTS = setOf(
            "safesearch.google.com",
            "forcesafesearch.google.com",
        )

        private val ADULT_DOMAINS = setOf(
            "pornhub.com", "xvideos.com", "xnxx.com", "xhamster.com", "redtube.com",
            "youporn.com", "tube8.com", "spankbang.com", "eporner.com", "txxx.com",
            "beeg.com", "motherless.com", "rule34.xxx", "nhentai.net", "e-hentai.org",
            "brazzers.com", "realitykings.com", "naughtyamerica.com", "bangbros.com",
            "fapello.com", "coomer.su", "kemono.su", "onlyfans.com", "fansly.com",
            "manyvids.com", "clips4sale.com", "adultfriendfinder.com", "literotica.com",
            "hqporner.com", "daftsex.com", "javhd.com", "missav.com", "supjav.com",
            "erome.com", "bunkr.cr", "simpcity.su", "scrolller.com",
        )

        private val LIVE_CAM_DOMAINS = setOf(
            "chaturbate.com", "stripchat.com", "bongacams.com", "cam4.com",
            "livejasmin.com", "camsoda.com", "myfreecams.com", "flirt4free.com",
            "imlive.com", "jerkmate.com", "camwhores.tv", "xlovecam.com",
            "dirtyroulette.com", "flingster.com",
        )

        private val EXPLICIT_CDN_DOMAINS = setOf(
            "phncdn.com", "xhcdn.com", "xv-cdn.com", "xvideos-cdn.com",
            "trafficjunky.net", "exoclick.com", "juicyads.com", "ero-advertising.com",
            "sb-cd.com", "adtng.com", "nsfw.reddit.com", "adult.reddit.com",
            "coomer.party", "redgifs.com", "v.redgifs.com", "thumbs.redgifs.com",
            "media.redgifs.com", "erome.net", "doppiocdn.com", "strpst.com",
            "mmcdn.com",
        )

        private val GAMBLING_DOMAINS = setOf(
            "bet365.com", "draftkings.com", "fanduel.com", "betmgm.com",
            "stake.com", "roobet.com", "bovada.lv", "pokerstars.com",
            "888casino.com", "betway.com", "1xbet.com", "williamhill.com",
            "unibet.com", "caesars.com",
        )

        // Official SafeSearch / Restricted Mode VIP endpoints
        private val SAFE_SEARCH_TARGETS = mapOf(
            "www.google.com" to ("216.239.38.120" to "Google"),
            "google.com" to ("216.239.38.120" to "Google"),
            "www.bing.com" to ("204.79.197.220" to "Bing"),
            "bing.com" to ("204.79.197.220" to "Bing"),
            "duckduckgo.com" to ("52.142.124.215" to "DuckDuckGo"),
            "www.duckduckgo.com" to ("52.142.124.215" to "DuckDuckGo"),
            "www.youtube.com" to ("216.239.38.119" to "YouTube"),
            "m.youtube.com" to ("216.239.38.119" to "YouTube"),
            "youtube.com" to ("216.239.38.119" to "YouTube"),
        )
    }
}
