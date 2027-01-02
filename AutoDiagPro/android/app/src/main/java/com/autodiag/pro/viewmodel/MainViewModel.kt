package com.autodiag.pro.viewmodel

import android.annotation.SuppressLint
import android.os.SystemClock
import com.autodiag.pro.utils.VehiclePowerState
import android.app.Application
import android.bluetooth.BluetoothDevice
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.autodiag.pro.AutoDiagApp
import com.autodiag.pro.BuildConfig
import com.autodiag.pro.bluetooth.ConnectivityManager
import com.autodiag.pro.data.CustomPidEntity
import com.autodiag.pro.data.DtcEntity
import com.autodiag.pro.data.FuelRecordEntity
import com.autodiag.pro.data.MaintenanceRecordEntity
import com.autodiag.pro.data.SensorMeasurementEntity
import com.autodiag.pro.data.TripEntity
import com.autodiag.pro.utils.Elm327Parser
import com.autodiag.pro.utils.AdapterPowerManager
import com.autodiag.pro.utils.ProfessionalDiagnosticsManager
import com.autodiag.pro.utils.DtcType
import com.autodiag.pro.utils.TripCalculator
import com.autodiag.pro.utils.TripSample
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Locale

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

enum class ScanState {
    NOT_SCANNED,
    SCANNING,
    SUCCESS_ZERO_FAULTS,
    SUCCESS_WITH_FAULTS,
    FAILED_TIMEOUT_OR_NODATA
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
    val adapterPowerManager = AdapterPowerManager(application)

    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _scanState = MutableStateFlow(ScanState.NOT_SCANNED)
    val scanState: StateFlow<ScanState> = _scanState.asStateFlow()

    private val _sensors = MutableStateFlow<Map<String, SensorReading>>(emptyMap())
    val sensors: StateFlow<Map<String, SensorReading>> = _sensors.asStateFlow()

    private val _connectionLogs = MutableStateFlow<List<String>>(emptyList())
    val connectionLogs: StateFlow<List<String>> = _connectionLogs.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _recordingDurationMs = MutableStateFlow(0L)
    val recordingDurationMs: StateFlow<Long> = _recordingDurationMs.asStateFlow()

    private val _recordedSampleCount = MutableStateFlow(0)
    val recordedSampleCount: StateFlow<Int> = _recordedSampleCount.asStateFlow()

    private val _isPollingSuspended = MutableStateFlow(false)
    val isPollingSuspended: StateFlow<Boolean> = _isPollingSuspended.asStateFlow()

    private var pollingJob: Job? = null
    private var recordingJob: Job? = null
    private var recordingStartTime = 0L
    private val recordedSamples = mutableListOf<TripSample>()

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

    @SuppressLint("MissingPermission")
    fun connectToDevice(device: BluetoothDevice, protocolCode: String = "6") {
        viewModelScope.launch {
            adapterPowerManager.reset()
            _connectionState.value = ConnectionState.CONNECTING
            _connectionLogs.value = listOf("Initiating connection to ${device.name} (${device.address})...")

            val success = connectivity.connect(device, protocolCode)
            _connectionLogs.value = connectivity.diagnosticLogs.toList()

            if (success) {
                _connectionState.value = ConnectionState.VEHICLE_CONNECTED
                startLivePolling()
            } else {
                _connectionState.value = ConnectionState.ECU_ERROR
            }
        }
    }

    fun disconnect() {
        viewModelScope.launch {
            stopRecording()
            pollingJob?.cancel()
            pollingJob = null
            _isPollingSuspended.value = false
            adapterPowerManager.reset()
            connectivity.disconnect()
            _connectionState.value = ConnectionState.DISCONNECTED
            _sensors.value = emptyMap()
            _connectionLogs.value = connectivity.diagnosticLogs.toList()
        }
    }

    fun resumePolling() {
        if (_connectionState.value == ConnectionState.VEHICLE_CONNECTED && _isPollingSuspended.value) {
            _isPollingSuspended.value = false
            adapterPowerManager.setEngineOffDiagnosticsAllowed(true)
            startLivePolling()
        }
    }

    fun startRecording() {
        if (_isRecording.value) return
        _isRecording.value = true
        recordingStartTime = System.currentTimeMillis()
        _recordedSampleCount.value = 0
        recordedSamples.clear()
        recordingJob = viewModelScope.launch(Dispatchers.IO) {
            while (_isRecording.value) {
                _recordingDurationMs.value = System.currentTimeMillis() - recordingStartTime
                delay(1000)
            }
        }
    }

