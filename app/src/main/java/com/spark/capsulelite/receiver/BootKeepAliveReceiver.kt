package com.spark.capsulelite.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.spark.capsulelite.data.CapsuleStore
import com.spark.capsulelite.service.CapsuleKeepAliveService

class BootKeepAliveReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        CapsuleStore.init(context)
        if (CapsuleStore.prefs.value.keepAliveEnabled) {
            CapsuleKeepAliveService.start(context, CapsuleKeepAliveService.ACTION_SYNC_NOW)
        }
    }
}
