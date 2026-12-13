package com.uuoxz.webinspector
fun main(){var count=0;fun checkCase(name:String,ok:Boolean){check(ok){name};println("PASS $name");count++}
    val m=FoldMapping(12,listOf(2 to 6,8 to 11,3 to 4,-1 to 1,11 to 20))
    checkCase("non-overlapping outer ranges",m.folds==listOf(2 to 6,8 to 11))
    checkCase("visible length",m.visibleLength==7)
    checkCase("collapse start",m.originalToVisible(2)==2&&m.originalToVisible(4)==2)
    checkCase("collapse end",m.originalToVisible(6)==3&&m.visibleToOriginal(3)==6)
    checkCase("round trip visible positions",(0..m.visibleLength).all{m.originalToVisible(m.visibleToOriginal(it))==it})
    checkCase("monotonic original",(0 until 12).all{m.originalToVisible(it)<=m.originalToVisible(it+1)})
    val s="abcdefghijkl"
    checkCase("visible edit",!m.touchesHidden(s,"Z"+s.substring(1)))
    checkCase("hidden deletion",m.touchesHidden(s,s.removeRange(3,4)))
    checkCase("hidden insertion",m.touchesHidden(s,s.substring(0,4)+"Z"+s.substring(4)))
    checkCase("no fold",FoldMapping(2,emptyList()).visibleToOriginal(2)==2)
    println("$count/$count folding checks passed")
}
