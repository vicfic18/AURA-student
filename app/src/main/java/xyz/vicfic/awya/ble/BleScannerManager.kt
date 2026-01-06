package xyz.vicfic.awya.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class ScannedDevice(
    val address: String,
    val name: String?,
    val rssi: Int,
    val scanRecord: ByteArray?,
    val timestamp: Long
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as ScannedDevice

        return address == other.address
    }

    override fun hashCode(): Int {
        return address.hashCode()
    }
}

class BleScannerManager(context: Context) {

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val adapter: BluetoothAdapter? = bluetoothManager.adapter
    private val scanner = adapter?.bluetoothLeScanner

    private val _scannedDevices = MutableStateFlow<List<ScannedDevice>>(emptyList())
    val scannedDevices: StateFlow<List<ScannedDevice>> = _scannedDevices.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val scanSettings = ScanSettings.Builder()
        .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
        .build()

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = ScannedDevice(
                address = result.device.address,
                name = result.device.name ?: "Unknown",
                rssi = result.rssi,
                scanRecord = result.scanRecord?.bytes,
                timestamp = System.currentTimeMillis()
            )
            
            _scannedDevices.update { currentDevices ->
                val associatedDevice = currentDevices.find { it.address == device.address }
                if (associatedDevice != null) {
                    currentDevices.map { if (it.address == device.address) device else it }
                } else {
                    currentDevices + device
                }
            }
        }

        override fun onScanFailed(errorCode: Int) {
            Log.e("BleScannerManager", "Scan failed with error code: $errorCode")
            _isScanning.value = false
        }
    }

    @SuppressLint("MissingPermission")
    fun startScan() {
        if (adapter == null || !adapter.isEnabled) {
            Log.e("BleScannerManager", "Bluetooth is not enabled")
            return
        }
        if (_isScanning.value) return

        _scannedDevices.value = emptyList() // Clear previous results
        scanner?.startScan(null, scanSettings, scanCallback)
        _isScanning.value = true
        Log.d("BleScannerManager", "Scan started")
        
        // Auto-stop scan after 30 seconds to save battery, user can restart
        Handler(Looper.getMainLooper()).postDelayed({
            stopScan()
        }, 30000)
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        if (!_isScanning.value) return
        scanner?.stopScan(scanCallback)
        _isScanning.value = false
        Log.d("BleScannerManager", "Scan stopped")
    }
}
