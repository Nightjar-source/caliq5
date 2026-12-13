package com.Nightjar.caliq5.export

import com.Nightjar.caliq5.viewmodel.ResultDisplayState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.io.File
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale

actual object PdfExporter {
    private val embeddedIconSrc: String by lazy {
        runCatching {
            val stream = PdfExporter::class.java.classLoader
                ?.getResourceAsStream("composeResources/caliq5.shared.generated.resources/drawable/icon.png")
            if (stream != null) {
                val bytes = stream.use { it.readBytes() }
                "data:image/png;base64,${Base64.getEncoder().encodeToString(bytes)}"
            } else {
                "https://nightjar-source.github.io/caliq5/icon.png"
            }
        }.getOrDefault("https://nightjar-source.github.io/caliq5/icon.png")
    }

    actual suspend fun export(result: ResultDisplayState) {
        withContext(Dispatchers.IO) {
            try {
                val outDir = File(System.getProperty("user.home"), "Downloads").takeIf { it.exists() }
                    ?: File(System.getProperty("user.home"))
                val dateStr = SimpleDateFormat("yyyy/MM/dd hh:mm a", Locale.ENGLISH)
                    .format(Date())
                    .replace("AM", "صباحاً")
                    .replace("PM", "مساءً")
                val html = PdfReportHtmlBuilder.build(result, dateStr, iconSrc = embeddedIconSrc)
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
