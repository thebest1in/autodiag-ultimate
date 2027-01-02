package com.autodiag.pro.utils

import android.content.Context
import android.os.Environment
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ExportManager {

    private fun sanitizeCsvField(field: String): String {
        var sanitized = field.replace("\"", "\"\"")
        if (sanitized.startsWith("=") || sanitized.startsWith("+") || sanitized.startsWith("-") || sanitized.startsWith("@")) {
            sanitized = "'$sanitized"
        }
        return "\"$sanitized\""
    }

    fun generateCsvExport(context: Context, filename: String, headers: List<String>, rows: List<List<String>>): File {
        val safeFilename = filename.replace("..", "").replace("/", "_")
        val file = File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), safeFilename)
        OutputStreamWriter(FileOutputStream(file), StandardCharsets.UTF_8).use { writer ->
            writer.append(headers.joinToString(",") { sanitizeCsvField(it) }).append("\n")
            for (row in rows) {
                writer.append(row.joinToString(",") { sanitizeCsvField(it) }).append("\n")
            }
        }
        return file
    }

    fun generateJsonExport(context: Context, filename: String, jsonContent: String): File {
        val safeFilename = filename.replace("..", "").replace("/", "_")
        val file = File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), safeFilename)
        FileOutputStream(file).use { fos ->
            fos.write(jsonContent.toByteArray(StandardCharsets.UTF_8))
        }
        return file
    }
}
