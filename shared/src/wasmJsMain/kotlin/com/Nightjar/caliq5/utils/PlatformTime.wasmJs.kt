package com.Nightjar.caliq5.utils

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
private fun jsDateNow(): Double = js("Date.now()")

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
private fun jsFormattedDateTime(): String = js("""
    (function() {
        var d = new Date();
        var days = ['الأحد', 'الاثنين', 'الثلاثاء', 'الأربعاء', 'الخميس', 'الجمعة', 'السبت'];
        var dayAr = days[d.getDay()] || '';
        var h24 = d.getHours();
        var amPm = h24 >= 12 ? 'مساءاً' : 'صباحاً';
        var h12 = h24 % 12 === 0 ? 12 : h24 % 12;
        var min = String(d.getMinutes()).padStart(2, '0');
        var sec = String(d.getSeconds()).padStart(2, '0');
        return dayAr + ' ' + d.getDate() + '-' + (d.getMonth() + 1) + '-' + d.getFullYear() + ' | ' + h12 + ':' + min + ':' + sec + ' ' + amPm;
    })()
""")

actual fun currentTimeMillis(): Long = jsDateNow().toLong()
actual fun getFormattedDateTime(): String = jsFormattedDateTime()
