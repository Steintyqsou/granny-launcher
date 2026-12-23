package hu.steintyqsou.grannylauncher.guard

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import hu.steintyqsou.grannylauncher.core.AppWhitelist
import hu.steintyqsou.grannylauncher.core.HomeLayouts
import hu.steintyqsou.grannylauncher.core.HomeTile
import hu.steintyqsou.grannylauncher.data.LauncherPreferences

/**
 * A fehérlista az Android felől: telepített appok listája, indítás, és az
 * őrző értesítése mentés után.
 */
object AppAccess {

    data class InstalledApp(
        val packageName: String,
        val activityName: String,
        val label: String,
    )

    /**
     * A mentett kezdőlapból és a külön listából újraszámolja az őrző
     * engedélyezett halmazát. Mentés után és az őrző indulásakor hívandó —
     * enélkül egy frissen felvett app az első megnyitáskor visszadobódna.
     */
    fun reload(context: Context) {
        val prefs = LauncherPreferences(context)
        LockStatus.setUserAllowed(
            AppWhitelist.userAllowed(
                homeApps = HomeLayouts.appPackages(prefs.homeLayout) +
                    hu.steintyqsou.grannylauncher.core.RemoteBindings.appPackages(prefs.remoteBindings),
                extra = prefs.extraAllowedApps,
                ownPackage = context.packageName,
            )
        )
    }

    /** A felvehető appok: indítható, nem tiltott, nem másik kezdőképernyő. ABC-rendben. */
    fun installedApps(context: Context): List<InstalledApp> {
        val pm = context.packageManager
        val homes = pm.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0,
        ).map { it.activityInfo.packageName }.toSet()
        return pm.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0,
        )
            .filter {
                val pkg = it.activityInfo.packageName
                AppWhitelist.canAllow(pkg, context.packageName, isHomeApp = pkg in homes)
            }
            .map {
                InstalledApp(
                    packageName = it.activityInfo.packageName,
                    activityName = it.activityInfo.name,
                    label = it.loadLabel(pm).toString(),
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun icon(context: Context, packageName: String): Drawable? =
        runCatching { context.packageManager.getApplicationIcon(packageName) }.getOrNull()

    fun label(context: Context, packageName: String): String? = runCatching {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
    }.getOrNull()

    fun isInstalled(context: Context, packageName: String): Boolean = runCatching {
        context.packageManager.getPackageInfo(packageName, 0); true
    }.getOrDefault(false)

    /**
     * Az app indítása. Előbb a mentett Activity, ha az eltűnt (frissítés),
     * akkor a csomag saját indító Intentje. Igaz, ha sikerült.
     */
    fun launch(context: Context, tile: HomeTile): Boolean = launch(context, tile.packageName, tile.activityName)

    fun launch(context: Context, packageName: String, activityName: String): Boolean {
        val pm = context.packageManager
        val explicit = if (activityName.isNotBlank()) {
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setClassName(packageName, activityName)
                .takeIf { pm.resolveActivity(it, PackageManager.MATCH_DEFAULT_ONLY) != null || it.resolveActivity(pm) != null }
        } else {
            null
        }
        val intent = (explicit ?: pm.getLaunchIntentForPackage(packageName)) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return runCatching { context.startActivity(intent); true }.getOrDefault(false)
    }
}
