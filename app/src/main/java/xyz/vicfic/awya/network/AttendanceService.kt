package xyz.vicfic.awya.network

import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import xyz.vicfic.awya.auth.AuthConstants

interface AttendanceService {
    @POST("api/v1/student/attendance/submit")
    fun submitAttendance(
        @Header("Authorization") token: String,
        @Body request: AttendanceRequest
    ): Call<Void>
}
