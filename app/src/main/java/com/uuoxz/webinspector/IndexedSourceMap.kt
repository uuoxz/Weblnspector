package com.uuoxz.webinspector
import org.json.JSONArray
import org.json.JSONObject
/** Inline indexed Source Map v3. External section URLs are not fetched. */
internal object IndexedSourceMap {
    fun parse(input:JSONObject):Pair<JSONObject,List<CodeProCore.Mapping>> {
        val sources=JSONArray();val contents=JSONArray();val names=JSONArray();val mappings=ArrayList<CodeProCore.Mapping>()
        fun walk(o:JSONObject,line:Int,col:Int,depth:Int){
            require(depth<=8&&o.optInt("version")==3);val sections=o.optJSONArray("sections")
            if(sections!=null){require(sections.length()<=1000);var lastLine=-1;var lastCol=-1;for(i in 0 until sections.length()){val s=sections.getJSONObject(i);val off=s.getJSONObject("offset");val l=off.getInt("line");val c=off.getInt("column");require(l>=0&&c>=0&&(l>lastLine||(l==lastLine&&c>lastCol))){"Unordered section offsets"};require(!s.has("url")){"External section URL not supported"};lastLine=l;lastCol=c;val al=Math.addExact(line,l);val ac=if(l==0)Math.addExact(col,c)else c;require(mappings.lastOrNull()?.let{it.generatedLine<al||(it.generatedLine==al&&it.generatedColumn<ac)||(it.generatedLine==al&&it.generatedColumn==ac&&it.source==-1)}!=false){"Overlapping source map sections"};mappings.add(CodeProCore.Mapping(al,ac,-1,0,0,null));walk(s.getJSONObject("map"),al,ac,depth+1)};return}
            val src=o.getJSONArray("sources");val content=o.optJSONArray("sourcesContent");val ns=o.optJSONArray("names")?:JSONArray();val sourceBase=sources.length();val nameBase=names.length();require(sourceBase+src.length()<=10000&&nameBase+ns.length()<=100000)
            val root=o.optString("sourceRoot");for(i in 0 until src.length()){val name=src.getString(i);sources.put(if(root.isBlank()||name.contains("://")||name.startsWith("/"))name else root.trimEnd('/')+"/"+name);contents.put(content?.opt(i)?:JSONObject.NULL)};for(i in 0 until ns.length())names.put(ns.getString(i))
            for(m in CodeProCore.mappings(o.getString("mappings"))){require(m.source==-1||m.source in 0 until src.length());require(m.name==null||m.name in 0 until ns.length());mappings.add(m.copy(generatedLine=Math.addExact(line,m.generatedLine),generatedColumn=if(m.generatedLine==0)Math.addExact(col,m.generatedColumn)else m.generatedColumn,source=if(m.source<0)-1 else sourceBase+m.source,name=m.name?.let{nameBase+it}));require(mappings.size<=300000)}
        }
        walk(input,0,0,0);return JSONObject().put("version",3).put("sources",sources).put("sourcesContent",contents).put("names",names) to mappings
    }
}
