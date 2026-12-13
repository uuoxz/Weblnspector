package com.uuoxz.webinspector
fun main(){
    val t=BuiltinPlugins.templates.associateBy{it.file}
    check(t.size==5)
    fun run(file:String,input:String="")=ScriptEngine.run(t.getValue(file).source,input)
    check(run("json-pretty.js","{\"n\":1}").contains("\"n\": 1"));println("PASS JSON formatter")
    check(run("html-stats.js","a\nb").contains("\"lines\":2"));println("PASS text statistics")
    check(run("clock.js").trim().matches(Regex("\\d{4}-\\d{2}-\\d{2}T.*Z")));println("PASS clock")
    check(run("unique-lines.js","a\nb\na\n").trim()=="a\nb");println("PASS unique lines")
    check(run("native-form.js","{\"event\":\"open\"}").contains("\"webinspectorForm\":1"));println("PASS native form open")
    check(run("native-form.js","{\"event\":\"action\",\"id\":\"count\",\"fields\":{\"text\":\"abc\"}}").contains("Characters: 3"));println("PASS native form action")
    println("6/6")
}
