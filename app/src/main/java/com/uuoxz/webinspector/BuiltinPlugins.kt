package com.uuoxz.webinspector

/** Offline catalogue: examples only, no network, no automatic installation or execution. */
internal object BuiltinPlugins {
    data class Template(val file:String,val title:String,val description:String,val source:String,val usesInput:Boolean)
    val templates=listOf(
        Template("native-form.js","Native text counter","A declarative plugin form with a text field and an explicit action.","""
            var e=JSON.parse(input||'{}');
            var value=e.fields ? String(e.fields.text||'') : '';
            print(JSON.stringify({webinspectorForm:1,title:'Text counter',message:e.event==='action'?'Characters: '+value.length:'Enter some text',fields:[{id:'text',label:'Text',value:value}],buttons:[{id:'count',label:'Count characters'}]}));
        """.trimIndent(),true),
        Template("json-pretty.js","JSON Formatter","Pretty-print JSON supplied as input.","print(JSON.stringify(JSON.parse(input), null, 2));",true),
        Template("html-stats.js","Text Statistics","Count characters and lines in the supplied text.","print(JSON.stringify({characters: input.length, lines: input ? input.split(/\\r?\\n/).length : 0}));",true),
        Template("clock.js","Local Clock","Print the current ISO timestamp. No input required.","print(new Date().toISOString());",false),
        Template("unique-lines.js","Unique Lines","Remove duplicate nonempty lines from input.","var lines=input.split(/\\r?\\n/); var seen=Object.create(null); var result=[]; for(var i=0;i<lines.length;i++){var line=lines[i];if(line && !seen[line]){seen[line]=true;result.push(line);}} print(result.join('\\n'));",true)
    )
}
