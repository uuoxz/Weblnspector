package com.uuoxz.webinspector

internal fun normalizeSeed(value:String):String? = value.trim().removePrefix("#")
    .takeIf{it.matches(Regex("[0-9a-fA-F]{6}"))}
    ?.let{"#"+it.uppercase(java.util.Locale.ROOT)}
