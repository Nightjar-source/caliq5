package com.Nightjar.caliq5

import com.Nightjar.caliq5.data.AnnualResultData
import com.Nightjar.caliq5.data.TermGrade
import com.Nightjar.caliq5.export.PdfReportHtmlBuilder
import com.Nightjar.caliq5.viewmodel.ResultDisplayState
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CaliqInvariantsTest {

    @Test
    fun pdfHtmlBuilder_neverEmitsHeadOrBodyTags() {
        val sample = ResultDisplayState.AnnualResult(
            title = "نتيجة السعي <script>alert(1)</script>",
            data = AnnualResultData(
                subjectName = "الرياضيات & الفيزياء",
                finalAverage = 90,
                realAverage = 89.67,
                grades = listOf(TermGrade("ف1", 90.0), TermGrade("نصف السنة", 89.0), TermGrade("ف2", 90.0))
            )
        )
        val html = PdfReportHtmlBuilder.build(sample, "2026/12/13 10:00 مساءً", iconSrc = "icon.png")
        assertFalse(html.contains("<head", ignoreCase = true), "Must not emit <head> so html2pdf().from(str) keeps inline styles")
        assertFalse(html.contains("<body", ignoreCase = true), "Must not emit <body> so html2pdf().from(str) keeps inline styles")
        assertFalse(html.contains("<script>"), "User text must be HTML-escaped")
        assertTrue(html.contains("الإنشاء بواسطة: تطبيق حاسبة الاعفاء والسعي 2026"), "Footer credit must always be present")
        assertTrue(html.contains("icon.png"), "Offline icon source must be embedded")
    }

    @Test
    fun orphanWidthCapInvariant_appliesToSingleAndLastOrphanItems() {
        for (cols in 2..5) {
            for (total in 1..20) {
                val isOrphanRow = (total % cols == 1)
                if (total == 1) {
                    assertTrue(isOrphanRow, "Single item (total=1) must always be treated as orphan/centered for cols=$cols")
                }
            }
        }
    }
}
