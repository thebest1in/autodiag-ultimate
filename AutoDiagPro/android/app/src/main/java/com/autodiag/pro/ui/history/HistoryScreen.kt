package com.autodiag.pro.ui.history

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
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
import com.autodiag.pro.data.DtcEntity
import com.autodiag.pro.data.FuelRecordEntity
import com.autodiag.pro.data.MaintenanceRecordEntity
import com.autodiag.pro.data.TripEntity
import com.autodiag.pro.ui.theme.*
import com.autodiag.pro.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(vm: MainViewModel) {
    val trips by vm.trips.collectAsState()
    val dtcs by vm.dtcs.collectAsState()
    val fuelRecords by vm.fuelRecords.collectAsState()
    val maintenanceRecords by vm.maintenanceRecords.collectAsState()
    val context = LocalContext.current

    var selectedTab by remember { mutableStateOf(0) } // 0: Trips, 1: DTCs, 2: Fuel, 3: Maintenance

    // Multi-selection state for bulk deletion
    val selectedIds = remember { mutableStateOf(setOf<Long>()) }
    val isSelectionMode = selectedIds.value.isNotEmpty()

    // Dialog states
    var itemToDelete: Any? by remember { mutableStateOf(null) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }
    var detailsItem: Any? by remember { mutableStateOf(null) }
    var editItem: Any? by remember { mutableStateOf(null) }

    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (isSelectionMode) {
                        Text("${selectedIds.value.size} selected", fontWeight = FontWeight.Bold)
                    } else {
                        Text(stringResource(R.string.history_title), fontWeight = FontWeight.Bold)
                    }
                },
                actions = {
                    if (isSelectionMode) {
                        IconButton(onClick = { showBulkDeleteConfirm = true }) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.bulk_delete), tint = MaterialTheme.colorScheme.error)
                        }
                        IconButton(onClick = { selectedIds.value = emptySet() }) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.cancel))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // TabRow for Categories
            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
                edgePadding = 16.dp
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0; selectedIds.value = emptySet() },
                    text = { Text("${stringResource(R.string.tab_trips)} (${trips.size})") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1; selectedIds.value = emptySet() },
                    text = { Text("${stringResource(R.string.tab_dtc)} (${dtcs.size})") }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2; selectedIds.value = emptySet() },
                    text = { Text("${stringResource(R.string.tab_fuel)} (${fuelRecords.size})") }
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3; selectedIds.value = emptySet() },
                    text = { Text("${stringResource(R.string.tab_maint)} (${maintenanceRecords.size})") }
                )
            }

            Spacer(Modifier.height(8.dp))

            // Content List
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
            ) {
                when (selectedTab) {
                    0 -> TripList(
                        trips = trips,
                        selectedIds = selectedIds.value,
                        dateFormat = dateFormat,
                        onSelect = { id ->
                            selectedIds.value = if (selectedIds.value.contains(id)) selectedIds.value - id else selectedIds.value + id
                        },
                        onViewDetails = { detailsItem = it },
                        onEdit = { editItem = it },
                        onDelete = { itemToDelete = it },
                        onExport = { trip ->
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Trip History Export")
                                putExtra(Intent.EXTRA_TEXT, "Trip ID: ${trip.id}\nDuration: ${trip.durationSeconds}s\nDistance: ${trip.distanceKm}km\nFuel: ${trip.fuelConsumedLiters}L\nCost: ${trip.estimatedCostMad} MAD\nNotes: ${trip.notes}")
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Export Trip"))
                        }
                    )
                    1 -> DtcHistoryList(
                        dtcs = dtcs,
                        selectedIds = selectedIds.value,
                        dateFormat = dateFormat,
                        onSelect = { id ->
                            selectedIds.value = if (selectedIds.value.contains(id)) selectedIds.value - id else selectedIds.value + id
                        },
                        onViewDetails = { detailsItem = it },
                        onDelete = { itemToDelete = it },
                        onExport = { dtc ->
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "DTC Log Export")
                                putExtra(Intent.EXTRA_TEXT, "Code: ${dtc.code}\nSystem: ${dtc.system}\nDescription: ${dtc.description}\nPossible Causes: ${dtc.possibleCauses}")
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Export DTC Log"))
                        }
                    )
                    2 -> FuelList(
                        fuelRecords = fuelRecords,
                        selectedIds = selectedIds.value,
                        dateFormat = dateFormat,
                        onSelect = { id ->
                            selectedIds.value = if (selectedIds.value.contains(id)) selectedIds.value - id else selectedIds.value + id
                        },
                        onViewDetails = { detailsItem = it },
                        onEdit = { editItem = it },
                        onDelete = { itemToDelete = it },
                        onExport = { fuel ->
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Fuel Record Export")
                                putExtra(Intent.EXTRA_TEXT, "Liters: ${fuel.liters}L\nPrice/L: ${fuel.pricePerLiterMad} MAD\nTotal Cost: ${fuel.totalCostMad} MAD\nOdometer: ${fuel.odometerKm} km\nNotes: ${fuel.notes}")
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Export Fuel Record"))
                        }
                    )
                    3 -> MaintenanceList(
                        maintenanceRecords = maintenanceRecords,
                        selectedIds = selectedIds.value,
                        dateFormat = dateFormat,
                        onSelect = { id ->
                            selectedIds.value = if (selectedIds.value.contains(id)) selectedIds.value - id else selectedIds.value + id
                        },
                        onViewDetails = { detailsItem = it },
                        onEdit = { editItem = it },
                        onDelete = { itemToDelete = it },
                        onExport = { maint ->
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Maintenance Record Export")
                                putExtra(Intent.EXTRA_TEXT, "Service: ${maint.serviceType}\nCost: ${maint.costMad} MAD\nMileage: ${maint.mileageKm} km\nNotes: ${maint.notes}")
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Export Maintenance"))
                        }
                    )
                }
            }
        }
    }

    // Individual Deletion Confirmation Dialog
    if (itemToDelete != null) {
        AlertDialog(
            onDismissRequest = { itemToDelete = null },
            title = { Text(stringResource(R.string.confirm_delete)) },
            text = { Text(stringResource(R.string.confirm_delete_msg)) },
            confirmButton = {
                TextButton(onClick = {
                    when (val item = itemToDelete) {
                        is TripEntity -> vm.deleteTrip(item)
                        is DtcEntity -> vm.deleteDtc(item)
                        is FuelRecordEntity -> vm.deleteFuelRecord(item)
                        is MaintenanceRecordEntity -> vm.deleteMaintenanceRecord(item)
                    }
                    itemToDelete = null
                    Toast.makeText(context, "Deleted successfully", Toast.LENGTH_SHORT).show()
                }) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { itemToDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Bulk Deletion Confirmation Dialog
    if (showBulkDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showBulkDeleteConfirm = false },
            title = { Text(stringResource(R.string.confirm_delete)) },
            text = { Text(stringResource(R.string.confirm_bulk_delete_msg)) },
            confirmButton = {
                TextButton(onClick = {
                    val ids = selectedIds.value.toList()
                    when (selectedTab) {
                        0 -> vm.deleteTrips(ids)
                        1 -> vm.deleteDtcs(ids)
                        2 -> vm.deleteFuelRecords(ids)
                        3 -> vm.deleteMaintenanceRecords(ids)
                    }
                    selectedIds.value = emptySet()
                    showBulkDeleteConfirm = false
                    Toast.makeText(context, "Deleted selected records", Toast.LENGTH_SHORT).show()
                }) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBulkDeleteConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // View Details Dialog
    if (detailsItem != null) {
        DetailsDialog(item = detailsItem!!, dateFormat = dateFormat) { detailsItem = null }
    }

    // Edit Metadata Dialog (User metadata only)
    if (editItem != null) {
        EditMetadataDialog(item = editItem!!, vm = vm) { editItem = null }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TripList(
    trips: List<TripEntity>,
    selectedIds: Set<Long>,
    dateFormat: SimpleDateFormat,
    onSelect: (Long) -> Unit,
    onViewDetails: (TripEntity) -> Unit,
    onEdit: (TripEntity) -> Unit,
    onDelete: (TripEntity) -> Unit,
    onExport: (TripEntity) -> Unit
) {
    if (trips.isEmpty()) {
        EmptyState()
        return
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(trips, key = { it.id }) { trip ->
            val isSelected = selectedIds.contains(trip.id)
            var menuExpanded by remember { mutableStateOf(false) }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        onClick = {
                            if (selectedIds.isNotEmpty()) onSelect(trip.id) else onViewDetails(trip)
                        },
                        onLongClick = { onSelect(trip.id) }
                    ),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "Trip #${trip.id} • ${dateFormat.format(Date(trip.startTime))}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(text = "Distance: ${String.format(Locale.US, "%.2f", trip.distanceKm)} km • Fuel: ${String.format(Locale.US, "%.3f", trip.fuelConsumedLiters)} L (${String.format(Locale.US, "%.2f", trip.estimatedCostMad)} MAD)", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (trip.notes.isNotBlank()) {
                            Text(text = "Notes: ${trip.notes}", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                        }
                    }

                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = null)
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.view_details)) },
                                onClick = { menuExpanded = false; onViewDetails(trip) },
                                leadingIcon = { Icon(Icons.Default.Visibility, null) }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.edit)) },
                                onClick = { menuExpanded = false; onEdit(trip) },
                                leadingIcon = { Icon(Icons.Default.Edit, null) }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.export)) },
                                onClick = { menuExpanded = false; onExport(trip) },
                                leadingIcon = { Icon(Icons.Default.Share, null) }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) },
                                onClick = { menuExpanded = false; onDelete(trip) },
                                leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DtcHistoryList(
    dtcs: List<DtcEntity>,
    selectedIds: Set<Long>,
    dateFormat: SimpleDateFormat,
    onSelect: (Long) -> Unit,
    onViewDetails: (DtcEntity) -> Unit,
    onDelete: (DtcEntity) -> Unit,
    onExport: (DtcEntity) -> Unit
) {
    if (dtcs.isEmpty()) {
        EmptyState()
        return
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(dtcs, key = { it.id }) { dtc ->
            val isSelected = selectedIds.contains(dtc.id)
            var menuExpanded by remember { mutableStateOf(false) }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        onClick = {
                            if (selectedIds.isNotEmpty()) onSelect(dtc.id) else onViewDetails(dtc)
                        },
                        onLongClick = { onSelect(dtc.id) }
                    ),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "${dtc.code} • ${dtc.system}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(4.dp))
                        Text(text = dtc.description, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                        Text(text = dateFormat.format(Date(dtc.timestamp)), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = null)
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.view_details)) },
                                onClick = { menuExpanded = false; onViewDetails(dtc) },
                                leadingIcon = { Icon(Icons.Default.Visibility, null) }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.export)) },
                                onClick = { menuExpanded = false; onExport(dtc) },
                                leadingIcon = { Icon(Icons.Default.Share, null) }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) },
                                onClick = { menuExpanded = false; onDelete(dtc) },
                                leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FuelList(
    fuelRecords: List<FuelRecordEntity>,
    selectedIds: Set<Long>,
    dateFormat: SimpleDateFormat,
    onSelect: (Long) -> Unit,
    onViewDetails: (FuelRecordEntity) -> Unit,
    onEdit: (FuelRecordEntity) -> Unit,
    onDelete: (FuelRecordEntity) -> Unit,
    onExport: (FuelRecordEntity) -> Unit
) {
    if (fuelRecords.isEmpty()) {
        EmptyState()
        return
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(fuelRecords, key = { it.id }) { fuel ->
            val isSelected = selectedIds.contains(fuel.id)
            var menuExpanded by remember { mutableStateOf(false) }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        onClick = {
                            if (selectedIds.isNotEmpty()) onSelect(fuel.id) else onViewDetails(fuel)
                        },
                        onLongClick = { onSelect(fuel.id) }
                    ),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "${String.format(Locale.US, "%.3f", fuel.liters)} L • ${String.format(Locale.US, "%.2f", fuel.totalCostMad)} MAD", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(text = "Odometer: ${fuel.odometerKm} km • ${dateFormat.format(Date(fuel.timestamp))}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (fuel.notes.isNotBlank()) {
                            Text(text = "Notes: ${fuel.notes}", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                        }
                    }

                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = null)
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.view_details)) },
                                onClick = { menuExpanded = false; onViewDetails(fuel) },
                                leadingIcon = { Icon(Icons.Default.Visibility, null) }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.edit)) },
                                onClick = { menuExpanded = false; onEdit(fuel) },
                                leadingIcon = { Icon(Icons.Default.Edit, null) }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.export)) },
                                onClick = { menuExpanded = false; onExport(fuel) },
                                leadingIcon = { Icon(Icons.Default.Share, null) }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) },
                                onClick = { menuExpanded = false; onDelete(fuel) },
                                leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MaintenanceList(
    maintenanceRecords: List<MaintenanceRecordEntity>,
    selectedIds: Set<Long>,
    dateFormat: SimpleDateFormat,
    onSelect: (Long) -> Unit,
    onViewDetails: (MaintenanceRecordEntity) -> Unit,
    onEdit: (MaintenanceRecordEntity) -> Unit,
    onDelete: (MaintenanceRecordEntity) -> Unit,
    onExport: (MaintenanceRecordEntity) -> Unit
) {
    if (maintenanceRecords.isEmpty()) {
        EmptyState()
        return
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(maintenanceRecords, key = { it.id }) { maint ->
            val isSelected = selectedIds.contains(maint.id)
            var menuExpanded by remember { mutableStateOf(false) }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        onClick = {
                            if (selectedIds.isNotEmpty()) onSelect(maint.id) else onViewDetails(maint)
                        },
                        onLongClick = { onSelect(maint.id) }
                    ),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = maint.serviceType, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(text = "Cost: ${maint.costMad} MAD • Mileage: ${maint.mileageKm} km", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(text = dateFormat.format(Date(maint.timestamp)), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (maint.notes.isNotBlank()) {
                            Text(text = "Notes: ${maint.notes}", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                        }
                    }

                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = null)
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.view_details)) },
                                onClick = { menuExpanded = false; onViewDetails(maint) },
                                leadingIcon = { Icon(Icons.Default.Visibility, null) }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.edit)) },
                                onClick = { menuExpanded = false; onEdit(maint) },
                                leadingIcon = { Icon(Icons.Default.Edit, null) }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.export)) },
                                onClick = { menuExpanded = false; onExport(maint) },
                                leadingIcon = { Icon(Icons.Default.Share, null) }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) },
                                onClick = { menuExpanded = false; onDelete(maint) },
                                leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyState() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text = stringResource(R.string.empty_history), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
    }
}

