package com.autodiag.pro.utils

import android.content.Context
import android.os.Environment
import java.io.File
import java.io.FileWriter
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipOutputStream
import java.util.zip.ZipEntry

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
        FileWriter(file, StandardCharsets.UTF_8).use { writer ->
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
        file.writeText(jsonContent, StandardCharsets.UTF_8)
        return file
    }

    fun generateGpxExport(context: Context, filename: String, points: List<Triple<Double, Double, Long>>, anonymizeGpx: Boolean = true): File {
        val safeFilename = filename.replace("..", "").replace("/", "_")
        val file = File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), safeFilename)
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        sb.append("<gpx version=\"1.0\" creator=\"AutoDiag Pro Ultimate\">\n")
        sb.append("<trk><trkseg>\n")
        if (!anonymizeGpx) {
            for (pt in points) {
                if (pt.first in -90.0..90.0 && pt.second in -180.0..180.0) {
                    sb.append("<trkpt lat=\"${pt.first}\" lon=\"${pt.second}\"><time>${java.time.Instant.ofEpochMilli(pt.third)}</time></trkpt>\n")
                }
            }
        } else {
            sb.append("<!-- GPS coordinates redacted for privacy -->\n")
        }
        sb.append("</trkseg></trk>\n")
        sb.append("</gpx>")
        file.writeText(sb.toString(), StandardCharsets.UTF_8)
        return file
    }

    fun generateKmlExport(context: Context, filename: String, points: List<Triple<Double, Double, Long>>, anonymizeGpx: Boolean = true): File {
        val safeFilename = filename.replace("..", "").replace("/", "_")
        val file = File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), safeFilename)
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        sb.append("<kml xmlns=\"http://www.opengis.net/kml/2.2\">\n")
        sb.append("<Document><Placemark><LineString><coordinates>\n")
        if (!anonymizeGpx) {
            for (pt in points) {
                if (pt.first in -90.0..90.0 && pt.second in -180.0..180.0) {
                    sb.append("${pt.second},${pt.first},0 ")
                }
            }
        } else {
            sb.append("<!-- Coordinates redacted -->")
        }
        sb.append("</coordinates></LineString></Placemark></Document>\n")
        sb.append("</kml>")
        file.writeText(sb.toString(), StandardCharsets.UTF_8)
        return file
    }

    fun generatePdfReport(context: Context, title: String, content: String): File {
        val file = File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), "AutoDiag_Vehicle_Report.pdf")
        val escapedTitle = title.replace("(", "").replace(")", "")
        val escapedContent = content.replace("(", "").replace(")", "").take(800)
        val pdfStream = """
            %PDF-1.7
            1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj
            2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj
            3 0 obj << /Type /Page /Parent 2 0 R /Resources << /Font << /F1 4 0 R >> >> /MediaBox [0 0 595 842] /Contents 5 0 R >> endobj
            4 0 obj << /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold >> endobj
            5 0 obj << /Length 150 >> stream
            BT
            /F1 20 Tf
            50 780 Td
            ($escapedTitle) Tj
            0 -30 Td
            /F1 12 Tf
            ($escapedContent) Tj
            ET
            endstream
            endobj
            xref
            0 6
            0000000000 65535 f 
            0000000009 00000 n 
            0000000058 00000 n 
            0000000115 00000 n 
            0000000227 00000 n 
            0000000315 00000 n 
            trailer << /Size 6 /Root 1 0 R >>
            startxref
            485
            %%EOF
        """.trimIndent()
        file.writeText(pdfStream, StandardCharsets.UTF_8)
        return file
    }

    fun generateXlsxReport(context: Context, filename: String, headers: List<String>, rows: List<List<String>>): File {
        val safeFilename = filename.replace("..", "").replace("/", "_").replace(".xls", ".xlsx")
        val file = File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), safeFilename)

        // Build genuine Office Open XML XLSX (Zip package containing XML parts)
        ZipOutputStream(FileOutputStream(file)).use { zip ->
            // [Content_Types].xml
            zip.putNextEntry(ZipEntry("[Content_Types].xml"))
            zip.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.workbook+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>""".toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()

            // xl/_rels/workbook.xml.rels
            zip.putNextEntry(ZipEntry("xl/_rels/workbook.xml.rels"))
            zip.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>""".toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()

            // xl/workbook.xml
            zip.putNextEntry(ZipEntry("xl/workbook.xml"))
            zip.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="AutoDiag Data" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>""".toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()

            // xl/worksheets/sheet1.xml
            zip.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            val sheetBuilder = StringBuilder()
            sheetBuilder.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <sheetData>
""")
            var rowIndex = 1
            // Headers
            sheetBuilder.append("    <row r=\"$rowIndex\">\n")
            headers.forEachIndexed { colIdx, header ->
                val colLetter = ('A' + colIdx)
                sheetBuilder.append("      <c r=\"$colLetter$rowIndex\" t=\"inlineStr\"><is><t>$header</t></is></c>\n")
            }
            sheetBuilder.append("    </row>\n")

            // Rows
            for (row in rows) {
                rowIndex++
                sheetBuilder.append("    <row r=\"$rowIndex\">\n")
                row.forEachIndexed { colIdx, cell ->
                    val colLetter = ('A' + colIdx)
                    val safeCell = cell.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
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
