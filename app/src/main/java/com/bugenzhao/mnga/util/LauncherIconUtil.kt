package com.bugenzhao.mnga.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration

/**
 * Single source of truth for the launcher-icon aliases declared in the
 * manifest (`.Launcher` / `.LauncherNight` / `.LauncherNGA`); exactly one
 * is enabled at a time.
 *
 * The classic NGA icon is a manual choice (Settings -> Use NGA Classic
 * Icon) and always wins. Otherwise the default moon-and-waves icon follows
 * the system day/night mode, unless the follow switch (v1.8.11, default
 * on) is off — then the day alias stays pinned. The night alias carries its own unqualified
 * resources on purpose: a launcher resolves an alias's icon itself and
 * never sees the app's `-night` configuration, so resource qualifiers
 * cannot do this job — only enabling the other alias can.
 *
 * Called on app startup, on configuration changes (day/night flips while
 * the process is alive), and when the icon setting changes. Every write
 * uses [PackageManager.DONT_KILL_APP] and is skipped when the alias is
 * already in the desired state, so the home-screen icon never flickers
 * or briefly disappears.
 */
object LauncherIconUtil {

    fun apply(
        context: Context,
        useClassicIcon: Boolean,
        followSystemDayNight: Boolean = true,
    ) {
        val pm = context.packageManager
        val pkg = context.packageName
        val night = followSystemDayNight &&
            (context.resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES)
        // (alias class suffix, manifest-default enabled, desired enabled)
        val plan = listOf(
            Triple(".Launcher", true, !useClassicIcon && !night),
            Triple(".LauncherNight", false, !useClassicIcon && night),
            Triple(".LauncherNGA", false, useClassicIcon),
        )
        // Enable the incoming alias before disabling the outgoing ones, so
        // there is never a moment with no launcher entry at all.
        for ((suffix, manifestDefault, desired) in plan.sortedByDescending { it.third }) {
            val component = ComponentName(pkg, pkg + suffix)
            val current = when (pm.getComponentEnabledSetting(component)) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED,
                -> false

                else -> manifestDefault // COMPONENT_ENABLED_STATE_DEFAULT
            }
            if (current != desired) {
                pm.setComponentEnabledSetting(
                    component,
                    if (desired) {
                        PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                    } else {
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                    },
                    PackageManager.DONT_KILL_APP,
                )
            }
        }
    }
}
