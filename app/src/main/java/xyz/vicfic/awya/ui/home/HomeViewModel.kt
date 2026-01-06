package xyz.vicfic.awya.ui.home

import android.annotation.SuppressLint

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import xyz.vicfic.awya.ble.BleScannerManager

import android.util.Log
import androidx.annotation.MainThread
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import xyz.vicfic.awya.auth.LoginManager
import xyz.vicfic.awya.auth.NetworkClient
import xyz.vicfic.awya.ble.ScannedDevice
import xyz.vicfic.awya.network.AttendanceRequest
import xyz.vicfic.awya.network.AttendanceService
import xyz.vicfic.awya.util.DeviceUtils

enum class SubmissionStatus {
    IDLE,
    LOADING,
    SUCCESS,
    ERROR_WRONG_CLASS, // 403
    ERROR_INVALID_CODE, // 404
    ERROR_UNAUTHORIZED, // 401
    ERROR_NETWORK,
    ERROR_UNKNOWN
}

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    @SuppressLint("StaticFieldLeak") // Context is Application Context
    val bleScannerManager = BleScannerManager(application)
    
    private val attendanceService = NetworkClient.getClient().create(AttendanceService::class.java)
    private val loginManager = LoginManager(application)

    private val _submissionStatus = MutableStateFlow(SubmissionStatus.IDLE)
    val submissionStatus: StateFlow<SubmissionStatus> = _submissionStatus.asStateFlow()

    private var lastSubmittedCode: String? = null

    // Called when a valid device is found by the scanner UI logic
    fun processScanResult(device: ScannedDevice) {
        val record = device.scanRecord ?: return
        // Decode: same logic as in UI for consistency, or ideally moved to a common util
        val code = String(record, Charsets.UTF_8).filter { it in ' '..'~' }
        
        if (!code.startsWith("CSE")) return
        
        // Prevent duplicate submissions for the same session/code if needed
        if (code == lastSubmittedCode && _submissionStatus.value == SubmissionStatus.SUCCESS) {
             return
        }

        submitAttendance(code, device.rssi)
    }
    
    fun resetStatus() {
        _submissionStatus.value = SubmissionStatus.IDLE
        lastSubmittedCode = null
    }

    private fun submitAttendance(code: String, rssi: Int) {
        val token = loginManager.getToken()
        if (token == null) {
            _submissionStatus.value = SubmissionStatus.ERROR_UNAUTHORIZED
            return
        }

        val deviceUuid = DeviceUtils.getDeviceUuid(getApplication())
        val request = AttendanceRequest(code, deviceUuid, rssi)

        _submissionStatus.value = SubmissionStatus.LOADING
        
        // Stop scanning to prevent interference and multiple triggers
        bleScannerManager.stopScan()

        attendanceService.submitAttendance("Bearer $token", request).enqueue(object : Callback<Void> {
            override fun onResponse(call: Call<Void>, response: Response<Void>) {
                when (response.code()) {
                    200 -> {
                        _submissionStatus.value = SubmissionStatus.SUCCESS
                        lastSubmittedCode = code
                    }
                    403 -> _submissionStatus.value = SubmissionStatus.ERROR_WRONG_CLASS
                    404 -> _submissionStatus.value = SubmissionStatus.ERROR_INVALID_CODE
                    401 -> _submissionStatus.value = SubmissionStatus.ERROR_UNAUTHORIZED
                    else -> {
                        Log.e("HomeViewModel", "Submission failed: ${response.code()}")
                        _submissionStatus.value = SubmissionStatus.ERROR_UNKNOWN
                    }
                }
            }

            override fun onFailure(call: Call<Void>, t: Throwable) {
                Log.e("HomeViewModel", "Network error", t)
                _submissionStatus.value = SubmissionStatus.ERROR_NETWORK
            }
        })
    }
}