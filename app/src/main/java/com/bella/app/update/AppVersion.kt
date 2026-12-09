package com.bella.app.update

import android.content.Context

object AppVersion {

    @Suppress("DEPRECATION")
    fun name(context: Context): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0"
    } catch (_: Exception) {
        "0"
    }
}
