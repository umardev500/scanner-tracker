package com.umar.scannertracker.core.device

import android.content.Context
import android.os.Build
import android.provider.Settings

/**
 * Basic device details that the app may use when registering a device.
 * Android ID is scoped to the app signing key, Android user, and device.
 */
data class DeviceInfo(
    val androidId: String?,
    val manufacturer: String,
    val brand: String,
    val model: String,
    val device: String,
    val product: String,
    val androidVersion: String,
    val sdkInt: Int
)

object DeviceInfoProvider {
    /** Reads device details from Android. No runtime permission is required. */
    fun get(context: Context): DeviceInfo {
        val appContext = context.applicationContext

        return DeviceInfo(
            androidId = Settings.Secure.getString(
                appContext.contentResolver,
                Settings.Secure.ANDROID_ID
            ),
            manufacturer = Build.MANUFACTURER,
            brand = Build.BRAND,
            model = Build.MODEL,
            device = Build.DEVICE,
            product = Build.PRODUCT,
            androidVersion = Build.VERSION.RELEASE,
            sdkInt = Build.VERSION.SDK_INT
        )
    }
}