@Composable
fun DetailsDialog(item: Any, dateFormat: SimpleDateFormat, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Details", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                when (item) {
                    is TripEntity -> {
                        Text("Trip ID: ${item.id}")
                        Text("Start: ${dateFormat.format(Date(item.startTime))}")
                        Text("Duration: ${item.durationSeconds} seconds")
                        Text("Distance: ${item.distanceKm} km")
                        Text("Avg Speed: ${item.avgSpeed} km/h")
                        Text("Max Speed: ${item.maxSpeed} km/h")
                        Text("Fuel Consumed: ${item.fuelConsumedLiters} L")
                        Text("Estimated Cost: ${item.estimatedCostMad} MAD")
                        if (item.notes.isNotBlank()) {
                            Text("Notes: ${item.notes}")
                        }
                    }
                    is DtcEntity -> {
                        Text("Code: ${item.code}", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                        Text("System: ${item.system}")
                        Text("Description: ${item.description}")
                        Text("Possible Causes: ${item.possibleCauses}")
                        Text("Recommended Inspection: ${item.recommendedInspection}")
                        Text("Timestamp: ${dateFormat.format(Date(item.timestamp))}")
                    }
                    is FuelRecordEntity -> {
                        Text("Record ID: ${item.id}")
                        Text("Timestamp: ${dateFormat.format(Date(item.timestamp))}")
                        Text("Liters: ${item.liters} L")
                        Text("Price / Liter: ${item.pricePerLiterMad} MAD")
                        Text("Total Cost: ${item.totalCostMad} MAD")
                        Text("Odometer: ${item.odometerKm} km")
                        if (item.notes.isNotBlank()) {
                            Text("Notes: ${item.notes}")
                        }
                    }
                    is MaintenanceRecordEntity -> {
                        Text("Record ID: ${item.id}")
                        Text("Timestamp: ${dateFormat.format(Date(item.timestamp))}")
                        Text("Service Type: ${item.serviceType}")
                        Text("Cost: ${item.costMad} MAD")
                        Text("Mileage: ${item.mileageKm} km")
                        if (item.notes.isNotBlank()) {
                            Text("Notes: ${item.notes}")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
fun EditMetadataDialog(item: Any, vm: MainViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var notesText by remember {
        mutableStateOf(
            when (item) {
                is TripEntity -> item.notes
                is FuelRecordEntity -> item.notes
                is MaintenanceRecordEntity -> item.notes
                else -> ""
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.edit_metadata), fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it },
                    label = { Text(stringResource(R.string.notes)) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when (item) {
                    is TripEntity -> {
                        vm.updateTrip(item.copy(notes = notesText))
                    }
                    is FuelRecordEntity -> {
                        vm.updateFuelRecord(item.copy(notes = notesText))
                    }
                    is MaintenanceRecordEntity -> {
                        vm.updateMaintenanceRecord(item.copy(notes = notesText))
                    }
                }
                onDismiss()
                Toast.makeText(context, "Updated successfully", Toast.LENGTH_SHORT).show()
            }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
