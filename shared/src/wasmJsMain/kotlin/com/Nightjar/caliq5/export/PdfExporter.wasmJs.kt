package com.Nightjar.caliq5.export

import com.Nightjar.caliq5.viewmodel.ResultDisplayState

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
private fun printHtmlReport(html: String, fileTitle: String): Unit = js("""
    (function(reportHtml, title) {
        if (typeof html2pdf !== 'undefined') {
            html2pdf().set({
                margin: 0.35,
                filename: 'تطبيق الاعفاء والسعي - ' + title + '.pdf',
                image: { type: 'jpeg', quality: 0.98 },
                html2canvas: { scale: 2, useCORS: true, backgroundColor: '#ffffff', scrollX: 0, scrollY: 0 },
                jsPDF: { unit: 'in', format: 'a4', orientation: 'portrait' }
            }).from(reportHtml).save();
            return;
        }
        var existing = document.getElementById('caliq5-print-report');
        if (existing) existing.remove();
        var style = document.getElementById('caliq5-print-style');
        if (!style) {
            style = document.createElement('style');
            style.id = 'caliq5-print-style';
            style.textContent = '@media screen { #caliq5-print-report { display: none !important; } } @media print { html, body { width: auto !important; height: auto !important; overflow: visible !important; background: #ffffff !important; color: #111827 !important; } #ComposeTarget, #pwa-loader { display: none !important; } body > *:not(#caliq5-print-report) { display: none !important; } #caliq5-print-report { display: block !important; position: static !important; width: 100% !important; background: #ffffff !important; color: #111827 !important; padding: 24px; direction: rtl; } }';
            document.head.appendChild(style);
        }
        var div = document.createElement('div');
        div.id = 'caliq5-print-report';
        div.innerHTML = reportHtml;
        document.body.appendChild(div);
        window.onafterprint = function() {
            var el = document.getElementById('caliq5-print-report');
            if (el) el.remove();
        };
        window.print();
    })(html, fileTitle)
""")

actual object PdfExporter {
    actual suspend fun export(result: ResultDisplayState) {
        try {
            val html = PdfReportHtmlBuilder.build(
                result = result,
                dateTimeStr = com.Nightjar.caliq5.utils.getFormattedDateTime(),
                iconSrc = "icon.png"
            )
            printHtmlReport(html, result.title)
        } catch (t: Throwable) {
            println("PdfExporter.wasmJs error: ${t.message}")
        }
    }
}
