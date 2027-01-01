package com.autodiag.pro.ui.settings

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autodiag.pro.ui.theme.*
import com.autodiag.pro.utils.UpdateManager
import com.autodiag.pro.utils.UpdateState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val updateManager = remember { UpdateManager(context) }
    val updateState by updateManager.updateState.collectAsState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        updateManager.checkForUpdates()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("تحديث البرامج (Software Update)", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = OLEDBlack,
                    titleContentColor = TextPrimary,
                    navigationIconContentColor = TextPrimary
                )
            )
        },
        containerColor = OLEDBlack
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Version Header Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = DarkSurface)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .background(BloodRed.copy(alpha = 0.3f), RoundedCornerShape(36.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.SystemUpdate,
                            contentDescription = null,
                            tint = AccentRed,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    Text(
                        text = "AutoDiag Pro Ultimate",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )

                    Text(
                        text = "الإصدار الحالي (Current): ${updateManager.currentVersionName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )

                    when (val state = updateState) {
                        is UpdateState.Checking -> {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                color = AccentRed
                            )
                            Text("جاري التحقق من وجود تحديثات... (Checking for updates)", color = TextMuted, fontSize = 13.sp)
                        }
                        is UpdateState.UpToDate -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = NeonGreen)
                                Text("النظام محدث لأحدث إصدار (System is up to date)", color = NeonGreen, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        is UpdateState.UpdateAvailable -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HorizontalDivider(color = OutlineRed)
                                Text("تحديث جديد متاح! (Update Available)", fontWeight = FontWeight.Bold, color = AccentRed)
                                Text("الإصدار الجديد: ${state.release.versionName}", color = TextPrimary)
                                Text("الحجم: ${state.release.apkSize / (1024 * 1024)} MB", color = TextMuted, fontSize = 12.sp)

                                Text(
                                    text = "ملاحظات الإصدار:\n${state.release.releaseNotes}",
                                    color = TextMuted,
                                    fontSize = 12.sp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(OLEDBlack, RoundedCornerShape(8.dp))
                                        .padding(12.dp)
                                )

                                Button(
                                    onClick = {
                                        scope.launch {
                                            updateManager.downloadAndUpdate(state.release)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryRed),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("تنزيل وتثبيت التحديث (Download & Install)")
                                }
                            }
                        }
                        is UpdateState.Downloading -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                LinearProgressIndicator(
                                    progress = state.progress,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp),
                                    color = AccentRed,
                                    trackColor = OLEDBlack
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("جاري التنزيل... ${(state.progress * 100).toInt()}%", color = TextPrimary, fontSize = 13.sp)
                                    Text("${String.format("%.1f", state.speedKbps)} KB/s", color = TextMuted, fontSize = 13.sp)
                                }
                                Text("متبقي حوالي ${state.etaSeconds} ثانية", color = TextMuted, fontSize = 12.sp)
                            }
                        }
                        is UpdateState.Verifying -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(color = AccentRed)
                                Text("جاري التحقق من أمان وسلامة الحزمة (Verifying APK security)...", color = TextPrimary, fontSize = 13.sp)
                            }
                        }
                        is UpdateState.ReadyToInstall -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.Security, contentDescription = null, tint = NeonGreen)
                                    Text("تم التحقق من السلامة والأمان بنجاح", color = NeonGreen, fontWeight = FontWeight.Bold)
                                }

                                Button(
                                    onClick = {
                                        updateManager.launchInstallation(context, state.apkFile)
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.InstallMobile, contentDescription = null, tint = OLEDBlack)
                                    Spacer(Modifier.width(8.dp))
                                    Text("تثبيت التحديث الآن (Install Update)", color = OLEDBlack, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        is UpdateState.Failed -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("فشل التحديث: ${state.error}", color = AccentRed, fontSize = 13.sp)
                                Button(
                                    onClick = {
                                        scope.launch { updateManager.checkForUpdates() }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryRed),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("إعادة المحاولة (Retry)")
                                }
                            }
                        }
                        else -> {
                            Button(
                                onClick = {
                                    scope.launch { updateManager.checkForUpdates() }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryRed),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("التحقق من وجود تحديثات (Check for Updates)")
                            }
                        }
                    }
                }
            }

            // Info Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = DarkSurface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("ميزات نظام التحديث التلقائي (OTA):", fontWeight = FontWeight.Bold, color = PrimaryRed)
                    Text("• التحقق التلقائي واليدوي عبر GitHub Releases.\n• فحص سلامة الحزمة وتطابق توقيع الأمان SHA-256.\n• الحفاظ التام على قاعدة بيانات Room SQLite وبيانات السيارة والمستخدمين.\n• دعم كامل للغة العربية (RTL)، الفرنسية والإنجليزية.", fontSize = 12.sp, color = TextMuted)
                }
            }
        }
    }
}
