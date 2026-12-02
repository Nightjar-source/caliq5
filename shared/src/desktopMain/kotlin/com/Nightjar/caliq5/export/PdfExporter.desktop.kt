package com.Nightjar.caliq5.export

import com.Nightjar.caliq5.viewmodel.ResultDisplayState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

actual object PdfExporter {
    actual suspend fun export(result: ResultDisplayState) {
        withContext(Dispatchers.IO) {
            try {
                val outDir = File(System.getProperty("user.home"), "Downloads").takeIf { it.exists() }
                    ?: File(System.getProperty("user.home"))
                val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ENGLISH).format(Date())
                val html = PdfReportHtmlBuilder.build(result, dateStr)
                val file = File(outDir, "Caliq5_${System.currentTimeMillis()}.html")
                file.writeText(html, Charsets.UTF_8)
                if (Desktop.isDesktopSupported()) {
                    Desktop.getDesktop().open(file)
                }
            } catch (_: Throwable) {
            }
        }
    }
}
