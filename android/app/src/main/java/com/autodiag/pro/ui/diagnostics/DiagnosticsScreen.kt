package com.autodiag.pro.ui.diagnostics

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autodiag.pro.ui.theme.SurfaceCard
import com.autodiag.pro.viewmodel.ConnectionState
import com.autodiag.pro.viewmodel.MainViewModel
import com.autodiag.pro.viewmodel.ScanState

@Composable
fun DiagnosticsScreen(vm: MainViewModel) {
    val dtcs by vm.dtcs.collectAsState()
    val connState by vm.connectionState.collectAsState()
    val scanState by vm.scanState.collectAsState()
    val isConnected = connState == ConnectionState.VEHICLE_CONNECTED

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(text = "Professional Diagnostics", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(text = "Mode 03 / 07 / 0A / 02 / 06 / 09", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(
                onClick = { vm.scanEcuFaults() },
                enabled = isConnected && scanState != ScanState.SCANNING
            ) {
                if (scanState == ScanState.SCANNING) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.width(8.dp))
                    Text("Scanning…")
                } else {
                    Text("Scan ECU Faults")
                }
            }
        }

        // Scan state feedback card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceCard)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(text = "Scan Status", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                val statusMsg = when (scanState) {
                    ScanState.NOT_SCANNED -> "Not Scanned. Click 'Scan ECU Faults' to execute Mode 03 / 07 DTC diagnosis."
                    ScanState.SCANNING -> "Executing ECU diagnostic scan over ISO 15765-4 CAN..."
                    ScanState.SUCCESS_ZERO_FAULTS -> "Scan Successful: Zero Fault Codes Stored in ECU (Verified)."
                    ScanState.SUCCESS_WITH_FAULTS -> "Scan Successful: Fault Codes Detected and Logged."
                    ScanState.FAILED_TIMEOUT_OR_NODATA -> "Scan Failed / Timeout / No Data received from ECU. Verify ignition and adapter."
                }
                Text(text = statusMsg, fontSize = 13.sp, color = if (scanState == ScanState.FAILED_TIMEOUT_OR_NODATA) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Text(text = "Stored Diagnostic Trouble Codes (${dtcs.size})", fontWeight = FontWeight.Bold, fontSize = 16.sp)

        if (dtcs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (scanState == ScanState.SUCCESS_ZERO_FAULTS) "No Fault Codes Stored in Vehicle ECU." else "No DTC records loaded. Run ECU scan when connected.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(dtcs, key = { it.id }) { dtc ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(text = dtc.code, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error, fontSize = 16.sp)
                                Text(text = dtc.system, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(text = dtc.description, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(text = "Causes: ${dtc.possibleCauses}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(text = "Inspection: ${dtc.recommendedInspection}", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}
