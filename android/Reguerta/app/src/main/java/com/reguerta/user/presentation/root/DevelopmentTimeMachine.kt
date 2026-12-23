package com.reguerta.user.presentation.root

import android.content.Context
import com.reguerta.user.BuildConfig

internal fun allowsTestClock(debug: Boolean, developSession: Boolean): Boolean = debug && developSession

object DevelopmentTimeMachine {
    private const val PrefsName = "reguerta_dev_time_machine"
    private const val OverrideNowMillisKey = "override_now_millis"
    private var appContext: Context? = null

    private var isDevelopSession: () -> Boolean = { false }

    val isEnabled: Boolean
        get() = allowsTestClock(BuildConfig.DEBUG, isDevelopSession())

    fun initialize(context: Context, isDevelopSession: () -> Boolean) {
        this.isDevelopSession = isDevelopSession
        if (appContext == null) {
            appContext = context.applicationContext
        }
    }

    fun overrideNowMillis(): Long? {
        if (!isEnabled) return null
        val context = appContext ?: return null
        val prefs = context.getSharedPreferences(PrefsName, Context.MODE_PRIVATE)
        return if (prefs.contains(OverrideNowMillisKey)) {
            prefs.getLong(OverrideNowMillisKey, System.currentTimeMillis())
        } else {
            null
        }
    }

    fun setOverrideNowMillis(value: Long?) {
        if (!isEnabled) return
        val context = appContext ?: return
        val prefs = context.getSharedPreferences(PrefsName, Context.MODE_PRIVATE)
        prefs.edit().apply {
            if (value == null) {
                remove(OverrideNowMillisKey)
            } else {
                putLong(OverrideNowMillisKey, value)
            }
        }.apply()
    }

    fun nowMillis(): Long = overrideNowMillis() ?: System.currentTimeMillis()
}
