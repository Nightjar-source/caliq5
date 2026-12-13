package com.Nightjar.caliq5.export

import com.Nightjar.caliq5.data.TermMode
import com.Nightjar.caliq5.viewmodel.DataRepository
import com.Nightjar.caliq5.viewmodel.ResultDisplayState
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.round

object PdfReportHtmlBuilder {
    private const val APP_ICON_URL = "https://nightjar-source.github.io/caliq5/icon.png"

    private fun esc(text: String): String =
        text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

    private fun simpleRound(num: Double): Int {
        val raw = round(num * 100.0) / 100.0
        val dec = round((raw - floor(raw)) * 10.0).toInt()
        return if (dec >= 6) ceil(raw).toInt() else floor(raw).toInt()
    }

    private fun exemptionRound(num: Double): Double {
        val raw = round(num * 100.0) / 100.0
        val f = floor(raw)
        val dec = round((raw - f) * 10.0).toInt()
        return if (dec >= 6 && (f == 74.0 || f == 89.0)) f + 1.0 else raw
    }

    fun build(
        result: ResultDisplayState,
        dateTimeStr: String = "",
        iconSrc: String = APP_ICON_URL
    ): String {
        val themeHex = DataRepository.cachedSettings?.primaryColor?.takeIf { it.isNotBlank() } ?: "#EC4899"
        val primaryColor = if (themeHex.equals("#800020", true) || themeHex.equals("#9E1B3E", true)) "#D41145" else themeHex

        val cardStyle = "background:#FFFFFF;border:1px solid #E2E8F0;border-radius:14px;padding:14px 16px;margin-bottom:14px;position:relative;z-index:2;"
        val h3Style = "color:$primaryColor;margin:0 0 10px 0;font-size:15px;font-weight:bold;"
        val mainBoxStyle = "background:$primaryColor;color:#FFFFFF;padding:20px;border-radius:16px;text-align:center;margin-bottom:16px;position:relative;z-index:2;"
        val tableStyle = "width:100%;border-collapse:collapse;font-size:12.5px;direction:rtl;background:#FFFFFF;"
        val thStyle = "border:1px solid #CBD5E1;padding:9px 8px;text-align:center;background:#F8FAFC;color:$primaryColor;font-weight:bold;"
        val tdStyle = "border:1px solid #CBD5E1;padding:8px 8px;text-align:center;color:#0F172A;"

        val body = StringBuilder()
        when (result) {
            is ResultDisplayState.ExemptionResult -> {
                val d = result.data
                val statusColor = if (d.exemptionStatus.isGeneralExempt) "#28A745" else "#D32F2F"
                body.append("""
                    <div style="$mainBoxStyle">
                        <div style="font-size:14px;color:#FFFFFF;opacity:0.95;margin-bottom:6px;">المعدل العام للسعي السنوي</div>
                        <div style="font-size:38px;font-weight:bold;color:#FFFFFF;line-height:1.1;" dir="ltr">${((d.finalAverage * 100).toInt() / 100.0)}%</div>
                        <div style="margin-top:6px;font-size:11.5px;color:#FFFFFF;opacity:0.9;">المعدل العام لا يخضع لقاعدة جبر الكسور (85% هو الحد الأدنى)</div>
                    </div>
                    <div style="$cardStyle">
                        <h3 style="$H3_STYLE_PLACEHOLDER">حالة الإعفاء (${esc(d.className)})</h3>
                        <p style="font-weight:bold;color:$statusColor;margin:4px 0;font-size:14px;">${esc(d.exemptionStatus.primary)}</p>
                        ${if (d.exemptionStatus.secondary.isNotBlank()) "<p style='font-weight:bold;color:#28A745;margin:4px 0;font-size:13.5px;'>${esc(d.exemptionStatus.secondary)}</p>" else ""}
                    </div>
                """.trimIndent().replace("\$H3_STYLE_PLACEHOLDER", h3Style))
                if (d.individualExemptions.isNotEmpty()) {
                    body.append("<div style='$cardStyle'><h3 style='$h3Style'>مواد الإعفاء الفردي (90% فأكثر)</h3><table style='$tableStyle'><tr><th style='$thStyle'>المادة</th><th style='$thStyle'>الدرجة</th></tr>")
                    d.individualExemptions.forEach { g ->
                        body.append("<tr><td style='$tdStyle text-align:right;font-weight:bold;'>${esc(g.name)}</td><td style='$tdStyle color:#28A745;font-weight:bold;' dir='ltr'>${g.grade}%</td></tr>")
                    }
                    body.append("</table></div>")
                }
                body.append("<div style='$cardStyle'><h3 style='$h3Style'>تفاصيل درجات السعي السنوي</h3><table style='$tableStyle'><tr><th style='$thStyle'>المادة</th><th style='$thStyle'>الدرجة</th></tr>")
                d.grades.forEach { g ->
                    val valHtml = if (g.isSkipped || g.grade == null) "<span style='color:#79747E;'>لا تشملني</span>" else "<b dir='ltr'>${g.grade}%</b>"
                    body.append("<tr><td style='$tdStyle text-align:right;'>${esc(g.name)}</td><td style='$tdStyle'>$valHtml</td></tr>")
                }
                body.append("</table></div>")
            }
            is ResultDisplayState.AnnualResult -> {
                val d = result.data
                body.append("""
                    <div style="$mainBoxStyle">
                        <div style="font-size:14px;color:#FFFFFF;opacity:0.95;margin-bottom:6px;">السعي السنوي لمادة ${esc(d.subjectName)}</div>
                        <div style="font-size:38px;font-weight:bold;color:#FFFFFF;line-height:1.1;" dir="ltr">${d.finalAverage}%</div>
                        <div style="margin-top:6px;font-size:11.5px;color:#FFFFFF;opacity:0.9;">المعدل الأصلي مع الكسور العشرية: <span dir="ltr">${((d.realAverage * 100).toInt() / 100.0)}%</span></div>
                    </div>
                    <div style="$cardStyle"><h3 style="$h3Style">تفاصيل الدرجات</h3><table style="$tableStyle"><tr><th style='$thStyle'>الفصل</th><th style='$thStyle'>الدرجة</th></tr>
                """.trimIndent())
                d.grades.forEach { g ->
                    body.append("<tr><td style='$tdStyle'>${esc(g.name)}</td><td style='$tdStyle' dir='ltr'><b>${g.grade}%</b></td></tr>")
                }
                body.append("</table></div>")
            }
            is ResultDisplayState.MonthlyResult -> {
                val d = result.data
                body.append("""
                    <div style="$mainBoxStyle">
                        <div style="font-size:14px;color:#FFFFFF;opacity:0.95;margin-bottom:6px;">معدل مادة ${esc(d.subjectName)}</div>
                        <div style="font-size:38px;font-weight:bold;color:#FFFFFF;line-height:1.1;" dir="ltr">${d.finalAverage}%</div>
                        <div style="margin-top:6px;font-size:11.5px;color:#FFFFFF;opacity:0.9;">المعدل الأصلي مع الكسور العشرية: <span dir="ltr">${((d.realAverage * 100).toInt() / 100.0)}%</span></div>
                    </div>
                    <div style="$cardStyle"><h3 style="$h3Style">تفاصيل الدرجات المدخلة</h3><table style="$tableStyle"><tr><th style='$thStyle'>الشهر</th><th style='$thStyle'>الدرجة</th></tr>
                """.trimIndent())
                d.grades.forEach { g ->
                    body.append("<tr><td style='$tdStyle'>${esc(g.name)}</td><td style='$tdStyle' dir='ltr'><b>${g.grade}%</b></td></tr>")
                }
                body.append("</table></div>")
            }
            is ResultDisplayState.Term2Result -> {
                val d = result.data
                val c75 = if (d.requiredFor75 <= 100.0) "#28A745" else "#D32F2F"
                val c90 = if (d.requiredFor90 <= 100.0) "#28A745" else "#D32F2F"
                body.append("""
                    <div style="$cardStyle">
                        <h3 style="$h3Style">لتحقيق معدل سعي سنوي 75% (الإعفاء العام) — ${esc(d.subjName)}</h3>
                        <div style="text-align:center;font-size:32px;font-weight:bold;color:$c75;" dir="ltr">${maxOf(0.0, d.requiredFor75)}%</div>
                    </div>
                    <div style="$cardStyle">
                        <h3 style="$h3Style">لتحقيق معدل سعي سنوي 90% (الإعفاء الفردي) — ${esc(d.subjName)}</h3>
                        <div style="text-align:center;font-size:32px;font-weight:bold;color:$c90;" dir="ltr">${maxOf(0.0, d.requiredFor90)}%</div>
                    </div>
                """.trimIndent())
            }
            is ResultDisplayState.StudentProfileResult -> {
                val st = result.student
                body.append("""
                    <div style="display:flex;justify-content:space-between;margin-bottom:14px;font-size:14px;color:#0F172A;position:relative;z-index:2;">
                        <div><b>اسم الطالب:</b> ${esc(st.name)}</div>
                        <div><b>الصف:</b> ${esc(st.className)}</div>
                    </div>
                    <div style="$cardStyle">
                    <table style="$tableStyle">
                        <thead>
                            <tr>
                                <th style="$thStyle">المادة</th><th style="$thStyle">ف1</th><th style="$thStyle">نصف السنة</th><th style="$thStyle">ف2</th><th style="$thStyle">السعي</th><th style="$thStyle">النهائي</th><th style="$thStyle">المحصلة</th>
                            </tr>
                        </thead>
                        <tbody>
                """.trimIndent())
                st.subjects.forEach { (subName, vals) ->
                    val t1 = if (vals.t1Mode == TermMode.TERM) vals.t1Val.toDoubleOrNull() else {
                        val ms = vals.t1Months.mapNotNull { it.toDoubleOrNull() }
                        if (ms.isNotEmpty()) simpleRound(ms.sum() / ms.size).toDouble() else null
                    }
                    val mid = vals.midVal.toDoubleOrNull()
                    val t2 = if (vals.t2Mode == TermMode.TERM) vals.t2Val.toDoubleOrNull() else {
                        val ms = vals.t2Months.mapNotNull { it.toDoubleOrNull() }
                        if (ms.isNotEmpty()) simpleRound(ms.sum() / ms.size).toDouble() else null
                    }
                    val fin = vals.finalVal.toDoubleOrNull()
                    val avg = if (t1 != null && mid != null && t2 != null) exemptionRound((t1 + mid + t2) / 3.0) else null
                    val avgColor = when {
                        avg == null -> "#0F172A"
                        avg >= 90.0 -> "#28A745"
                        avg >= 75.0 -> primaryColor
                        else -> "#D32F2F"
                    }
                    val ult = if (avg != null && avg >= 90.0) "${avg.toInt()}%" else if (avg != null && fin != null) "${simpleRound((avg + fin) / 2.0)}%" else "----"
                    body.append("""
                        <tr>
                            <td style="$tdStyle text-align:right;font-weight:bold;background:#F8FAFC;">${esc(subName)}</td>
                            <td style="$tdStyle" dir="ltr">${t1?.toInt()?.toString() ?: "----"}</td>
                            <td style="$tdStyle" dir="ltr">${mid?.toInt()?.toString() ?: "----"}</td>
                            <td style="$tdStyle" dir="ltr">${t2?.toInt()?.toString() ?: "----"}</td>
                            <td style="$tdStyle font-weight:bold;color:$avgColor;background:#F8FAFC;" dir="ltr">${avg?.let { "$it%" } ?: "----"}</td>
                            <td style="$tdStyle" dir="ltr">${if (avg != null && avg >= 90.0) "<span style='color:$primaryColor;font-weight:bold;'>معفى</span>" else fin?.toInt()?.toString() ?: "----"}</td>
                            <td style="$tdStyle font-weight:bold;background:#F8FAFC;" dir="ltr">$ult</td>
                        </tr>
                    """.trimIndent())
                }
                body.append("</tbody></table></div>")
            }
        }

        val dateDisplay = if (dateTimeStr.isNotBlank()) "تاريخ الطباعة: ${esc(dateTimeStr)}" else ""
        return """
            <div dir="rtl" style="position:relative;font-family:'Tajawal','Segoe UI',Tahoma,Arial,sans-serif;background:#FFFFFF;color:#0F172A;padding:28px 30px;direction:rtl;text-align:right;max-width:794px;margin:0 auto;box-sizing:border-box;min-height:980px;display:flex;flex-direction:column;">
                <img src="$iconSrc" crossorigin="anonymous" style="position:absolute;top:50%;left:50%;transform:translate(-50%,-50%);width:300px;height:300px;opacity:0.07;pointer-events:none;z-index:1;" />
                <div style="display:flex;align-items:center;gap:14px;border-bottom:2px solid #E2E8F0;padding-bottom:14px;margin-bottom:20px;position:relative;z-index:2;">
                    <img src="$iconSrc" crossorigin="anonymous" style="width:54px;height:54px;border-radius:12px;object-fit:cover;" />
                    <div>
                        <div style="color:$primaryColor;font-size:20px;font-weight:bold;line-height:1.2;">تطبيق الاعفاء والسعي</div>
                        <div style="color:#475569;font-size:13.5px;margin-top:4px;">${esc(result.title)}</div>
                    </div>
                </div>
                <div style="flex:1;position:relative;z-index:2;">
                    ${body}
                </div>
                <div style="border-top:1px dashed #79747E;margin-top:28px;padding-top:12px;font-size:11px;color:#0F172A;display:flex;justify-content:space-between;position:relative;z-index:2;">
                    <span>الإنشاء بواسطة: تطبيق حاسبة الاعفاء والسعي 2026</span>
                    <span dir="ltr">$dateDisplay</span>
                </div>
            </div>
        """.trimIndent()
    }
}
