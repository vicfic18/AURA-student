package xyz.vicfic.awya.network

import com.google.gson.annotations.SerializedName

data class AttendanceRequest(
    @SerializedName("code") val code: String,
    @SerializedName("device_uuid") val deviceUuid: String,
    @SerializedName("rssi") val rssi: Int
)
