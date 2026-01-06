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

import xyz.vicfic.awya.ui.home.HomeViewModel
import xyz.vicfic.awya.ui.home.SubmissionStatus

@Composable
fun ScannerScreen(
    bleScannerManager: BleScannerManager, // Keep for compatibility if used elsewhere, but we prefer viewModel
    viewModel: HomeViewModel? = null // Optional for now to avoid breaking preview/call sites immediately
) {
    val realScannerManager = viewModel?.bleScannerManager ?: bleScannerManager // Fallback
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

    val submissionStatus = viewModel?.submissionStatus?.collectAsState()?.value ?: SubmissionStatus.IDLE

    // Find target device starting with "CSE"
    val targetDevice = scannedDevices.find { device ->
        device.scanRecord?.let { record ->
            // Filter non-printable characters before checking prefix
            String(record, Charsets.UTF_8).filter { it in ' '..'~' }.startsWith("CSE")
        } == true
    }
    
    // Auto-trigger submission if device found and idle
    LaunchedEffect(targetDevice, submissionStatus) {
        if (targetDevice != null && submissionStatus == SubmissionStatus.IDLE && isScanning) {
            viewModel?.processScanResult(targetDevice)
        }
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
    
    // Status Feedback
    when (submissionStatus) {
        SubmissionStatus.LOADING -> {
            AlertDialog(
                onDismissRequest = { },
                title = { Text("Submitting...") },
                text = { 
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(16.dp))
                        Text("Marking attendance")
                    }
                },
                confirmButton = {}
            )
        }
        SubmissionStatus.SUCCESS -> {
            AlertDialog(
                onDismissRequest = { viewModel?.resetStatus() },
                title = { Text("Success") },
                text = { Text("Attendance marked successfully!", color = Color(0xFF43A047)) },
                confirmButton = {
                    TextButton(onClick = { viewModel?.resetStatus() }) {
                        Text("OK")
                    }
                }
            )
        }
        SubmissionStatus.ERROR_WRONG_CLASS -> {
            AlertDialog(
                onDismissRequest = { viewModel?.resetStatus() },
                title = { Text("Wrong Class") },
                text = { Text("You are in the wrong class.", color = Color.Red) },
                confirmButton = { TextButton(onClick = { viewModel?.resetStatus() }) { Text("OK") } }
            )
        }
        SubmissionStatus.ERROR_INVALID_CODE -> {
            AlertDialog(
                onDismissRequest = { viewModel?.resetStatus() },
                title = { Text("Invalid Code") },
                text = { Text("The code is invalid or expired.", color = Color.Red) },
                confirmButton = { TextButton(onClick = { viewModel?.resetStatus() }) { Text("OK") } }
            )
        }
        SubmissionStatus.ERROR_UNAUTHORIZED -> {
            AlertDialog(
                onDismissRequest = { viewModel?.resetStatus() },
                title = { Text("Unauthorized") },
                text = { Text("Device ID mismatch or not logged in.", color = Color.Red) },
                confirmButton = { TextButton(onClick = { viewModel?.resetStatus() }) { Text("OK") } }
            )
        }
        SubmissionStatus.ERROR_NETWORK -> {
            AlertDialog(
                onDismissRequest = { viewModel?.resetStatus() },
                title = { Text("Network Error") },
                text = { Text("Please check your internet connection.", color = Color.Red) },
                confirmButton = { TextButton(onClick = { viewModel?.resetStatus() }) { Text("OK") } }
            )
        }
        SubmissionStatus.ERROR_UNKNOWN -> {
             AlertDialog(
                onDismissRequest = { viewModel?.resetStatus() },
                title = { Text("Error") },
                text = { Text("An unknown error occurred.", color = Color.Red) },
                confirmButton = { TextButton(onClick = { viewModel?.resetStatus() }) { Text("OK") } }
            )
        }
        else -> {}
    }
}
