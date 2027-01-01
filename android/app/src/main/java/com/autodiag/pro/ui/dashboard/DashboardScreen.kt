package com.autodiag.pro.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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

@Composable
fun DashboardScreen(vm: MainViewModel) {
    val sensors by vm.sensors.collectAsState()
    val connState by vm.connectionState.collectAsState()
    val selectedProfile by vm.selectedProfile.collectAsState()

    val isConnected = connState == ConnectionState.VEHICLE_CONNECTED
    val connStatusText = when (connState) {
        ConnectionState.DISCONNECTED -> "DISCONNECTED"
        ConnectionState.CONNECTING -> "CONNECTING..."
        ConnectionState.ADAPTER_CONNECTED -> "ADAPTER CONNECTED"
        ConnectionState.ECU_DISCOVERY -> "ECU DISCOVERY..."
        ConnectionState.VEHICLE_CONNECTED -> "VEHICLE CONNECTED"
        ConnectionState.CONNECTION_LOST -> "CONNECTION LOST"
        ConnectionState.ADAPTER_ERROR -> "ADAPTER ERROR"
        ConnectionState.ECU_ERROR -> "ECU ERROR"
    }

    val rpmReading = sensors["010C"]
    val speedReading = sensors["010D"]
    val coolantReading = sensors["0105"]
    val loadReading = sensors["0104"]

    val rpmStr = if (isConnected && rpmReading != null && rpmReading.available) rpmReading.rawValue else "N/A"
    val speedStr = if (isConnected && speedReading != null && speedReading.available) speedReading.rawValue else "N/A"
    val coolantStr = if (isConnected && coolantReading != null && coolantReading.available) "${coolantReading.rawValue} °C" else "N/A"
    val loadStr = if (isConnected && loadReading != null && loadReading.available) "${loadReading.rawValue} %" else "N/A"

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
                Text(text = "Dashboard", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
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

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceCard)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    GaugeWidget(title = "Vehicle Speed", valStr = speedStr, unit = "km/h")
                    GaugeWidget(title = "Engine RPM", valStr = rpmStr, unit = "RPM")
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    MetricWidget(title = "Coolant Temp", valStr = coolantStr, unit = "")
                    MetricWidget(title = "Engine Load", valStr = loadStr, unit = "")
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
                    Text(text = "Connection Notice", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                    Text(
                        text = "No vehicle ECU connected. Please connect an ELM327 Bluetooth/Wi-Fi/USB adapter to view real live telemetry. Simulated data is strictly disabled in production.",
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
        Text(text = valStr, fontSize = 36.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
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