    fun stopRecording() {
        if (!_isRecording.value) return
        _isRecording.value = false
        recordingJob?.cancel()
        recordingJob = null
        
        val endTime = System.currentTimeMillis()
        val stats = TripCalculator.calculateTrip(recordingStartTime, endTime, recordedSamples, selectedProfile.value.defaultPriceMad)

        viewModelScope.launch {
            try {
                db.tripDao().insertTrip(
                    TripEntity(
                        startTime = recordingStartTime,
                        durationSeconds = stats.durationSeconds,
                        distanceKm = stats.distanceKm,
                        avgSpeed = stats.avgSpeedKmH,
                        maxSpeed = stats.maxSpeedKmH,
                        fuelConsumedLiters = stats.fuelConsumedLiters,
                        estimatedCostMad = stats.estimatedCostMad,
                        notes = "Recorded session v${BuildConfig.VERSION_NAME} (${recordedSamples.size} samples, ${stats.fuelEstimationType})"
                    )
                )
            } catch (_: Exception) {}
        }
    }

    private fun startLivePolling() {
        pollingJob?.cancel()
        _isPollingSuspended.value = false
        pollingJob = viewModelScope.launch(Dispatchers.IO) {
            var cycleCount = 0
            while (_connectionState.value == ConnectionState.VEHICLE_CONNECTED && !_isPollingSuspended.value) {
                try {
                    val now = System.currentTimeMillis()
                    cycleCount++

                    // 1. Critical High-Frequency Driving PIDs (Polled every cycle)
                    // Vehicle Speed (010D)
                    val speedResp = connectivity.sendCommand("010D")
                    val speedAcqTime = SystemClock.elapsedRealtime()
                    val speedVal = Elm327Parser.parseVehicleSpeed(speedResp)
                    if (speedVal != null) {
                        updateSensorReading("010D", "Vehicle Speed", String.format(Locale.US, "%.1f", speedVal), "km/h")
                        adapterPowerManager.evaluateTelemetry(null, null, speedVal.toFloat(), true, null, speedAcqTime)
                    }

                    // Engine RPM (010C)
                    val rpmResp = connectivity.sendCommand("010C")
                    val rpmAcqTime = SystemClock.elapsedRealtime()
                    val rpmVal = Elm327Parser.parseRpm(rpmResp)
                    if (rpmVal != null) {
                        updateSensorReading("010C", "Engine RPM", String.format(Locale.US, "%.0f", rpmVal), "rpm")
                        adapterPowerManager.evaluateTelemetry(rpmVal.toFloat(), null, null, true, null, rpmAcqTime)
                    }

                    // Fuel Rate (015E)
                    val fuelRateResp = connectivity.sendCommand("015E")
                    val fuelRateVal = Elm327Parser.parseFuelRate(fuelRateResp)
                    if (fuelRateVal != null) {
                        updateSensorReading("015E", "Fuel Rate", String.format(Locale.US, "%.2f", fuelRateVal), "L/h")
                    }

                    // 2. Secondary PIDs (Polled on interleaved cycles to optimize bandwidth and refresh rate)
                    if (cycleCount % 2 == 0) {
                        // Coolant Temperature (0105)
                        val coolResp = connectivity.sendCommand("0105")
                        val coolVal = Elm327Parser.parseCoolantTemp(coolResp)
                        if (coolVal != null) {
                            updateSensorReading("0105", "Coolant Temp", String.format(Locale.US, "%.1f", coolVal), "°C")
                        }

                        // Engine Load (0104)
                        val loadResp = connectivity.sendCommand("0104")
                        val loadVal = Elm327Parser.parseEngineLoad(loadResp)
                        if (loadVal != null) {
                            updateSensorReading("0104", "Engine Load", String.format(Locale.US, "%.2f", loadVal), "%")
                        }
                    }

                    if (cycleCount % 3 == 0) {
                        // Intake Manifold Pressure (010B)
                        val mapResp = connectivity.sendCommand("010B")
                        val mapVal = Elm327Parser.parseIntakeManifoldPressure(mapResp)
                        if (mapVal != null) {
                            updateSensorReading("010B", "Intake Manifold Pressure", String.format(Locale.US, "%.1f", mapVal), "kPa")
                        }

                        // ECU Control Module Voltage (0142)
                        val ecuVoltResp = connectivity.sendCommand("0142")
                        val ecuVoltAcqTime = SystemClock.elapsedRealtime()
                        val ecuVoltVal = Elm327Parser.parseControlModuleVoltage(ecuVoltResp)
                        if (ecuVoltVal != null) {
                            updateSensorReading("0142", "ECU Control Voltage", String.format(Locale.US, "%.2f", ecuVoltVal), "V")
                            adapterPowerManager.evaluateEcuVoltage(ecuVoltVal.toFloat(), ecuVoltAcqTime)
                            adapterPowerManager.evaluateTelemetry(null, ecuVoltVal.toFloat(), null, true, null, ecuVoltAcqTime)
                        }

                        // Adapter Supply Voltage (ATRV)
                        val atrvResp = connectivity.sendCommand("ATRV")
                        val voltAcqTime = SystemClock.elapsedRealtime()
                        val atrvVal = Elm327Parser.parseAdapterVoltage(atrvResp)
                        if (atrvVal != null) {
                            updateSensorReading("ATRV", "Adapter Supply Voltage", String.format(Locale.US, "%.2f", atrvVal), "V")
                            adapterPowerManager.evaluateAdapterVoltage(atrvVal.toFloat(), voltAcqTime)
                        }
                    }

                    // If recording, aggregate a sample for TripCalculator
                    if (_isRecording.value) {
                        val currentSensors = _sensors.value
                        val curSpeed = currentSensors["010D"]?.rawValue?.toDoubleOrNull()
                        val curFuelRate = currentSensors["015E"]?.rawValue?.toDoubleOrNull()
                        val curRpm = currentSensors["010C"]?.rawValue?.toDoubleOrNull()
                        val curLoad = currentSensors["0104"]?.rawValue?.toDoubleOrNull()
                        recordedSamples.add(TripSample(now, curSpeed, curFuelRate, curRpm, curLoad))
                    }

                    // Check for stale sensors (> 4000ms old) and mark unavailable
                    val currentMap = _sensors.value.toMutableMap()
                    var changed = false
                    for ((code, reading) in currentMap) {
                        if (reading.available && (now - reading.timestampMs > 4000)) {
                            currentMap[code] = reading.copy(available = false)
                            changed = true
                        }
                    }
                    if (changed) {
                        _sensors.value = currentMap
                    }

                    // Evaluate power state and battery protection
                    val currentState = adapterPowerManager.powerState.value
                    if (adapterPowerManager.shouldStopPolling(currentState)) {
                        val curRpm = _sensors.value["010C"]?.rawValue?.toFloatOrNull() ?: 0f
                        val curSpeed = _sensors.value["010D"]?.rawValue?.toFloatOrNull() ?: 0f
                        val isEngineActive = curRpm > 300f || curSpeed > 2.0f

                        if (currentState == VehiclePowerState.LOW_BATTERY_WARNING && isEngineActive) {
                            _connectionLogs.value = _connectionLogs.value + "Low battery warning while driving: active driving telemetry preserved."
                        } else {
                            _isPollingSuspended.value = true
                            _connectionLogs.value = _connectionLogs.value + "Polling suspended by AdapterPowerManager: $currentState"
                            break
                        }
                    }

                } catch (e: Exception) {
                    // Polling error handling
                }
                delay(500) // Optimized polling interval (~2 Hz)
            }
        }
    }

