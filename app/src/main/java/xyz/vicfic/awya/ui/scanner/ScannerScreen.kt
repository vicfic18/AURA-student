package xyz.vicfic.awya.ui.scanner

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import xyz.vicfic.awya.ble.BleScannerManager
import xyz.vicfic.awya.ble.ScannedDevice

@Composable
fun ScannerScreen(
    bleScannerManager: BleScannerManager
) {
    val context = LocalContext.current
    val scannedDevices by bleScannerManager.scannedDevices.collectAsState()
    val isScanning by bleScannerManager.isScanning.collectAsState()

    // Permissions
    val permissionsToRequest = mutableListOf<String>()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        permissionsToRequest.add(Manifest.permission.BLUETOOTH_SCAN)
        permissionsToRequest.add(Manifest.permission.BLUETOOTH_CONNECT)
    } else {
        permissionsToRequest.add(Manifest.permission.BLUETOOTH)
        permissionsToRequest.add(Manifest.permission.BLUETOOTH_ADMIN)
        permissionsToRequest.add(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        if (allGranted) {
            bleScannerManager.startScan()
        } else {
            Toast.makeText(context, "Permissions required for BLE scanning", Toast.LENGTH_SHORT).show()
        }
    }
    
    val enableBluetoothLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { /* Handle result if needed */ }

    // Find target device starting with "CSE"
    val targetDevice = scannedDevices.find { device ->
        device.scanRecord?.let { record ->
            // Filter non-printable characters before checking prefix
            String(record, Charsets.UTF_8).filter { it in ' '..'~' }.startsWith("CSE")
        } == true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF5F5F5)) // Light gray background
            .padding(16.dp)
    ) {
        Text(
            text = "BLE Scanner",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF333333),
            modifier = Modifier.padding(bottom = 16.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = {
                    if (isScanning) {
                        bleScannerManager.stopScan()
                    } else {
                        // Check permissions first
                        // Basic check, in production use state to track status
                        permissionLauncher.launch(permissionsToRequest.toTypedArray())
                        
                        // Also check if BT is enabled
                        val bluetoothManager = context.getSystemService(android.bluetooth.BluetoothManager::class.java)
                        val bluetoothAdapter = bluetoothManager?.adapter
                        if (bluetoothAdapter?.isEnabled == false) {
                             val enableBtIntent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
                             enableBluetoothLauncher.launch(enableBtIntent)
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isScanning) Color(0xFFE53935) else Color(0xFF43A047)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = if (isScanning) "Stop Scan" else "Start Scan")
            }
        }

        Spacer(modifier = Modifier.height(32.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            if (targetDevice != null) {
                // Show the text content
                val decodedText = String(targetDevice.scanRecord!!, Charsets.UTF_8).filter { it in ' '..'~' }
                Text(
                    text = decodedText,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    color = Color(0xFF00C853), // Green
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            } else if (isScanning) {
                // Show spinner while scanning and looking
                CircularProgressIndicator(
                    modifier = Modifier.size(64.dp),
                    strokeWidth = 6.dp,
                    color = Color(0xFF43A047)
                )
            } else {
                Text(
                    text = "Ready to scan for CSE devices",
                    color = Color.Gray,
                    fontSize = 16.sp
                )
            }
        }
    }
}
