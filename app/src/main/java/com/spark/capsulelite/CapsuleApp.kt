package com.spark.capsulelite

import android.app.Application
import com.spark.capsulelite.data.CapsuleStore
import com.spark.capsulelite.notify.CapsuleNotificationEngine

class CapsuleApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CapsuleStore.init(this)
        CapsuleNotificationEngine.ensureChannels(this)
    }
}
