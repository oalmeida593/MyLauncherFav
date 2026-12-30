package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.SleepMediaManager

class SleepMediaReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val appContext = context.applicationContext
        val config = SleepMediaManager.load(appContext)
        when (action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> {
                if (config.enabled) {
                    SleepMediaManager.scheduleNext(appContext, config)
                }
            }
            SleepMediaManager.ACTION_SLEEP_MEDIA_TRIGGER -> {
                if (config.enabled) {
                    // Always schedule the next day's alarm first
                    SleepMediaManager.scheduleNext(appContext, config)
                    SleepMediaManager.executeSleepAction(appContext, config, isTest = false)
                }
            }
        }
    }
}
