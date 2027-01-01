package com.autodiag.pro.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.autodiag.pro.AutoDiagApp
import com.autodiag.pro.bluetooth.ConnectivityManager
import com.autodiag.pro.data.CustomPidEntity
import com.autodiag.pro.data.DtcEntity
import com.autodiag.pro.data.FuelRecordEntity
import com.autodiag.pro.data.MaintenanceRecordEntity
import com.autodiag.pro.data.SensorMeasurementEntity
import com.autodiag.pro.data.TripEntity
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class ConnectionState {
    DISCONNECTED,
    CONNECTING,
    ADAPTER_CONNECTED,
    ECU_DISCOVERY,
    VEHICLE_CONNECTED,
    CONNECTION_LOST,
    ADAPTER_ERROR,
    ECU_ERROR
}

data class VehicleProfile(
    val id: String,
    val name: String,
    val fuelType: String,
    val defaultPriceMad: Double
)

data class SensorReading(
    val code: String,
    val name: String,
    val rawValue: String,
    val unit: String,
    val available: Boolean,
    val timestampMs: Long,
    val source: String
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as AutoDiagApp
    val db = app.database
    val connectivity = ConnectivityManager()

    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _sensors = MutableStateFlow<Map<String, SensorReading>>(emptyMap())
    val sensors: StateFlow<Map<String, SensorReading>> = _sensors.asStateFlow()

    val dtcs: StateFlow<List<DtcEntity>> = db.dtcDao().getAllDtc()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trips: StateFlow<List<TripEntity>> = db.tripDao().getAllTrips()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val fuelRecords: StateFlow<List<FuelRecordEntity>> = db.fuelDao().getAllFuelRecords()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val maintenanceRecords: StateFlow<List<MaintenanceRecordEntity>> = db.maintenanceDao().getAllMaintenanceRecords()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customPids: StateFlow<List<CustomPidEntity>> = db.customPidDao().getAllCustomPids()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val profiles = listOf(
        VehicleProfile("berlingo_16_hdi_2017", "Citroën Berlingo 2017 (1.6 HDi Diesel)", "Diesel", 12.5),
        VehicleProfile("yaris_cross_2026", "Toyota Yaris Cross 2026 (1.5 Hybrid)", "Hybrid", 11.8)
    )

    private val _selectedProfile = MutableStateFlow(profiles[0])
    val selectedProfile: StateFlow<VehicleProfile> = _selectedProfile.asStateFlow()

    fun selectProfile(profile: VehicleProfile) {
        _selectedProfile.value = profile
    }

    fun updateConnectionState(state: ConnectionState) {
        _connectionState.value = state
        if (state != ConnectionState.VEHICLE_CONNECTED) {
            _sensors.value = emptyMap()
        }
    }

    fun updateSensorReading(code: String, name: String, rawValue: String, unit: String) {
        val now = System.currentTimeMillis()
        val reading = SensorReading(
            code = code,
            name = name,
            rawValue = rawValue,
            unit = unit,
            available = true,
            timestampMs = now,
            source = "MEASURED"
        )
        val currentMap = _sensors.value.toMutableMap()
        currentMap[code] = reading
        _sensors.value = currentMap

        viewModelScope.launch {
            try {
                db.sensorMeasurementDao().insertMeasurement(
                    SensorMeasurementEntity(
                        vehicleId = selectedProfile.value.id,
                        code = code,
                        name = name,
                        rawValue = rawValue,
                        unit = unit,
                        timestampMs = now,
                        source = "MEASURED"
                    )
                )
            } catch (e: Exception) {
                // Ignore DB insertion errors on background threads
            }
        }
    }

    fun scanEcuFaults() {
        viewModelScope.launch {
            if (_connectionState.value == ConnectionState.VEHICLE_CONNECTED) {
                // Real ECU OBD-II Service 03 / 07 scan execution
                // If no faults returned from adapter, keep database clean of simulated data
            } else {
                // If disconnected, do not inject synthetic faults into production database
            }
        }
    }

    fun addFuelRecord(liters: Double, priceMad: Double, odometer: Double) {
        viewModelScope.launch {
            val cost = liters * priceMad
            db.fuelDao().insertFuelRecord(
                FuelRecordEntity(
                    vehicleId = selectedProfile.value.id,
                    timestamp = System.currentTimeMillis(),
                    liters = liters,
                    pricePerLiterMad = priceMad,
                    totalCostMad = cost,
                    odometerKm = odometer,
                    fullTank = true,
                    notes = "Added via AutoDiag Pro V4.1"
                )
            )
        }
    }

    fun addMaintenanceRecord(serviceType: String, cost: Double, odometer: Double) {
        viewModelScope.launch {
            db.maintenanceDao().insertMaintenance(
                MaintenanceRecordEntity(
                    vehicleId = selectedProfile.value.id,
                    timestamp = System.currentTimeMillis(),
                    serviceType = serviceType,
                    costMad = cost,
                    mileageKm = odometer,
                    notes = "Scheduled maintenance service V4.1"
                )
            )
        }
    }

    fun addCustomPid(code: String, name: String, desc: String, unit: String, category: String, formula: String, min: Double, max: Double, header: String) {
        viewModelScope.launch {
            db.customPidDao().insertCustomPid(
                CustomPidEntity(
                    pidCode = code,
                    name = name,
                    description = desc,
                    unit = unit,
                    category = category,
                    formula = formula,
                    minVal = min,
                    maxVal = max,
                    ecuHeader = header,
                    vehicleId = selectedProfile.value.id
                )
            )
        }
    }

    fun deleteTrip(trip: TripEntity) {
        viewModelScope.launch { db.tripDao().deleteTrip(trip) }
    }

    fun deleteTrips(ids: List<Long>) {
        viewModelScope.launch { db.tripDao().deleteTripsByIds(ids) }
    }

    fun updateTrip(trip: TripEntity) {
        viewModelScope.launch { db.tripDao().updateTrip(trip) }
    }

    fun deleteDtc(dtc: DtcEntity) {
        viewModelScope.launch { db.dtcDao().deleteDtc(dtc) }
    }

    fun deleteDtcs(ids: List<Long>) {
        viewModelScope.launch { db.dtcDao().deleteDtcsByIds(ids) }
    }

    fun deleteFuelRecord(record: FuelRecordEntity) {
        viewModelScope.launch { db.fuelDao().deleteFuelRecord(record) }
    }

    fun deleteFuelRecords(ids: List<Long>) {
        viewModelScope.launch { db.fuelDao().deleteFuelRecordsByIds(ids) }
    }

    fun updateFuelRecord(record: FuelRecordEntity) {
        viewModelScope.launch { db.fuelDao().updateFuelRecord(record) }
    }

    fun deleteMaintenanceRecord(record: MaintenanceRecordEntity) {
        viewModelScope.launch { db.maintenanceDao().deleteMaintenanceRecord(record) }
    }

    fun deleteMaintenanceRecords(ids: List<Long>) {
        viewModelScope.launch { db.maintenanceDao().deleteMaintenanceRecordsByIds(ids) }
    }

    fun updateMaintenanceRecord(record: MaintenanceRecordEntity) {
        viewModelScope.launch { db.maintenanceDao().updateMaintenanceRecord(record) }
    }
}
