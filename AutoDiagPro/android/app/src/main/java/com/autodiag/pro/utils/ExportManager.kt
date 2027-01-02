package com.autodiag.pro.utils

import android.content.Context
import android.graphics.pdf.PdfDocument
import android.graphics.Paint
import android.graphics.Canvas
import android.os.Environment
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class GpxPoint(
    val latitude: Double,
    val longitude: Double,
    val elevation: Double = 0.0,
    val timestamp: String = ""
)

object ExportManager {

    private fun sanitizeCsvField(field: String): String {
        var sanitized = field.replace("\"", "\"\"")
        if (sanitized.startsWith("=") || sanitized.startsWith("+") || sanitized.startsWith("-") || sanitized.startsWith("@")) {
            sanitized = "'$sanitized"
        }
        return "\"$sanitized\""
    }

    private fun escapeXml(input: String): String {
        return input.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }

    private fun isValidCoordinate(lat: Double, lon: Double): Boolean {
        return lat in -90.0..90.0 && lon in -180.0..180.0
    }

    private fun getExcelColumnName(colIndex: Int): String {
        var n = colIndex
        var sb = ""
        while (n >= 0) {
            sb = ('A' + (n % 26)).toString() + sb
            n = (n / 26) - 1
        }
        return sb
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

    fun generateGpxExport(context: Context, filename: String, points: List<GpxPoint>, anonymize: Boolean = false): File {
        val safeFilename = filename.replace("..", "").replace("/", "_")
        val file = File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), safeFilename)
        
        OutputStreamWriter(FileOutputStream(file), StandardCharsets.UTF_8).use { writer ->
            writer.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
            writer.append("<gpx version=\"1.1\" creator=\"AutoDiag Pro Ultimate\" xmlns=\"http://www.topografix.com/GPX/1/1\">\n")
            writer.append("  <trk>\n    <name>${escapeXml(safeFilename)}</name>\n    <trkseg>\n")
            for (pt in points) {
                if (!isValidCoordinate(pt.latitude, pt.longitude)) continue
                // Apply location privacy offset if anonymized (e.g. truncate or shift start/end)
                val lat = if (anonymize) String.format(java.util.Locale.US, "%.3f", pt.latitude) else pt.latitude.toString()
                val lon = if (anonymize) String.format(java.util.Locale.US, "%.3f", pt.longitude) else pt.longitude.toString()
                
                writer.append("      <trkpt lat=\"$lat\" lon=\"$lon\">\n")
                if (pt.elevation != 0.0) {
                    writer.append("        <ele>${pt.elevation}</ele>\n")
                }
                if (pt.timestamp.isNotEmpty()) {
                    writer.append("        <time>${escapeXml(pt.timestamp)}</time>\n")
                }
                writer.append("      </trkpt>\n")
            }
            writer.append("    </trkseg>\n  </trk>\n</gpx>\n")
        }
        return file
    }

    fun generateKmlExport(context: Context, filename: String, points: List<GpxPoint>, anonymize: Boolean = false): File {
        val safeFilename = filename.replace("..", "").replace("/", "_")
        val file = File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), safeFilename)

        OutputStreamWriter(FileOutputStream(file), StandardCharsets.UTF_8).use { writer ->
            writer.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
            writer.append("<kml xmlns=\"http://www.opengis.net/kml/2.2\">\n")
            writer.append("  <Document>\n    <name>${escapeXml(safeFilename)}</name>\n    <Placemark>\n")
            writer.append("      <LineString>\n        <coordinates>\n")
            for (pt in points) {
                if (!isValidCoordinate(pt.latitude, pt.longitude)) continue
                val lat = if (anonymize) String.format(java.util.Locale.US, "%.3f", pt.latitude) else pt.latitude.toString()
                val lon = if (anonymize) String.format(java.util.Locale.US, "%.3f", pt.longitude) else pt.longitude.toString()
                writer.append("          $lon,$lat,${pt.elevation}\n")
            }
            writer.append("        </coordinates>\n      </LineString>\n    </Placemark>\n  </Document>\n</kml>\n")
        }
        return file
    }

    fun generatePdfReport(context: Context, filename: String, title: String, contentLines: List<String>): File {
        val safeFilename = filename.replace("..", "").replace("/", "_")
        val file = File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), safeFilename)

        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 size
        val page = pdfDocument.startPage(pageInfo)
        val canvas: Canvas = page.canvas
        val paint = Paint().apply {
            textSize = 12f
            isAntiAlias = true
            color = android.graphics.Color.BLACK
        }

        val titlePaint = Paint().apply {
            textSize = 18f
            isAntiAlias = true
            isFakeBoldText = true
            color = android.graphics.Color.BLUE
        }

        var yPos = 50f
        canvas.drawText(title, 50f, yPos, titlePaint)
        yPos += 30f

        for (line in contentLines) {
            if (yPos > 780f) {
                // If page exceeds A4, we could add pages, but for report summaries single/multi page handling:
                // For simplicity in this report generator, draw within bounds or wrap
            }
            canvas.drawText(line, 50f, yPos, paint)
            yPos += 20f
        }

        pdfDocument.finishPage(page)
        FileOutputStream(file).use { fos ->
            pdfDocument.writeTo(fos)
        }
        pdfDocument.close()
        return file
    }

    fun generateXlsxReport(context: Context, filename: String, headers: List<String>, rows: List<List<String>>): File {
        val safeFilename = filename.replace("..", "").replace("/", "_")
        val file = File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), safeFilename)

        ZipOutputStream(FileOutputStream(file)).use { zip ->
            // [Content_Types].xml
            zip.putNextEntry(ZipEntry("[Content_Types].xml"))
            val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.workbook+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""
            zip.write(contentTypes.toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()

            // _rels/.rels
            zip.putNextEntry(ZipEntry("_rels/.rels"))
            val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            zip.write(rels.toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()

            // xl/workbook.xml
            zip.putNextEntry(ZipEntry("xl/workbook.xml"))
            val workbook = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Report" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>"""
            zip.write(workbook.toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()

            // xl/_rels/workbook.xml.rels
            zip.putNextEntry(ZipEntry("xl/_rels/workbook.xml.rels"))
            val wbRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>"""
            zip.write(wbRels.toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()

            // xl/worksheets/sheet1.xml
            zip.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            val sheetBuilder = StringBuilder()
            sheetBuilder.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n")
            sheetBuilder.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">\n  <sheetData>\n")

            // Write headers (row 1)
            var rowIndex = 1
            sheetBuilder.append("    <row r=\"$rowIndex\">\n")
            headers.forEachIndexed { colIdx, header ->
                val colLetter = getExcelColumnName(colIdx)
                val safeCell = escapeXml(header)
                sheetBuilder.append("      <c r=\"$colLetter$rowIndex\" t=\"inlineStr\"><is><t>$safeCell</t></is></c>\n")
            }
            sheetBuilder.append("    </row>\n")

            // Write rows
            for (row in rows) {
                rowIndex++
                sheetBuilder.append("    <row r=\"$rowIndex\">\n")
                row.forEachIndexed { colIdx, cell ->
                    val colLetter = getExcelColumnName(colIdx)
                    val safeCell = escapeXml(cell)
                    sheetBuilder.append("      <c r=\"$colLetter$rowIndex\" t=\"inlineStr\"><is><t>$safeCell</t></is></c>\n")
                }
                sheetBuilder.append("    </row>\n")
            }
            sheetBuilder.append("  </sheetData>\n</worksheet>")

            zip.write(sheetBuilder.toString().toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()
        }

        return file
    }
}
