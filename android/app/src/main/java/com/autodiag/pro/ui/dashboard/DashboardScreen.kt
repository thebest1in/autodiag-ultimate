package com.autodiag.pro.ui.dashboard

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autodiag.pro.R
import com.autodiag.pro.ui.theme.SurfaceCard
import com.autodiag.pro.viewmodel.ConnectionState
import com.autodiag.pro.viewmodel.MainViewModel

@SuppressLint("MissingPermission")
@Composable
fun DashboardScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val sensors by vm.sensors.collectAsState()
    val connState by vm.connectionState.collectAsState()
    val selectedProfile by vm.selectedProfile.collectAsState()
    val isRecording by vm.isRecording.collectAsState()
    val recordingDuration by vm.recordingDurationMs.collectAsState()
    val sampleCount by vm.recordedSampleCount.collectAsState()

    val isConnected = connState == ConnectionState.VEHICLE_CONNECTED
    val isConnecting = connState == ConnectionState.CONNECTING

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions.values.all { it }
        if (granted) {
            val pairedDevices = vm.connectivity.getPairedDevices()
            val obdDevice = pairedDevices.firstOrNull { it.name?.contains("OBD", true) == true } ?: pairedDevices.firstOrNull()
            if (obdDevice != null) {
                Toast.makeText(context, "Connecting to ${obdDevice.name}...", Toast.LENGTH_SHORT).show()
                vm.connectToDevice(obdDevice, "6") // ATSP6 for Berlingo CAN 11/500
            } else {
                Toast.makeText(context, "No paired OBDII Bluetooth adapter found. Please pair in system settings.", Toast.LENGTH_LONG).show()
            }
        } else {
            Toast.makeText(context, "Bluetooth permissions (CONNECT & SCAN) are required to connect to ELM327.", Toast.LENGTH_LONG).show()
        }
    }

    val connStatusText = when (connState) {
        ConnectionState.DISCONNECTED -> stringResource(R.string.status_disconnected)
        ConnectionState.CONNECTING -> stringResource(R.string.status_connecting)
        ConnectionState.ADAPTER_CONNECTED -> stringResource(R.string.status_adapter_connected)
        ConnectionState.ECU_DISCOVERY -> stringResource(R.string.status_ecu_discovery)
        ConnectionState.VEHICLE_CONNECTED -> stringResource(R.string.status_vehicle_connected)
        ConnectionState.CONNECTION_LOST -> stringResource(R.string.status_connection_lost)
        ConnectionState.ADAPTER_ERROR -> stringResource(R.string.status_adapter_error)
        ConnectionState.ECU_ERROR -> stringResource(R.string.status_ecu_error)
    }

    val rpmReading = sensors["010C"]
    val speedReading = sensors["010D"]
    val coolantReading = sensors["0105"]
    val loadReading = sensors["0104"]
    val voltReading = sensors["ATRV"]

    val rpmStr = if (isConnected && rpmReading != null && rpmReading.available) rpmReading.rawValue else "N/A"
    val speedStr = if (isConnected && speedReading != null && speedReading.available) speedReading.rawValue else "N/A"
    val coolantStr = if (isConnected && coolantReading != null && coolantReading.available) "${coolantReading.rawValue} °C" else "N/A"
    val loadStr = if (isConnected && loadReading != null && loadReading.available) "${loadReading.rawValue} %" else "N/A"
    val voltStr = if (isConnected && voltReading != null && voltReading.available) "${voltReading.rawValue} V" else "N/A"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(text = stringResource(R.string.dashboard), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(text = selectedProfile.name, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isConnected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else MaterialTheme.colorScheme.error.copy(alpha = 0.2f)
            ) {
                Text(
                    text = connStatusText,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            }
        }

        // Connection Action Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceCard)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(text = "OBD-II Bluetooth Hardware Connection", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isConnected) {
                        Button(
                            onClick = { vm.disconnect(); Toast.makeText(context, "Disconnected", Toast.LENGTH_SHORT).show() },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Disconnect ECU")
                        }
                    } else {
                        Button(
                            onClick = {
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.BLUETOOTH_CONNECT,
                                        Manifest.permission.BLUETOOTH_SCAN
                                    )
                                )
                            },
                            enabled = !isConnecting,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (isConnecting) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary)
                                Spacer(Modifier.width(8.dp))
                                Text("Connecting...")
                            } else {
                                Text("Connect ELM327 (Berlingo ATSP6)")
                            }
                        }
                    }
                }
            }
        }

        // Telemetry Recording Control Card (Phase 1 Stabilization)
        if (isConnected) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceCard)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "Telemetry Session Recording", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        if (isRecording) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = "RECORDING (${recordingDuration / 1000}s)",
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                    Text(text = "Captured Samples: $sampleCount", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!isRecording) {
                            Button(
                                onClick = { vm.startRecording(); Toast.makeText(context, "Session recording started", Toast.LENGTH_SHORT).show() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Start Recording")
                            }
                        } else {
                            Button(
                                onClick = { vm.stopRecording(); Toast.makeText(context, "Session saved to History", Toast.LENGTH_SHORT).show() },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Stop & Save Recording")
                            }
                        }
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceCard)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    GaugeWidget(title = stringResource(R.string.speed), valStr = speedStr, unit = "km/h")
                    GaugeWidget(title = stringResource(R.string.rpm), valStr = rpmStr, unit = "RPM")
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    MetricWidget(title = stringResource(R.string.coolant_temp), valStr = coolantStr, unit = "")
                    MetricWidget(title = stringResource(R.string.engine_load), valStr = loadStr, unit = "")
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    MetricWidget(title = "Battery Voltage", valStr = voltStr, unit = "")
                    MetricWidget(title = "DTC Count", valStr = "0", unit = "")
                }
            }
        }

        if (!isConnected) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceCard)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = stringResource(R.string.connection_notice), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                    Text(
                        text = stringResource(R.string.connection_notice_desc),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun GaugeWidget(title: String, valStr: String, unit: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = title.uppercase(), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = valStr, fontSize = 32.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(text = unit, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun MetricWidget(title: String, valStr: String, unit: String) {
    Column(modifier = Modifier.width(140.dp)) {
        Text(text = title, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = if (valStr.isEmpty()) "N/A" else valStr, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    }
}
