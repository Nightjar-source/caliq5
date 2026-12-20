package com.Nightjar.caliq5.utils

import java.util.Calendar

actual fun currentTimeMillis(): Long = System.currentTimeMillis()

actual fun getFormattedDateTime(): String {
    val cal = Calendar.getInstance()
    val days = arrayOf("", "الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت")
    val dayAr = days.getOrElse(cal.get(Calendar.DAY_OF_WEEK)) { "" }
    val d = cal.get(Calendar.DAY_OF_MONTH)
    val m = cal.get(Calendar.MONTH) + 1
    val y = cal.get(Calendar.YEAR)
    val h24 = cal.get(Calendar.HOUR_OF_DAY)
    val amPm = if (h24 >= 12) "مساءاً" else "صباحاً"
    val h12 = if (h24 % 12 == 0) 12 else h24 % 12
    val min = cal.get(Calendar.MINUTE).toString().padStart(2, '0')
    val sec = cal.get(Calendar.SECOND).toString().padStart(2, '0')
    return "$dayAr $d-$m-$y | $h12:$min:$sec $amPm"
}
