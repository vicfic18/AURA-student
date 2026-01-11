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

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.filled.BluetoothSearching

@Composable
fun ScannerScreen(
    bleScannerManager: BleScannerManager,
    viewModel: HomeViewModel? = null
) {
    val realScannerManager = viewModel?.bleScannerManager ?: bleScannerManager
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
    ) { }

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

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            // Header Section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = "AURA Attendance System",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                )
                Text(
                    text = "Seamless Bluetooth Attendance",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Scanner Controls
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            if (isScanning) {
                                bleScannerManager.stopScan()
                            } else {
                                permissionLauncher.launch(permissionsToRequest.toTypedArray())
                                val bluetoothManager = context.getSystemService(android.bluetooth.BluetoothManager::class.java)
                                val bluetoothAdapter = bluetoothManager?.adapter
                                if (bluetoothAdapter?.isEnabled == false) {
                                    val enableBtIntent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
                                    enableBluetoothLauncher.launch(enableBtIntent)
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isScanning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = if (isScanning) "Stop Scanning" else "Start Attendance Scan")
                    }
                }
            }

            // Status Display
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    if (targetDevice != null) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = "Success",
                                tint = Color(0xFF4CAF50), // Keep specific success green or use custom theme color
                                modifier = Modifier.size(64.dp)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            val decodedText = String(targetDevice.scanRecord!!, Charsets.UTF_8).filter { it in ' '..'~' }
                            Text(
                                text = decodedText,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            Text(
                                text = "Device Found",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else if (isScanning) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(64.dp),
                                strokeWidth = 6.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                            Text(
                                text = "Scanning for Class...",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Filled.BluetoothSearching,
                                contentDescription = "Ready",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(80.dp)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "Ready to Scan",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Press start to mark attendance",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        }
                    }
                }
            }
        }
    }

    // Status Feedback Dialogs
    if (submissionStatus != SubmissionStatus.IDLE) {
        val (title, text, confirm) = when (submissionStatus) {
            SubmissionStatus.LOADING -> Triple("Submitting...", "Marking attendance", null)
            SubmissionStatus.SUCCESS -> Triple("Success", "Attendance marked successfully!", { viewModel?.resetStatus() ?: Unit })
            SubmissionStatus.ERROR_WRONG_CLASS -> Triple("Wrong Class", "You are in the wrong class.", { viewModel?.resetStatus() ?: Unit })
            SubmissionStatus.ERROR_INVALID_CODE -> Triple("Invalid Code", "The code is invalid or expired.", { viewModel?.resetStatus() ?: Unit })
            SubmissionStatus.ERROR_UNAUTHORIZED -> Triple("Unauthorized", "Device ID mismatch or not logged in.", { viewModel?.resetStatus() ?: Unit })
            SubmissionStatus.ERROR_NETWORK -> Triple("Network Error", "Please check your internet connection.", { viewModel?.resetStatus() ?: Unit })
            SubmissionStatus.ERROR_UNKNOWN -> Triple("Error", "An unknown error occurred.", { viewModel?.resetStatus() ?: Unit })
            else -> Triple("", "", null)
        }

        if (title.isNotEmpty()) {
            AlertDialog(
                onDismissRequest = { confirm?.invoke() },
                title = { Text(title) },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (submissionStatus == SubmissionStatus.LOADING) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(16.dp))
                        }
                        Text(text)
                    }
                },
                confirmButton = {
                    if (confirm != null) {
                        TextButton(onClick = confirm) { Text("OK") }
                    }
                },
                containerColor = MaterialTheme.colorScheme.surface,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                textContentColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
