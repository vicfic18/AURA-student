package xyz.vicfic.awya.util

import android.content.Context
import android.provider.Settings
import java.util.UUID

object DeviceUtils {
    fun getDeviceUuid(context: Context): String {
        return Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) 
            ?: UUID.randomUUID().toString() // Fallback if ANDROID_ID is null (rare)
    }
}
