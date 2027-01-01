package com.autodiag.pro.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

class ConnectivityManager {
    private val adapter: BluetoothAdapter? = BluetoothAdapter.getDefaultAdapter()
    private var socket: BluetoothSocket? = null
    private var input: InputStream? = null
    private var output: OutputStream? = null

    @SuppressLint("MissingPermission")
    suspend fun connectBluetooth(device: BluetoothDevice): Boolean = withContext(Dispatchers.IO) {
        try {
            val uuid = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
            socket = device.createRfcommSocketToServiceRecord(uuid)
            socket?.connect()
            input = socket?.inputStream
            output = socket?.outputStream
            true
        } catch (e: Exception) {
            Log.e("ConnectivityManager", "Connection error", e)
            false
        }
    }

    suspend fun sendCommand(cmd: String): String = withContext(Dispatchers.IO) {
        try {
            val out = output ?: return@withContext "ERROR"
            val inp = input ?: return@withContext "ERROR"
            out.write((cmd + "\r").toByteArray())
            out.flush()
            val buf = ByteArray(1024)
            val sb = StringBuilder()
            val start = System.currentTimeMillis()
            while (System.currentTimeMillis() - start < 2000) {
                if (inp.available() > 0) {
                    val n = inp.read(buf)
                    if (n > 0) {
                        val s = String(buf, 0, n)
                        sb.append(s)
                        if (s.contains(">")) break
                    }
                }
            }
            sb.toString()
        } catch (e: Exception) {
            "ERROR"
        }
    }

    fun disconnect() {
        try {
            socket?.close()
        } catch (_: Exception) {}
        socket = null
        input = null
        output = null
    }
}
