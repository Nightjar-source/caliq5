package com.Nightjar.caliq5.export

import com.Nightjar.caliq5.utils.getFormattedDateTime
import com.Nightjar.caliq5.viewmodel.ResultDisplayState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.io.File
import java.util.Base64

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

    private fun findChromiumBinary(): File? {
        val candidates = listOf(
            "C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe",
            "C:\\Program Files\\Microsoft\\Edge\\Application\\msedge.exe",
            "C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe",
            "C:\\Program Files (x86)\\Google\\Chrome\\Application\\chrome.exe"
        )
        return candidates.map(::File).firstOrNull { it.exists() }
    }

    actual suspend fun export(result: ResultDisplayState) {
        withContext(Dispatchers.IO) {
            try {
                val outDir = File(System.getProperty("user.home"), "Downloads").takeIf { it.exists() }
                    ?: File(System.getProperty("user.home"))
                val dateStr = getFormattedDateTime()
                val rawHtml = PdfReportHtmlBuilder.build(result, dateStr, iconSrc = embeddedIconSrc)
                val fullHtml = """
                    <!DOCTYPE html>
                    <html lang="ar" dir="rtl">
                    <head>
                        <meta charset="UTF-8" />
                        <style>
                            @page { size: A4; margin: 10mm; }
                            html, body { margin: 0; padding: 0; background: #FFFFFF; }
                            * { -webkit-print-color-adjust: exact !important; print-color-adjust: exact !important; }
                        </style>
                    </head>
                    <body>$rawHtml</body>
                    </html>
                """.trimIndent()

                val timestamp = System.currentTimeMillis()
                val pdfFile = File(outDir, "Caliq5_$timestamp.pdf")
                val browser = findChromiumBinary()

                if (browser != null) {
                    val tempHtml = File.createTempFile("caliq5_pdf_$timestamp", ".html")
                    tempHtml.writeText(fullHtml, Charsets.UTF_8)
                    val proc = ProcessBuilder(
                        browser.absolutePath,
                        "--headless",
                        "--disable-gpu",
                        "--no-pdf-header-footer",
                        "--print-to-pdf=${pdfFile.absolutePath}",
                        tempHtml.toURI().toString()
                    ).redirectErrorStream(true).start()
                    proc.waitFor()
                    tempHtml.delete()

                    if (pdfFile.exists() && pdfFile.length() > 0L) {
                        if (Desktop.isDesktopSupported()) {
                            Desktop.getDesktop().open(pdfFile)
                        }
                        return@withContext
                    }
                }

                // Fallback only if neither Edge nor Chrome is installed
                val htmlFile = File(outDir, "Caliq5_$timestamp.html")
                htmlFile.writeText(fullHtml, Charsets.UTF_8)
                if (Desktop.isDesktopSupported()) {
                    Desktop.getDesktop().open(htmlFile)
                }
            } catch (_: Throwable) {
            }
        }
    }
}
