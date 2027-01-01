package com.autodiag.pro.ui.settings

import android.widget.Toast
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
fun SettingsScreen(vm: MainViewModel, onNavigateToUpdate: () -> Unit = {}) {
    val profiles = vm.profiles
    val selectedProfile by vm.selectedProfile.collectAsState()
    val connState by vm.connectionState.collectAsState()
    val customPids by vm.customPids.collectAsState()
    val context = LocalContext.current

    var showAddPid by remember { mutableStateOf(false) }
    var pidCode by remember { mutableStateOf("") }
    var pidName by remember { mutableStateOf("") }
    var pidUnit by remember { mutableStateOf("") }
    var pidFormula by remember { mutableStateOf("") }

    var pinEnabled by remember { mutableStateOf(false) }
    var soundAlerts by remember { mutableStateOf(true) }
    var arabicVoice by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(text = "الإعدادات والملفات الشخصية (Settings & Custom PIDs)", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(text = "إدارة المركبات، استوديو PIDs المخصصة، والأمان", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceCard)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(text = "تحديث البرامج (Software Update)", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text(text = "الإصدار الحالي: 6.1 (Code: 61)\nالتحقق التلقائي واليدوي من التحديثات عبر GitHub Releases مع التحقق من سلامة الحزمة وتوقيع SHA-256.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onNavigateToUpdate,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(text = "فتح نظام التحديث والتنزيل (Open Update Center)")
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceCard)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = "اختر المركبة النشطة (Active Vehicle Profile)", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    profiles.forEach { profile ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                        ) {
                            Text(text = profile.name, fontSize = 13.sp)
                            RadioButton(
                                selected = (selectedProfile.id == profile.id),
                                onClick = { vm.selectProfile(profile) }
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceCard)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(text = "استوديو PIDs المخصصة (Custom PID Studio)", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Button(onClick = { showAddPid = !showAddPid }) {
                            Text(text = if (showAddPid) "إغلاق" else "+ إضافة PID", fontSize = 11.sp)
                        }
                    }
                    if (showAddPid) {
                        OutlinedTextField(value = pidCode, onValueChange = { pidCode = it }, label = { Text("PID Code (e.g. 2101)") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = pidName, onValueChange = { pidName = it }, label = { Text("Sensor Name") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = pidUnit, onValueChange = { pidUnit = it }, label = { Text("Unit (e.g. kPa, °C)") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = pidFormula, onValueChange = { pidFormula = it }, label = { Text("Formula (e.g. A*256+B)") }, modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = {
                                if (pidCode.isNotBlank() && pidName.isNotBlank()) {
                                    vm.addCustomPid(pidCode, pidName, "Custom user PID", pidUnit, "Custom", pidFormula, 0.0, 255.0, "7E0")
                                    pidCode = ""
                                    pidName = ""
                                    pidUnit = ""
                                    pidFormula = ""
                                    showAddPid = false
                                    Toast.makeText(context, "تم حفظ PID المخصص بنجاح", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(text = "حفظ PID في قاعدة البيانات (Save PID)")
                        }
                    }
                    if (customPids.isEmpty()) {
                        Text(text = "لا توجد PIDs مخصصة مسجلة حالياً.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        customPids.forEach { cp ->
                            Text(text = "• ${cp.name} [${cp.pidCode}] (${cp.unit}) - Formula: ${cp.formula}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceCard)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = "الأمان والتنبيهات (Security & Alerts)", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(text = "حماية بكلمة مرور / PIN", fontSize = 13.sp)
                        Switch(checked = pinEnabled, onCheckedChange = { pinEnabled = it })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(text = "تنبيهات صوتية للأعطال الحرجة", fontSize = 13.sp)
                        Switch(checked = soundAlerts, onCheckedChange = { soundAlerts = it })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(text = "تحذيرات صوتية باللغة العربية", fontSize = 13.sp)
                        Switch(checked = arabicVoice, onCheckedChange = { arabicVoice = it })
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceCard)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = "الاتصال والأداة (Adapter Connectivity)", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text(text = "حالة الاتصال: $connState", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                    Text(text = "• وضع المحاكاة محظور تماماً في الإنتاج.\n• جميع البيانات تُقرأ حصرياً من وحدة نقدية ECU حقيقية عبر ELM327.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
