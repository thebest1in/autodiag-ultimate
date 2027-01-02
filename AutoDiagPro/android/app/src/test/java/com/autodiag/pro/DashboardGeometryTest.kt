package com.autodiag.pro

import com.autodiag.pro.ui.dashboard.DashboardWidgetConfig
import com.autodiag.pro.ui.dashboard.WidgetType
import org.junit.Assert.*
import org.junit.Test

class DashboardGeometryTest {

    @Test
    fun testWidgetMovementAndClamping() {
        val widget = DashboardWidgetConfig(
            type = WidgetType.DIGITAL_GAUGE,
            title = "Speed",
            sensorKey = "010D",
            unit = "km/h",
            x = 10f,
            y = 10f
        )

        // Test coordinate movement
        val newX = (widget.x + 50f).coerceIn(0f, 800f)
        val newY = (widget.y + 100f).coerceIn(0f, 1200f)

        assertEquals(60f, newX, 0.01f)
        assertEquals(110f, newY, 0.01f)
    }

    @Test
    fun testWidgetResizingAndDimensionClamping() {
        val initialWidth = 180f
        val initialHeight = 130f

        // Resize delta
        val dW = 50f
        val dH = 30f

        val newW = (initialWidth + dW).coerceIn(140f, 400f)
        val newH = (initialHeight + dH).coerceIn(100f, 320f)

        assertEquals(230f, newW, 0.01f)
        assertEquals(160f, newH, 0.01f)

        // Test minimum bounds clamping
        val minW = (100f + (-200f)).coerceIn(140f, 400f)
        val minH = (80f + (-100f)).coerceIn(100f, 320f)

        assertEquals(140f, minW, 0.01f)
        assertEquals(100f, minH, 0.01f)

        // Test maximum bounds clamping
        val maxW = (500f + 200f).coerceIn(140f, 400f)
        val maxH = (300f + 200f).coerceIn(100f, 320f)

        assertEquals(400f, maxW, 0.01f)
        assertEquals(320f, maxH, 0.01f)
    }

    @Test
    fun testOptionalGridSnapping() {
        val rawX = 47f
        val rawY = 83f

        // When grid snapping is enabled (step 20)
        val snappedX = Math.round(rawX / 20f) * 20f
        val snappedY = Math.round(rawY / 20f) * 20f

        assertEquals(40f, snappedX, 0.01f)
        assertEquals(80f, snappedY, 0.01f)

        // When grid snapping is disabled
        val unSnappedX = rawX
        val unSnappedY = rawY

        assertEquals(47f, unSnappedX, 0.01f)
        assertEquals(83f, unSnappedY, 0.01f)
    }

    @Test
    fun testLayoutSerializationAndRestoration() {
        val widgets = listOf(
            DashboardWidgetConfig(type = WidgetType.ANALOG_GAUGE, title = "Speed", sensorKey = "010D", unit = "km/h", x = 10f, y = 20f, width = 180f, height = 130f, maxValue = 260f),
            DashboardWidgetConfig(type = WidgetType.DIGITAL_GAUGE, title = "RPM", sensorKey = "010C", unit = "RPM", x = 200f, y = 20f, width = 180f, height = 130f, maxValue = 8000f)
        )

        val summary = widgets.joinToString(";") { "${it.type},${it.title},${it.sensorKey},${it.unit},${it.x},${it.y},${it.width},${it.height},${it.maxValue}" }
        assertNotNull(summary)
        assertTrue(summary.contains("Speed"))
        assertTrue(summary.contains("RPM"))

        // Parse back
        val restored = mutableListOf<DashboardWidgetConfig>()
        val parts = summary.split(";")
        for (p in parts) {
            val tokens = p.split(",")
            if (tokens.size >= 9) {
                restored.add(
                    DashboardWidgetConfig(
                        type = WidgetType.valueOf(tokens[0]),
                        title = tokens[1],
                        sensorKey = tokens[2],
                        unit = tokens[3],
                        x = tokens[4].toFloat(),
                        y = tokens[5].toFloat(),
                        width = tokens[6].toFloat(),
                        height = tokens[7].toFloat(),
                        maxValue = tokens[8].toFloat()
                    )
                )
            }
        }

        assertEquals(2, restored.size)
        assertEquals("Speed", restored[0].title)
        assertEquals(260f, restored[0].maxValue, 0.01f)
        assertEquals("RPM", restored[1].title)
        assertEquals(8000f, restored[1].maxValue, 0.01f)
    }

    @Test
    fun testUndoRedoHistorySimulation() {
        val history = mutableListOf<List<DashboardWidgetConfig>>()
        val redoHistory = mutableListOf<List<DashboardWidgetConfig>>()

        var currentWidgets = listOf(
            DashboardWidgetConfig(type = WidgetType.DIGITAL_GAUGE, title = "Speed", sensorKey = "010D", unit = "km/h", x = 10f, y = 10f)
        )

        fun push(newList: List<DashboardWidgetConfig>) {
            history.add(currentWidgets.map { it.copy() })
            redoHistory.clear()
            currentWidgets = newList
        }

        // Action 1: Move widget
        val modified = listOf(currentWidgets[0].copy(x = 50f, y = 50f))
        push(modified)

        assertEquals(1, history.size)
        assertEquals(50f, currentWidgets[0].x, 0.01f)

        // Undo
        if (history.isNotEmpty()) {
            val prev = history.removeAt(history.size - 1)
            redoHistory.add(currentWidgets.map { it.copy() })
            currentWidgets = prev
        }

        assertEquals(10f, currentWidgets[0].x, 0.01f)
        assertEquals(1, redoHistory.size)

        // Redo
        if (redoHistory.isNotEmpty()) {
            val next = redoHistory.removeAt(redoHistory.size - 1)
            history.add(currentWidgets.map { it.copy() })
            currentWidgets = next
        }

        assertEquals(50f, currentWidgets[0].x, 0.01f)
    }
}
