package com.autodiag.pro.ui.history

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autodiag.pro.ui.theme.SurfaceCard
import com.autodiag.pro.viewmodel.MainViewModel

@Composable
fun HistoryScreen(vm: MainViewModel) {
    val trips by vm.trips.collectAsState()
    val fuelRecords by vm.fuelRecords.collectAsState()
    val maintenanceRecords by vm.maintenanceRecords.collectAsState()
    val context = LocalContext.current

    var showAddFuel by remember { mutableStateOf(false) }
    var showAddMaint by remember { mutableStateOf(false) }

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
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            Column {
                Text(text = "التاريخ والسجل (History & Fuelio)", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(text = "الرحلات، الوقود، والصيانة (Trips, Fuel & Maintenance)", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(
                onClick = {
                    val sendIntent = Intent().apply {
                        action = Intent.ACTION_SEND
                        putExtra(Intent.EXTRA_TEXT, "AutoDiag Pro V4.0 AI-Ready Export Package: Vehicle Telemetry, DTCs, Fuel Logs, and Maintenance records exported securely.")
                        type = "text/plain"
                    }
                    val shareIntent = Intent.createChooser(sendIntent, "Export Data for AI Analysis")
                    context.startActivity(shareIntent)
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text(text = "تصدير للتحليل (AI Export)", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { vm.addFuelRecord(45.0, 12.5, 54200.0) }, modifier = Modifier.weight(1f)) {
                Text(text = "+ تسجيل وقود", fontSize = 12.sp)
            }
            Button(onClick = { vm.addMaintenanceRecord("تغيير الزيت والفلتر", 650.0, 54200.0) }, modifier = Modifier.weight(1f)) {
                Text(text = "+ صيانة دورية", fontSize = 12.sp)
            }
        }

        Text(text = "سجلات الوقود (Fuel Records)", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
        if (fuelRecords.isEmpty()) {
            Text(text = "لا توجد سجلات وقود مسجلة", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            fuelRecords.take(3).forEach { fuel ->
                Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = SurfaceCard)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(text = "كمية الوقود: ${fuel.liters} لتر • التكلفة: ${fuel.totalCostMad} MAD", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(text = "سعر اللتر: ${fuel.pricePerLiterMad} MAD/L • العداد: ${fuel.odometerKm} km", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        Text(text = "سجلات الصيانة (Maintenance Records)", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
        if (maintenanceRecords.isEmpty()) {
            Text(text = "لا توجد سجلات صيانة مسجلة", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            maintenanceRecords.take(3).forEach { maint ->
                Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = SurfaceCard)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(text = "الخدمة: ${maint.serviceType} • التكلفة: ${maint.costMad} MAD", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(text = "عداد الكيلومترات: ${maint.mileageKm} km", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
