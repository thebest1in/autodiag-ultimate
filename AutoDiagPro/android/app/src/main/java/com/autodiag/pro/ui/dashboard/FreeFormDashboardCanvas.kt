package com.autodiag.pro.ui.dashboard

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autodiag.pro.viewmodel.ConnectionState
import com.autodiag.pro.viewmodel.MainViewModel
import java.util.UUID

data class DashboardWidgetConfig(
    val id: String = UUID.randomUUID().toString(),
    val type: WidgetType,
    val title: String,
    val sensorKey: String,
    val unit: String,
    var x: Float,
    var y: Float,
    var width: Float = 180f,
    var height: Float = 130f,
    val minValue: Float = 0f,
    val maxValue: Float = 260f
)

enum class WidgetType {
    DIGITAL_GAUGE,
    ANALOG_GAUGE,
    METRIC_CARD,
    LINE_CHART
}

enum class DashboardProfilePreset {
    SPORT,
    COMFORT,
    DIAGNOSTIC,
    ECO,
    GPS,
    DIESEL,
    HYBRID,
    OFF_ROAD,
    CUSTOM
}

@Composable
fun FreeFormDashboardCanvas(vm: MainViewModel) {
    val context = LocalContext.current
    val sensors by vm.sensors.collectAsState()
    val connState by vm.connectionState.collectAsState()
    val speedReading = sensors["010D"]
    val speedVal = speedReading?.rawValue?.toFloatOrNull() ?: 0f
    val isMoving = speedVal > 5f

    var isEditing by remember { mutableStateOf(false) }
    var snapToGrid by remember { mutableStateOf(false) } // Optional grid snapping
    var showAddDialog by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var layoutNameInput by remember { mutableStateOf("Custom Layout 1") }
    var selectedProfile by remember { mutableStateOf(DashboardProfilePreset.SPORT) }

    val layoutHistory = remember { mutableStateListOf<List<DashboardWidgetConfig>>() }
    val redoHistory = remember { mutableStateListOf<List<DashboardWidgetConfig>>() }

    // Load saved layout or default profile
    var widgets by remember {
        mutableStateOf(
            loadSavedLayout(context, selectedProfile.name) ?: getDefaultWidgetsForProfile(selectedProfile)
        )
    }

    fun pushHistory(newList: List<DashboardWidgetConfig>) {
        layoutHistory.add(widgets.map { it.copy() })
        redoHistory.clear()
        widgets = newList
    }

    LaunchedEffect(isMoving) {
        if (isMoving && isEditing) {
            isEditing = false
            Toast.makeText(context, "Dashboard editing locked: Vehicle is moving (>5 km/h)!", Toast.LENGTH_LONG).show()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Toolbar with profile tabs and edit controls
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Dashboard Profiles",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (isEditing) {
                            // Optional grid toggle
                            FilterChip(
                                selected = snapToGrid,
                                onClick = { snapToGrid = !snapToGrid },
                                label = { Text("Snap to Grid", fontSize = 10.sp) },
                                modifier = Modifier.height(28.dp)
                            )
                            IconButton(onClick = {
                                if (layoutHistory.isNotEmpty()) {
                                    val prev = layoutHistory.removeAt(layoutHistory.size - 1)
                                    redoHistory.add(widgets.map { it.copy() })
                                    widgets = prev
                                }
                            }, enabled = layoutHistory.isNotEmpty(), modifier = Modifier.size(28.dp)) {
                                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = {
                                if (redoHistory.isNotEmpty()) {
                                    val next = redoHistory.removeAt(redoHistory.size - 1)
                                    layoutHistory.add(widgets.map { it.copy() })
                                    widgets = next
                                }
                            }, enabled = redoHistory.isNotEmpty(), modifier = Modifier.size(28.dp)) {
                                Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = { showAddDialog = true }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Add, contentDescription = "Add Widget", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = { showSaveDialog = true }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Save, contentDescription = "Save Layout", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            }
                        }

                        FilledTonalButton(
                            onClick = {
                                if (isMoving && !isEditing) {
                                    Toast.makeText(context, "Cannot edit layout while vehicle is moving (>5 km/h)", Toast.LENGTH_SHORT).show()
                                } else {
                                    isEditing = !isEditing
                                }
                            },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (isEditing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = if (isEditing) Icons.Default.LockOpen else Icons.Default.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(text = if (isEditing) "Editing" else "Locked", fontSize = 11.sp)
                        }
                    }
                }

                ScrollableTabRow(
                    selectedTabIndex = DashboardProfilePreset.values().indexOf(selectedProfile),
                    edgePadding = 0.dp,
                    containerColor = Color.Transparent,
                    indicator = {},
                    divider = {}
                ) {
                    DashboardProfilePreset.values().forEach { preset ->
                        Tab(
                            selected = selectedProfile == preset,
                            onClick = {
                                selectedProfile = preset
                                widgets = loadSavedLayout(context, preset.name) ?: getDefaultWidgetsForProfile(preset)
                                Toast.makeText(context, "Loaded profile: ${preset.name}", Toast.LENGTH_SHORT).show()
                            },
                            text = {
                                Text(
                                    text = preset.name,
                                    fontSize = 11.sp,
                                    fontWeight = if (selectedProfile == preset) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selectedProfile == preset) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        )
                    }
                }
            }
        }

        // Free-Form Canvas Area
        Box(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
                .padding(8.dp)
        ) {
            if (isEditing && snapToGrid) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val gridSize = 40f
                    var x = 0f
                    while (x < size.width) {
                        drawLine(Color.Gray.copy(alpha = 0.15f), Offset(x, 0f), Offset(x, size.height), 1f)
                        x += gridSize
                    }
                    var y = 0f
                    while (y < size.height) {
                        drawLine(Color.Gray.copy(alpha = 0.15f), Offset(0f, y), Offset(size.width, y), 1f)
                        y += gridSize
                    }
                }
            }

            widgets.forEach { widget ->
                FreeFormWidgetCard(
                    widget = widget,
                    isEditing = isEditing,
                    snapToGrid = snapToGrid,
                    sensors = sensors,
                    connState = connState,
                    onPositionChange = { newX, newY ->
                        val finalX = if (snapToGrid) (Math.round(newX / 20f) * 20f).coerceIn(0f, 800f) else newX.coerceIn(0f, 800f)
                        val finalY = if (snapToGrid) (Math.round(newY / 20f) * 20f).coerceIn(0f, 1200f) else newY.coerceIn(0f, 1200f)
                        val updated = widgets.map { if (it.id == widget.id) it.copy(x = finalX, y = finalY) else it }
                        pushHistory(updated)
                    },
                    onResize = { newW, newH ->
                        val clampedW = newW.coerceIn(140f, 400f)
                        val clampedH = newH.coerceIn(100f, 320f)
                        val updated = widgets.map {
                            if (it.id == widget.id) it.copy(width = clampedW, height = clampedH) else it
                        }
                        pushHistory(updated)
                    },
                    onDuplicate = {
                        val dup = widget.copy(id = UUID.randomUUID().toString(), x = widget.x + 20f, y = widget.y + 20f)
                        pushHistory(widgets + dup)
                        Toast.makeText(context, "Duplicated widget", Toast.LENGTH_SHORT).show()
                    },
                    onDelete = {
                        pushHistory(widgets.filter { it.id != widget.id })
                        Toast.makeText(context, "Removed widget", Toast.LENGTH_SHORT).show()
                    }
                )
            }

            if (widgets.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Canvas is empty. Tap '+' in edit mode to add sensors.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Dashboard Sensor Widget") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val availableSensors = listOf(
                        Triple("Vehicle Speed", "010D", "km/h"),
                        Triple("Engine RPM", "010C", "RPM"),
                        Triple("Coolant Temp", "0105", "°C"),
                        Triple("Engine Load", "0104", "%"),
                        Triple("Battery Voltage", "ATRV", "V"),
                        Triple("Intake MAP", "010B", "kPa"),
                        Triple("Throttle Position", "0111", "%"),
                        Triple("Fuel Rail Pressure", "0122", "kPa"),
                        Triple("Engine Oil Temp", "015C", "°C"),
                        Triple("DPF Pressure", "015B", "kPa")
                    )
                    availableSensors.forEach { (name, key, unit) ->
                        OutlinedButton(
                            onClick = {
                                val newWidget = DashboardWidgetConfig(
                                    type = if (key == "010D" || key == "010C") WidgetType.ANALOG_GAUGE else WidgetType.DIGITAL_GAUGE,
                                    title = name,
                                    sensorKey = key,
                                    unit = unit,
                                    x = 20f,
                                    y = 20f,
                                    width = 180f,
                                    height = 130f,
                                    maxValue = if (key == "010C") 8000f else if (key == "010D") 260f else 100f
                                )
                                pushHistory(widgets + newWidget)
                                showAddDialog = false
                                Toast.makeText(context, "Added $name", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("$name ($unit)")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Custom Dashboard Layout") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = layoutNameInput,
                        onValueChange = { layoutNameInput = it },
                        label = { Text("Layout Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        saveLayoutToPrefs(context, selectedProfile.name, widgets)
                        showSaveDialog = false
                        Toast.makeText(context, "Layout '$layoutNameInput' saved successfully!", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun FreeFormWidgetCard(
    widget: DashboardWidgetConfig,
    isEditing: Boolean,
    snapToGrid: Boolean,
    sensors: Map<String, com.autodiag.pro.viewmodel.SensorReading>,
    connState: ConnectionState,
    onPositionChange: (Float, Float) -> Unit,
    onResize: (Float, Float) -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val isConnected = connState == ConnectionState.VEHICLE_CONNECTED
    val reading = sensors[widget.sensorKey]
    val valStr = if (isConnected && reading != null && reading.available) reading.rawValue else "N/A"
    val numericVal = valStr.toFloatOrNull() ?: 0f

    var offsetX by remember(widget.id) { mutableStateOf(widget.x) }
    var offsetY by remember(widget.id) { mutableStateOf(widget.y) }
    var currentWidth by remember(widget.id) { mutableStateOf(widget.width) }
    var currentHeight by remember(widget.id) { mutableStateOf(widget.height) }

    LaunchedEffect(widget.x, widget.y, widget.width, widget.height) {
        offsetX = widget.x
        offsetY = widget.y
        currentWidth = widget.width
        currentHeight = widget.height
    }

    Box(
        modifier = Modifier
            .offset(x = offsetX.dp, y = offsetY.dp)
            .width(currentWidth.dp)
            .height(currentHeight.dp)
            .then(
                if (isEditing) {
                    Modifier
                        .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                } else Modifier
            )
    ) {
        Card(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Header with drag handle and actions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (isEditing) {
                                Modifier.pointerInput(widget.id) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        offsetX += dragAmount.x
                                        offsetY += dragAmount.y
                                        onPositionChange(offsetX, offsetY)
                                    }
                                }
                            } else Modifier
                        ),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (isEditing) {
                            Icon(Icons.Default.OpenWith, contentDescription = "Drag", modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            text = widget.title,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    if (isEditing) {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            IconButton(onClick = onDuplicate, modifier = Modifier.size(20.dp)) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate", modifier = Modifier.size(10.dp), tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = onDelete, modifier = Modifier.size(20.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Delete", modifier = Modifier.size(10.dp), tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                // Render based on widget type (Analog Gauge vs Digital Display)
                if (widget.type == WidgetType.ANALOG_GAUGE) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        val primaryColor = MaterialTheme.colorScheme.primary
                        val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                        val progress = (numericVal / widget.maxValue).coerceIn(0f, 1f)

                        Canvas(modifier = Modifier.size(70.dp)) {
                            drawArc(
                                color = trackColor,
                                startAngle = 135f,
                                sweepAngle = 270f,
                                useCenter = false,
                                style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = primaryColor,
                                startAngle = 135f,
                                sweepAngle = 270f * progress,
                                useCenter = false,
                                style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = valStr,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = widget.unit,
                                fontSize = 9.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.Center) {
                        Text(
                            text = valStr,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = widget.unit,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Real Bottom-Right Resize Handle in Edit Mode
                if (isEditing) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                                .pointerInput(widget.id) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        currentWidth += dragAmount.x
                                        currentHeight += dragAmount.y
                                        onResize(currentWidth, currentHeight)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.OpenInFull,
                                contentDescription = "Resize",
                                modifier = Modifier.size(12.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

fun saveLayoutToPrefs(context: Context, profileName: String, widgets: List<DashboardWidgetConfig>) {
    val prefs = context.getSharedPreferences("autodiag_layouts", Context.MODE_PRIVATE)
    val summary = widgets.joinToString(";") { "${it.type},${it.title},${it.sensorKey},${it.unit},${it.x},${it.y},${it.width},${it.height},${it.maxValue}" }
    prefs.edit().putString(profileName, summary).apply()
}

fun loadSavedLayout(context: Context, profileName: String): List<DashboardWidgetConfig>? {
    val prefs = context.getSharedPreferences("autodiag_layouts", Context.MODE_PRIVATE)
    val saved = prefs.getString(profileName, null) ?: return null
    try {
        val list = mutableListOf<DashboardWidgetConfig>()
        val parts = saved.split(";")
        for (p in parts) {
            val tokens = p.split(",")
            if (tokens.size >= 9) {
                list.add(
                    DashboardWidgetConfig(
                        type = WidgetType.valueOf(tokens[0]),
                        title = tokens[1],
                        sensorKey = tokens[2],
                        unit = tokens[3],
                        x = tokens[4].toFloatOrNull() ?: 10f,
                        y = tokens[5].toFloatOrNull() ?: 10f,
                        width = tokens[6].toFloatOrNull() ?: 180f,
                        height = tokens[7].toFloatOrNull() ?: 130f,
                        maxValue = tokens[8].toFloatOrNull() ?: 260f
                    )
                )
            }
        }
        return if (list.isNotEmpty()) list else null
    } catch (_: Exception) {
        return null
    }
}

fun getDefaultWidgetsForProfile(preset: DashboardProfilePreset): List<DashboardWidgetConfig> {
    return when (preset) {
        DashboardProfilePreset.SPORT -> listOf(
            DashboardWidgetConfig(type = WidgetType.ANALOG_GAUGE, title = "Vehicle Speed", sensorKey = "010D", unit = "km/h", x = 10f, y = 10f, width = 180f, height = 130f, maxValue = 260f),
            DashboardWidgetConfig(type = WidgetType.ANALOG_GAUGE, title = "Engine RPM", sensorKey = "010C", unit = "RPM", x = 200f, y = 10f, width = 180f, height = 130f, maxValue = 8000f),
            DashboardWidgetConfig(type = WidgetType.DIGITAL_GAUGE, title = "Coolant Temp", sensorKey = "0105", unit = "°C", x = 10f, y = 150f, width = 180f, height = 110f, maxValue = 130f),
            DashboardWidgetConfig(type = WidgetType.DIGITAL_GAUGE, title = "Engine Load", sensorKey = "0104", unit = "%", x = 200f, y = 150f, width = 180f, height = 110f, maxValue = 100f)
        )
        DashboardProfilePreset.DIAGNOSTIC -> listOf(
            DashboardWidgetConfig(type = WidgetType.DIGITAL_GAUGE, title = "Coolant Temp", sensorKey = "0105", unit = "°C", x = 10f, y = 10f, width = 180f, height = 120f),
            DashboardWidgetConfig(type = WidgetType.DIGITAL_GAUGE, title = "Battery Voltage", sensorKey = "ATRV", unit = "V", x = 200f, y = 10f, width = 180f, height = 120f),
            DashboardWidgetConfig(type = WidgetType.DIGITAL_GAUGE, title = "Intake MAP", sensorKey = "010B", unit = "kPa", x = 10f, y = 140f, width = 180f, height = 120f),
            DashboardWidgetConfig(type = WidgetType.DIGITAL_GAUGE, title = "Rail Pressure", sensorKey = "0122", unit = "kPa", x = 200f, y = 140f, width = 180f, height = 120f)
        )
        DashboardProfilePreset.ECO -> listOf(
            DashboardWidgetConfig(type = WidgetType.ANALOG_GAUGE, title = "Vehicle Speed", sensorKey = "010D", unit = "km/h", x = 10f, y = 10f, width = 180f, height = 130f, maxValue = 180f),
            DashboardWidgetConfig(type = WidgetType.DIGITAL_GAUGE, title = "Engine Load", sensorKey = "0104", unit = "%", x = 200f, y = 10f, width = 180f, height = 130f, maxValue = 100f)
        )
        DashboardProfilePreset.DIESEL -> listOf(
            DashboardWidgetConfig(type = WidgetType.ANALOG_GAUGE, title = "Engine RPM", sensorKey = "010C", unit = "RPM", x = 10f, y = 10f, width = 180f, height = 130f, maxValue = 6000f),
            DashboardWidgetConfig(type = WidgetType.DIGITAL_GAUGE, title = "Rail Pressure", sensorKey = "0122", unit = "kPa", x = 200f, y = 10f, width = 180f, height = 130f, maxValue = 2000f),
            DashboardWidgetConfig(type = WidgetType.DIGITAL_GAUGE, title = "Oil Temp", sensorKey = "015C", unit = "°C", x = 10f, y = 150f, width = 180f, height = 110f, maxValue = 150f),
            DashboardWidgetConfig(type = WidgetType.DIGITAL_GAUGE, title = "DPF Pressure", sensorKey = "015B", unit = "kPa", x = 200f, y = 150f, width = 180f, height = 110f, maxValue = 100f)
        )
        else -> listOf(
            DashboardWidgetConfig(type = WidgetType.ANALOG_GAUGE, title = "Vehicle Speed", sensorKey = "010D", unit = "km/h", x = 10f, y = 10f, width = 180f, height = 130f, maxValue = 260f),
            DashboardWidgetConfig(type = WidgetType.ANALOG_GAUGE, title = "Engine RPM", sensorKey = "010C", unit = "RPM", x = 200f, y = 10f, width = 180f, height = 130f, maxValue = 8000f)
        )
    }
}
