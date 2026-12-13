package com.uuoxz.webinspector

fun main(){
    val checks=listOf("#6750a4" to "#6750A4"," 00ff00 " to "#00FF00","#000000" to "#000000","ffffff" to "#FFFFFF","#123abc" to "#123ABC","#fff" to null,"#12345678" to null,"#gggggg" to null,"" to null,"##123456" to null,"#123 456" to null,"#-12345" to null)
    checks.forEach{(input,expected)->check(normalizeSeed(input)==expected){"Invalid HEX result for $input"}}
    println("Palette input: ${checks.size}/${checks.size} passed")
}
