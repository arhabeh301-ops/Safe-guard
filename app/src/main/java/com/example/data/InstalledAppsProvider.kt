package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build

class InstalledAppsProvider(private val context: Context) {

    fun loadLaunchableApps(policyMap: Map<String, Boolean>): List<InstalledAppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }

        val browserPackages = detectBrowserPackages(pm)
        val ownPackage = context.packageName

        return resolveInfos
            .mapNotNull { it.activityInfo?.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName != ownPackage }
            .map { appInfo ->
                val pkg = appInfo.packageName
                val label = pm.getApplicationLabel(appInfo)?.toString()?.ifBlank { pkg } ?: pkg
                val category = classifyApp(pkg, label, browserPackages)
                InstalledAppInfo(
                    packageName = pkg,
                    appName = label,
                    category = category,
                    isProtected = policyMap[pkg] ?: true,
                )
            }
            .sortedWith(compareBy<InstalledAppInfo> { !isPriorityCategory(it.category) }.thenBy { it.appName.lowercase() })
    }

    fun getAppIcon(packageName: String): Drawable? {
        return runCatching { context.packageManager.getApplicationIcon(packageName) }.getOrNull()
    }

    private fun detectBrowserPackages(pm: PackageManager): Set<String> {
        val browseIntent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://example.com"))
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(browseIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(browseIntent, 0)
        }
        return resolved.mapNotNull { it.activityInfo?.packageName }.toSet()
    }

    private fun classifyApp(pkg: String, label: String, browsers: Set<String>): AppCategory {
        val p = pkg.lowercase()
        val l = label.lowercase()
        if (browsers.contains(pkg) || p.contains("browser") || p.contains("chrome") ||
            p.contains("firefox") || p.contains("brave") || p.contains("opera") ||
            p.contains("duckduckgo") || p.contains("emmx") || p.contains("samsung.android.app.sbrowser")
        ) {
            return AppCategory.BROWSER
        }
        if (p.contains("reddit") || p.contains("twitter") || p.contains("instagram") ||
            p.contains("facebook") || p.contains("snapchat") || p.contains("tiktok") ||
            p.contains("telegram") || p.contains("discord") || p.contains("whatsapp") ||
            p.contains("tumblr") || p.contains("threads") || l.contains("social")
        ) {
            return AppCategory.SOCIAL
        }
        if (p.contains("youtube") || p.contains("twitch") || p.contains("netflix") ||
            p.contains("vimeo") || p.contains("video") || p.contains("player") ||
            p.contains("vlc") || p.contains("dailymotion")
        ) {
            return AppCategory.VIDEO
        }
        return AppCategory.APP
    }

    private fun isPriorityCategory(category: AppCategory): Boolean {
        return category == AppCategory.BROWSER || category == AppCategory.SOCIAL || category == AppCategory.VIDEO
    }
}
