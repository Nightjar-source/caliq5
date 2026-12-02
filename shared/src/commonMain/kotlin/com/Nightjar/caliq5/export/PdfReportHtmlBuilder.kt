package com.Nightjar.caliq5.export

import com.Nightjar.caliq5.data.TermMode
import com.Nightjar.caliq5.viewmodel.ResultDisplayState
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.round

object PdfReportHtmlBuilder {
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

    fun build(result: ResultDisplayState, dateTimeStr: String = ""): String {
        val body = StringBuilder()
        when (result) {
            is ResultDisplayState.ExemptionResult -> {
                val d = result.data
                val statusColor = if (d.exemptionStatus.isGeneralExempt) "#28A745" else "#B3261E"
                body.append("""
                    <div class="main-box">
                        <h3>المعدل العام للسعي السنوي</h3>
                        <div class="big-grade" dir="ltr">${((d.finalAverage * 100).toInt() / 100.0)}%</div>
                        <p class="note">المعدل العام لا يخضع لقاعدة جبر الكسور (85% هو الحد الأدنى)</p>
                    </div>
                    <div class="card">
                        <h3>حالة الإعفاء (${esc(d.className)})</h3>
                        <p style="font-weight:bold;color:$statusColor;">${esc(d.exemptionStatus.primary)}</p>
                        ${if (d.exemptionStatus.secondary.isNotBlank()) "<p style='font-weight:bold;color:#28A745;'>${esc(d.exemptionStatus.secondary)}</p>" else ""}
                    </div>
                """.trimIndent())
                if (d.individualExemptions.isNotEmpty()) {
                    body.append("<div class='card'><h3>مواد الإعفاء الفردي (90% فأكثر)</h3><table><tr><th>المادة</th><th>الدرجة</th></tr>")
                    d.individualExemptions.forEach { g ->
                        body.append("<tr><td>${esc(g.name)}</td><td dir='ltr'><b>${g.grade}%</b></td></tr>")
                    }
                    body.append("</table></div>")
                }
                body.append("<div class='card'><h3>تفاصيل درجات السعي السنوي</h3><table><tr><th>المادة</th><th>الدرجة</th></tr>")
                d.grades.forEach { g ->
                    val valHtml = if (g.isSkipped || g.grade == null) "<span style='color:#79747E;'>لا تشملني</span>" else "<b dir='ltr'>${g.grade}%</b>"
                    body.append("<tr><td>${esc(g.name)}</td><td>$valHtml</td></tr>")
                }
                body.append("</table></div>")
            }
            is ResultDisplayState.AnnualResult -> {
                val d = result.data
                body.append("""
                    <div class="main-box">
                        <h3>السعي السنوي لمادة ${esc(d.subjectName)}</h3>
                        <div class="big-grade" dir="ltr">${d.finalAverage}%</div>
                        <p class="note">المعدل الأصلي مع الكسور العشرية: <span dir="ltr">${((d.realAverage * 100).toInt() / 100.0)}%</span></p>
                    </div>
                    <div class="card"><h3>تفاصيل الدرجات</h3><table><tr><th>الفصل</th><th>الدرجة</th></tr>
                """.trimIndent())
                d.grades.forEach { g ->
                    body.append("<tr><td>${esc(g.name)}</td><td dir='ltr'><b>${g.grade}%</b></td></tr>")
                }
                body.append("</table></div>")
            }
            is ResultDisplayState.MonthlyResult -> {
                val d = result.data
                body.append("""
                    <div class="main-box">
                        <h3>معدل مادة ${esc(d.subjectName)}</h3>
                        <div class="big-grade" dir="ltr">${d.finalAverage}%</div>
                        <p class="note">المعدل الأصلي مع الكسور العشرية: <span dir="ltr">${((d.realAverage * 100).toInt() / 100.0)}%</span></p>
                    </div>
                    <div class="card"><h3>تفاصيل الدرجات المدخلة</h3><table><tr><th>الشهر</th><th>الدرجة</th></tr>
                """.trimIndent())
                d.grades.forEach { g ->
                    body.append("<tr><td>${esc(g.name)}</td><td dir='ltr'><b>${g.grade}%</b></td></tr>")
                }
                body.append("</table></div>")
            }
            is ResultDisplayState.Term2Result -> {
                val d = result.data
                val c75 = if (d.requiredFor75 <= 100.0) "#28A745" else "#B3261E"
                val c90 = if (d.requiredFor90 <= 100.0) "#28A745" else "#B3261E"
                body.append("""
                    <div class="card">
                        <h3>لتحقيق معدل سعي سنوي 75% (الإعفاء العام) — ${esc(d.subjName)}</h3>
                        <div style="text-align:center;font-size:28px;font-weight:bold;color:$c75;" dir="ltr">${maxOf(0.0, d.requiredFor75)}%</div>
                    </div>
                    <div class="card">
                        <h3>لتحقيق معدل سعي سنوي 90% (الإعفاء الفردي) — ${esc(d.subjName)}</h3>
                        <div style="text-align:center;font-size:28px;font-weight:bold;color:$c90;" dir="ltr">${maxOf(0.0, d.requiredFor90)}%</div>
                    </div>
                """.trimIndent())
            }
            is ResultDisplayState.StudentProfileResult -> {
                val st = result.student
                body.append("""
                    <div style="display:flex;justify-content:space-between;margin-bottom:14px;font-size:14px;">
                        <div><b>اسم الطالب:</b> ${esc(st.name)}</div>
                        <div><b>الصف:</b> ${esc(st.className)}</div>
                    </div>
                    <table>
                        <thead>
                            <tr style="background:#EADDFF;color:#21005D;">
                                <th>المادة</th><th>ف1</th><th>نصف السنة</th><th>ف2</th><th>السعي</th><th>النهائي</th><th>المحصلة</th>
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
                    val ult = if (avg != null && avg >= 90.0) "${avg.toInt()}%" else if (avg != null && fin != null) "${simpleRound((avg + fin) / 2.0)}%" else "----"
                    body.append("""
                        <tr>
                            <td style="font-weight:bold;background:#F4EFF4;">${esc(subName)}</td>
                            <td dir="ltr">${t1?.toInt()?.toString() ?: "----"}</td>
                            <td dir="ltr">${mid?.toInt()?.toString() ?: "----"}</td>
                            <td dir="ltr">${t2?.toInt()?.toString() ?: "----"}</td>
                            <td dir="ltr" style="font-weight:bold;background:#F4EFF4;">${avg?.let { "$it%" } ?: "----"}</td>
                            <td dir="ltr">${if (avg != null && avg >= 90.0) "معفى" else fin?.toInt()?.toString() ?: "----"}</td>
                            <td dir="ltr" style="font-weight:bold;background:#F4EFF4;">$ult</td>
                        </tr>
                    """.trimIndent())
                }
                body.append("</tbody></table>")
            }
        }

        return """
            <!DOCTYPE html>
            <html lang="ar" dir="rtl">
            <head>
                <meta charset="UTF-8" />
                <style>
                    body { font-family: 'Segoe UI', Tahoma, Arial, sans-serif; background:#ffffff; color:#1C1B1F; margin:0; padding:24px; direction:rtl; text-align:right; }
                    .header { text-align:center; border-bottom:2px solid #EADDFF; padding-bottom:12px; margin-bottom:18px; }
                    .header h2 { color:#6750A4; margin:0; font-size:22px; }
                    .header h3 { color:#625B71; margin:6px 0 0 0; font-size:15px; }
                    .main-box { background:linear-gradient(135deg,#6750A4,#7F67BE); color:#ffffff; padding:20px; border-radius:16px; text-align:center; margin-bottom:16px; }
                    .main-box h3 { margin:0 0 6px 0; color:#ffffff; font-size:15px; }
                    .big-grade { font-size:36px; font-weight:bold; color:#ffffff; }
                    .note { margin:6px 0 0 0; font-size:12px; color:#F3EDF7; }
                    .card { background:#FDFDFD; border:1px solid #CAC4D0; border-radius:14px; padding:14px; margin-bottom:14px; }
                    .card h3 { color:#6750A4; margin:0 0 10px 0; font-size:15px; }
                    table { width:100%; border-collapse:collapse; font-size:13px; }
                    th, td { border:1px solid #79747E; padding:8px 10px; text-align:center; }
                    th { background:#EADDFF; color:#21005D; }
                    .footer { border-top:1px dashed #79747E; margin-top:24px; padding-top:10px; font-size:11px; color:#49454F; display:flex; justify-content:space-between; }
                </style>
            </head>
            <body>
                <div class="header">
                    <h2>تطبيق الاعفاء والسعي</h2>
                    <h3>${esc(result.title)}</h3>
                </div>
                ${body}
                <div class="footer">
                    <span><b>تم الإنشاء بواسطة:</b> تطبيق حاسبة الاعفاء والسعي 2026</span>
                    <span dir="ltr">${esc(dateTimeStr)}</span>
                </div>
            </body>
            </html>
        """.trimIndent()
    }
}
