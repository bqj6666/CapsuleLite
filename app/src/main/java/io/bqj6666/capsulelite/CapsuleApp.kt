package io.bqj6666.capsulelite

import android.app.Application
import io.bqj6666.capsulelite.data.CapsuleStore
import io.bqj6666.capsulelite.notify.CapsuleNotificationEngine

class CapsuleApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CapsuleStore.init(this)
        CapsuleNotificationEngine.ensureChannels(this)
    }
}
