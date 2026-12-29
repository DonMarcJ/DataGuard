
package com.lavidacambius.dataguard

import android.net.VpnService
import android.content.Intent

class DataGuardVpnService : VpnService() {

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        // Traffic monitoring will be implemented here.
        // Do not activate the VPN until the traffic engine is ready.

        stopSelf()

        return START_NOT_STICKY
    }
}
