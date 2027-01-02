package com.autodiag.pro.ui.dashboard

import android.Manifest
import android.annotation.SuppressLint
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
    val connState by vm.connectionState.collectAsState()
    val isRecording by vm.isRecording.collectAsState()
    val recordingDuration by vm.recordingDurationMs.collectAsState()
    val sampleCount by vm.recordedSampleCount.collectAsState()

    val isConnected = connState == ConnectionState.VEHICLE_CONNECTED
    val isConnecting = connState == ConnectionState.CONNECTING
    val isPollingSuspended by vm.isPollingSuspended.collectAsState()
    val powerState by vm.adapterPowerManager.powerState.collectAsState()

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
            Toast.makeText(context, "Bluetooth permissions are required to connect to ELM327.", Toast.LENGTH_LONG).show()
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header Row: Title & Connection Status Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(text = stringResource(R.string.dashboard), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(text = "v10.0.0 Free-Form Instrument Cluster", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

        if (isPollingSuspended) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SurfaceCard)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Polling Suspended: $powerState - Battery Protection Active",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = { vm.resumePolling() },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text("Resume Monitoring", fontSize = 11.sp)
                    }
                }
            }
        }

        // Compact Connection & Recording Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isConnected) {
                Button(
                    onClick = { vm.disconnect(); Toast.makeText(context, "Disconnected", Toast.LENGTH_SHORT).show() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text("Disconnect ECU", fontSize = 12.sp)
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
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    if (isConnecting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(Modifier.width(6.dp))
                        Text("Connecting...", fontSize = 12.sp)
                    } else {
                        Text("Connect ELM327", fontSize = 12.sp)
                    }
                }
            }

            if (isConnected) {
                if (!isRecording) {
                    OutlinedButton(
                        onClick = { vm.startRecording(); Toast.makeText(context, "Recording started", Toast.LENGTH_SHORT).show() },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("Start Recording", fontSize = 12.sp)
                    }
                } else {
                    Button(
                        onClick = { vm.stopRecording(); Toast.makeText(context, "Recording saved", Toast.LENGTH_SHORT).show() },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("Stop (${recordingDuration / 1000}s)", fontSize = 12.sp)
                    }
                }
            }
        }

        // Completely Free-Form Dashboard Canvas (Core Milestone B Feature)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            FreeFormDashboardCanvas(vm = vm)
        }
    }
}
