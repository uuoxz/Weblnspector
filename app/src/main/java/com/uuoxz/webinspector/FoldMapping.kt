package com.uuoxz.webinspector

/** Maps UTF-16 editor offsets across collapsed ranges, without changing source text. */
internal class FoldMapping(val length:Int,ranges:List<Pair<Int,Int>>){
    val folds:List<Pair<Int,Int>> = buildList {
        var end=0
        for((s,e) in ranges.sortedWith(compareBy<Pair<Int,Int>>{it.first}.thenByDescending{it.second})){
            if(s>=end&&s>=0&&e<=length&&e-s>1){add(s to e);end=e}
        }
    }
    val visibleLength=length-folds.sumOf{it.second-it.first-1}
    fun originalToVisible(offset:Int):Int {
        val p=offset.coerceIn(0,length);var removed=0
        for((s,e) in folds){if(p<=s)break;if(p<e)return s-removed;removed+=e-s-1}
        return p-removed
    }
    fun visibleToOriginal(offset:Int):Int {
        val p=offset.coerceIn(0,visibleLength);var removed=0
        for((s,e) in folds){if(p<=s-removed)break;removed+=e-s-1}
        return p+removed
    }
    /** Reject a direct edit to hidden source; users can explicitly unfold first. */
    fun touchesHidden(before:String,after:String):Boolean{
        if(before==after)return false
        var start=0;val min=minOf(before.length,after.length)
        while(start<min&&before[start]==after[start])start++
        var suffix=0
        while(suffix<min-start&&before[before.lastIndex-suffix]==after[after.lastIndex-suffix])suffix++
        val end=before.length-suffix
        return folds.any{(s,e)->if(start==end)start>s&&start<e else start<e&&end>s}
    }
}
