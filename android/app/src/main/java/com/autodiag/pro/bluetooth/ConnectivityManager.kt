package com.autodiag.pro.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.UUID

enum class ConnectionStage {
    IDLE,
    BLUETOOTH_PERMISSION,
    BLUETOOTH_SOCKET,
    ELM327_INIT,
    PROTOCOL_DETECTION,
    ECU_HANDSHAKE,
    CAPABILITY_DISCOVERY,
    LIVE_POLLING,
    CONNECTED,
    FAILED
}

enum class AdapterTransport {
    BLUETOOTH_CLASSIC_RFCOMM,
    BLUETOOTH_LE_GATT,
    WIFI_TCP
}

class ConnectivityManager {
    private val adapter: BluetoothAdapter? = try {
        BluetoothAdapter.getDefaultAdapter()
    } catch (e: Exception) {
        null
    }
    private var rfcommSocket: BluetoothSocket? = null
    private var tcpSocket: Socket? = null
    private var input: InputStream? = null
    private var output: OutputStream? = null

    private val _diagnosticLogs = mutableListOf<String>()
    val diagnosticLogs: List<String> get() = _diagnosticLogs

    private fun log(msg: String) {
        val entry = "[${System.currentTimeMillis()}] $msg"
        Log.d("ConnectivityManager", entry)
        _diagnosticLogs.add(entry)
    }

    @SuppressLint("MissingPermission")
    fun getPairedDevices(): Set<BluetoothDevice> {
        return try {
            adapter?.bondedDevices ?: emptySet()
        } catch (e: SecurityException) {
            log("SecurityException getting paired devices (Permission missing): ${e.message}")
            emptySet()
        } catch (e: Exception) {
            log("Exception getting paired devices: ${e.message}")
            emptySet()
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun connect(device: BluetoothDevice, protocolCode: String = "6"): Boolean = withContext(Dispatchers.IO) {
        _diagnosticLogs.clear()
        log("Starting Bluetooth Classic RFCOMM connection workflow to device ${device.name ?: "Unknown"} (${device.address}) with protocol ATSP$protocolCode")

        try {
            try {
                adapter?.cancelDiscovery()
            } catch (e: SecurityException) {
                log("SecurityException cancelling discovery: ${e.message}")
            } catch (e: Exception) {
                log("Exception cancelling discovery: ${e.message}")
            }

            val uuid = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
            
            log("Stage: BLUETOOTH_SOCKET - Creating RFCOMM socket")
            rfcommSocket = try {
                device.createRfcommSocketToServiceRecord(uuid)
            } catch (e: SecurityException) {
                log("SecurityException creating RFCOMM socket: ${e.message}")
                null
            } catch (e: IOException) {
                log("IOException creating RFCOMM socket: ${e.message}")
                null
            } catch (e: Exception) {
                log("Exception creating RFCOMM socket: ${e.message}")
                null
            }

            if (rfcommSocket == null) {
                log("Stage: FAILED - RFCOMM socket creation failed")
                return@withContext false
            }
            
            try {
                withTimeout(12000) {
                    rfcommSocket?.connect()
                }
            } catch (e: SecurityException) {
                log("SecurityException connecting socket: ${e.message}")
                disconnect()
                return@withContext false
            } catch (e: IOException) {
                log("IOException connecting socket: ${e.message}")
                disconnect()
                return@withContext false
            } catch (e: Exception) {
                log("Exception connecting socket: ${e.message}")
                disconnect()
                return@withContext false
            }
            
            input = rfcommSocket?.inputStream
            output = rfcommSocket?.outputStream
            log("Stage: BLUETOOTH_SOCKET - Connected successfully to RFCOMM socket")

            performElmInitialization(protocolCode)
        } catch (e: Exception) {
            log("Connection error exception: ${e.message}")
            disconnect()
            false
        }
    }

    suspend fun connectWifi(host: String, port: Int = 35000, protocolCode: String = "6"): Boolean = withContext(Dispatchers.IO) {
        _diagnosticLogs.clear()
        log("Starting Wi-Fi TCP connection workflow to $host:$port with protocol ATSP$protocolCode")

        try {
            tcpSocket = Socket()
            withTimeout(10000) {
                tcpSocket?.connect(InetSocketAddress(host, port), 8000)
            }
            input = tcpSocket?.inputStream
            output = tcpSocket?.outputStream
            log("Stage: WIFI_TCP_SOCKET - Connected successfully via TCP")

            performElmInitialization(protocolCode)
        } catch (e: Exception) {
            log("Wi-Fi TCP connection error: ${e.message}")
            disconnect()
            false
        }
    }

    private suspend fun performElmInitialization(protocolCode: String): Boolean {
        // ELM327 Initialization sequence
        log("Stage: ELM327_INIT - Sending initialization commands (ATZ, ATE0, ATL0, ATS0, ATH1)")
        sendCommand("ATZ")
        Thread.sleep(600)
        sendCommand("ATE0") // Echo off
        sendCommand("ATL0") // Linefeeds off
        sendCommand("ATS0") // Spaces off
        sendCommand("ATH1") // Headers on (crucial for Berlingo multi-ECU CAN)

        // Protocol setting (ATSP6 for ISO 15765-4 CAN 11/500 or ATSP0 for Auto)
        log("Stage: PROTOCOL_DETECTION - Setting protocol to ATSP$protocolCode")
        val protoResp = sendCommand("ATSP$protocolCode")
        log("Protocol response: $protoResp")

        // ECU Handshake (Mode 01 PID 00 or PID 01)
        log("Stage: ECU_HANDSHAKE - Querying ECU with 0100 / 0101")
        val handshakeResp = sendCommand("0100")
        log("Handshake response: $handshakeResp")

        if (handshakeResp.contains("41 00") || handshakeResp.contains("4100") || handshakeResp.contains("41 01") || handshakeResp.contains("4101") || handshakeResp.contains("SEARCHING")) {
            log("Stage: CONNECTED - Valid ECU response received. Vehicle connected successfully.")
            return true
        } else {
            log("Stage: FAILED - No valid ECU response received. Response: $handshakeResp")
            disconnect()
            return false
        }
    }

    suspend fun sendCommand(cmd: String): String = withContext(Dispatchers.IO) {
        val out = output ?: return@withContext "ERROR: NOT CONNECTED"
        val inp = input ?: return@withContext "ERROR: NOT CONNECTED"
        try {
            val fullCmd = "$cmd\r"
            log("TX: $cmd")
            out.write(fullCmd.toByteArray(Charsets.US_ASCII))
            out.flush()

            val sb = StringBuilder()
            val buf = ByteArray(1024)
            withTimeout(3000) {
                while (true) {
                    val n = inp.read(buf)
                    if (n > 0) {
                        val s = String(buf, 0, n, Charsets.US_ASCII)
                        sb.append(s)
                        if (s.contains(">")) break
                    }
                }
            }
            val resp = sb.toString().replace("\r", "").replace("\n", " ").trim()
            log("RX: $resp")
            resp
        } catch (e: Exception) {
            log("Command error for $cmd: ${e.message}")
            "ERROR: ${e.message}"
        }
    }

    fun disconnect() {
        log("Disconnecting ELM327 session")
        try {
            rfcommSocket?.close()
        } catch (_: Exception) {}
        try {
            tcpSocket?.close()
        } catch (_: Exception) {}
        rfcommSocket = null
        tcpSocket = null
        input = null
        output = null
    }
}
