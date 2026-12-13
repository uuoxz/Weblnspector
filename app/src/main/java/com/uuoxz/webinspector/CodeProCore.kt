package com.uuoxz.webinspector

/** Native editor operations: UTF-16 offsets match Compose selection. */
internal object CodeProCore {
    const val MAX_FILE=2_000_000
    const val PAGE=12000
    data class Slice(val start:Int,val end:Int)
    fun slices(text:String):List<Slice>{
        if(text.isEmpty())return listOf(Slice(0,0))
        val out=ArrayList<Slice>();var start=0
        while(start<text.length){var end=minOf(start+PAGE,text.length)
            if(end<text.length){val nl=text.lastIndexOf('\n',end-1);if(nl>start+PAGE/2)end=nl+1
                if(end>start&&Character.isHighSurrogate(text[end-1])&&Character.isLowSurrogate(text[end]))end--}
            out.add(Slice(start,end));start=end
        };return out
    }
    fun patch(text:String,s:Slice,replacement:String):String{require(s.start in 0..s.end&&s.end<=text.length);require(text.length-s.end+s.start+replacement.length<=MAX_FILE){"File exceeds editor limit"};return text.replaceRange(s.start,s.end,replacement)}
    fun prefix(text:String,position:Int):IntRange{val end=position.coerceIn(0,text.length);var start=end;while(start>0&&(text[start-1].isLetterOrDigit()||text[start-1] in "_-$"))start--;return start until end}
    fun complete(text:String,position:Int,language:String):List<String>{val p=prefix(text,position);val word=text.substring(p.first,position.coerceIn(0,text.length));if(word.isEmpty())return emptyList();val local=Regex("[A-Za-z_][A-Za-z0-9_-]{1,80}").findAll(text).map{it.value}.filter{it.startsWith(word,true)&&it!=word}.take(400).distinct().take(20).toList();val additional=when(language){"HTML"->"class id aria-label href src role alt data-type section article details summary picture source video audio";"CSS"->"background-color box-shadow container-type grid-template-columns font-weight line-height overflow aspect-ratio color-scheme";"JS","TS"->"addEventListener querySelector querySelectorAll getElementById setTimeout setInterval map filter reduce forEach localStorage JSON stringify parse";else->"true false null"};return (ProCore.suggestions(word,if(language=="TS")"JS" else language)+additional.split(' ').filter{it.startsWith(word,true)&&it!=word}+local).distinct().take(16)}
    data class Mapping(val generatedLine:Int,val generatedColumn:Int,val source:Int,val line:Int,val column:Int,val name:Int?)
    /** Source Map v3, basic maps. Unmapped segments intentionally break nearest lookup. */
    fun mappings(encoded:String):List<Mapping>{require(encoded.length<=2_000_000);val out=ArrayList<Mapping>();var source=0;var line=0;var col=0;var name=0
        val alphabet="ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        fun decode(s:String):List<Int>{val result=ArrayList<Int>();var v=0L;var shift=0;for(c in s){val d=alphabet.indexOf(c);require(d>=0&&shift<=30){"Invalid VLQ"};v=v or ((d and 31).toLong() shl shift);if(d and 32!=0){shift+=5}else{require(v<=4294967294L);val n=(v shr 1).toInt();result.add(if(v and 1L==1L)-n else n);v=0;shift=0}};require(shift==0);return result}
        fun add(a:Int,b:Int):Int{val v=a.toLong()+b;require(v in 0..Int.MAX_VALUE.toLong());return v.toInt()}
        encoded.split(';').forEachIndexed{gl,row->var gc=0;row.split(',').filter{it.isNotEmpty()}.forEach{segment->val a=decode(segment);require(a.size in setOf(1,4,5));require(a[0]>=0);gc=add(gc,a[0]);if(a.size==1)out.add(Mapping(gl,gc,-1,0,0,null))else{source=add(source,a[1]);line=add(line,a[2]);col=add(col,a[3]);val n=if(a.size==5){name=add(name,a[4]);name}else null;out.add(Mapping(gl,gc,source,line,col,n))};require(out.size<=300000)}};return out}
    fun lookup(m:List<Mapping>,line:Int,column:Int):Mapping?=m.lastOrNull{it.generatedLine==line&&it.generatedColumn<=column}?.takeIf{it.source>=0}
    fun reverse(m:List<Mapping>,source:Int,line:Int,column:Int):Mapping? = m.asSequence().filter{it.source==source&&it.line==line&&it.column>=column}.minWithOrNull(compareBy<Mapping>{it.column}.thenBy{it.generatedLine}.thenBy{it.generatedColumn})
    data class Heap(val count:Long,val bytes:Long)
    fun delta(a:Map<String,Heap>,b:Map<String,Heap>):List<Pair<String,Heap>> = (a.keys+b.keys).map{n->val x=a[n]?:Heap(0,0);val y=b[n]?:Heap(0,0);n to Heap(y.count-x.count,y.bytes-x.bytes)}.sortedByDescending{kotlin.math.abs(it.second.bytes)}
    data class Frame(val id:Int,val label:String,val depth:Int,val start:Double,val end:Double)
    /** Reconstruct sampled stacks, merging contiguous frames. Units: microseconds. */
    fun flame(labels:Map<Int,String>,parents:Map<Int,Int>,samples:List<Int>,deltas:List<Double>):List<Frame>{require(samples.size==deltas.size&&samples.size<=300000);val out=ArrayList<Frame>();var time=0.0;var active=emptyList<Frame>()
        for(i in samples.indices){val duration=deltas[i];require(duration.isFinite()&&duration>=0);var n=samples[i];val path=ArrayList<Int>();val seen=HashSet<Int>();while(n in labels&&seen.add(n)&&path.size<128){path.add(n);n=parents[n]?:break};path.reverse();var common=0;while(common<active.size&&common<path.size&&active[common].id==path[common])common++;for(j in active.lastIndex downTo common)out.add(active[j].copy(end=time));active=active.take(common)+path.drop(common).mapIndexed{j,id->Frame(id,labels[id].orEmpty(),j+common,time,time)};time+=duration;require(out.size<=300000){"Profile too complex"}}
        out.addAll(active.map{it.copy(end=time)});return out.filter{it.end>it.start}}
}
