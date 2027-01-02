package com.autodiag.pro.ui.settings

import android.widget.Toast
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.LocaleListCompat
import com.autodiag.pro.R
import com.autodiag.pro.ui.theme.AppThemeMode
import com.autodiag.pro.ui.theme.ThemeManager
import com.autodiag.pro.ui.theme.SurfaceCard
import com.autodiag.pro.viewmodel.MainViewModel

@Composable
fun SettingsScreen(vm: MainViewModel, onNavigateToUpdate: () -> Unit = {}) {
    val context = LocalContext.current
    val currentLocales = AppCompatDelegate.getApplicationLocales()
    val currentTag = if (!currentLocales.isEmpty) currentLocales[0]?.language ?: "ar" else "ar"
    var selectedLang by remember { mutableStateOf(currentTag) }

    var pinEnabled by remember { mutableStateOf(false) }
    var soundAlerts by remember { mutableStateOf(true) }

    var customPrimaryHex by remember { mutableStateOf(ThemeManager.customConfig.primaryColorHex) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.nav_settings),
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        // Appearance & Themes Card (v10.0.0 Appearance Engine)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceCard)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Appearance & Themes",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 16.sp
                    )
                    Text(
                        text = "Select instrument cluster theme or configure custom accent colors:",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    val themes = listOf(
                        AppThemeMode.AMOLED_BLACK to "AMOLED Black (Default)",
                        AppThemeMode.SYSTEM to "System Default",
                        AppThemeMode.LIGHT to "Light Theme",
                        AppThemeMode.DARK to "Dark Theme",
                        AppThemeMode.MIDNIGHT_BLUE to "Midnight Blue",
                        AppThemeMode.SPORT_RED to "Sport Red",
                        AppThemeMode.RACING_GREEN to "Racing Green",
                        AppThemeMode.LUXURY_GOLD to "Luxury Gold",
                        AppThemeMode.CYBERPUNK_PURPLE to "Cyberpunk Purple",
                        AppThemeMode.CUSTOM to "Custom Theme"
                    )

                    for ((mode, name) in themes) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    ThemeManager.currentThemeMode = mode
                                    Toast.makeText(context, "Theme applied: $name", Toast.LENGTH_SHORT).show()
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(text = name, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                            RadioButton(
                                selected = ThemeManager.currentThemeMode == mode,
                                onClick = {
                                    ThemeManager.currentThemeMode = mode
                                    Toast.makeText(context, "Theme applied: $name", Toast.LENGTH_SHORT).show()
                                },
                                colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary)
                            )
                        }
                    }

                    if (ThemeManager.currentThemeMode == AppThemeMode.CUSTOM) {
                        Spacer(Modifier.height(4.dp))
                        OutlinedTextField(
                            value = customPrimaryHex,
                            onValueChange = {
                                customPrimaryHex = it
                                ThemeManager.customConfig = ThemeManager.customConfig.copy(primaryColorHex = it)
                            },
                            label = { Text("Primary Accent HEX (e.g. #00E5FF)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }
                }
            }
        }

        // Language Selection Card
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
                    Text(
                        text = stringResource(R.string.language),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    val languages = listOf("ar" to "العربية (Arabic)", "en" to "English", "fr" to "Français")
                    for ((tag, name) in languages) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedLang = tag
                                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(text = name, color = MaterialTheme.colorScheme.onSurface)
                            RadioButton(
                                selected = selectedLang == tag,
                                onClick = {
                                    selectedLang = tag
                                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
                                },
                                colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                }
            }
        }

        // Software Update Card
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
                    Text(text = stringResource(R.string.software_update), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text(text = stringResource(R.string.ota_center_desc), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onNavigateToUpdate,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(text = stringResource(R.string.software_update))
                    }
                }
            }
        }

        // Security & Privacy Card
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
                    Text(text = stringResource(R.string.security_privacy), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = stringResource(R.string.enable_pin_lock))
                        Switch(checked = pinEnabled, onCheckedChange = { pinEnabled = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = stringResource(R.string.sound_alerts))
                        Switch(checked = soundAlerts, onCheckedChange = { soundAlerts = it })
                    }
                }
            }
        }
    }
}