    fun scanEcuFaults() {
        viewModelScope.launch {
            if (_connectionState.value != ConnectionState.VEHICLE_CONNECTED) {
                _scanState.value = ScanState.FAILED_TIMEOUT_OR_NODATA
                return@launch
            }

            _scanState.value = ScanState.SCANNING
            try {
                val resp03 = connectivity.sendCommand("03")
                if (resp03.contains("NO DATA") || resp03.contains("ERROR")) {
                    _scanState.value = ScanState.FAILED_TIMEOUT_OR_NODATA
                    return@launch
                }

                val dtcItems = ProfessionalDiagnosticsManager.decodeDtcs(resp03.toByteArray(Charsets.US_ASCII), DtcType.STORED)
                if (dtcItems.isEmpty()) {
                    _scanState.value = ScanState.SUCCESS_ZERO_FAULTS
                } else {
                    _scanState.value = ScanState.SUCCESS_WITH_FAULTS
                    for (item in dtcItems) {
                        db.dtcDao().insertDtc(
                            DtcEntity(
                                code = item.code,
                                system = item.system,
                                description = item.description,
                                possibleCauses = item.possibleCauses.joinToString(", "),
                                recommendedInspection = item.recommendation,
                                timestamp = System.currentTimeMillis()
                            )
                        )
                    }
                }
            } catch (e: Exception) {
                _scanState.value = ScanState.FAILED_TIMEOUT_OR_NODATA
            }
        }
    }

    fun updateConnectionState(state: ConnectionState) {
        _connectionState.value = state
        if (state != ConnectionState.VEHICLE_CONNECTED) {
            pollingJob?.cancel()
            pollingJob = null
            _isPollingSuspended.value = false
            adapterPowerManager.reset()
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

        if (_isRecording.value) {
            _recordedSampleCount.value = _recordedSampleCount.value + 1
        }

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
            } catch (e: Exception) {}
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
                    notes = "Added via AutoDiag Pro v${BuildConfig.VERSION_NAME}"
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
                    notes = "Scheduled maintenance service v${BuildConfig.VERSION_NAME}"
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
