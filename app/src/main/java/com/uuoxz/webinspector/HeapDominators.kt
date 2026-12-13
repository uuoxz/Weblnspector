package com.uuoxz.webinspector

/** Reachable strong-edge graph, root at zero. Iterative reverse postorder dominators. */
internal object HeapDominators {
    data class Result(val parent:IntArray,val retained:LongArray)
    fun compute(edges:Array<IntArray>,sizes:LongArray):Result {
        val n=edges.size;require(n in 1..200_000&&sizes.size==n&&sizes.all{it>=0});require(edges.sumOf{it.size.toLong()}<=1_000_000)
        val seen=BooleanArray(n);val stack=IntArray(n);val next=IntArray(n);val post=ArrayList<Int>(n);var depth=0;stack[0]=0;seen[0]=true
        while(depth>=0){val u=stack[depth];if(next[depth]<edges[u].size){val v=edges[u][next[depth]++];require(v in 0 until n);if(!seen[v]){seen[v]=true;depth++;stack[depth]=v;next[depth]=0}}else{post.add(u);depth--}}
        val order=post.asReversed();val rank=IntArray(n){-1};order.forEachIndexed{i,v->rank[v]=i};val pred=Array(n){ArrayList<Int>()};for(u in order)for(v in edges[u])pred[v].add(u)
        val dom=IntArray(n){-1};dom[0]=0;var budget=20_000_000L
        fun intersect(a:Int,b:Int):Int {var x=a;var y=b;while(x!=y){require(--budget>0){"Dominator analysis complexity limit"};while(rank[x]>rank[y]){require(--budget>0);x=dom[x]};while(rank[y]>rank[x]){require(--budget>0);y=dom[y]}};return x}
        var changed=true;while(changed){changed=false;for(i in 1 until order.size){val v=order[i];var d=-1;for(p in pred[v]){require(--budget>0){"Dominator analysis complexity limit"};if(dom[p]>=0)d=if(d<0)p else intersect(d,p)};if(d>=0&&dom[v]!=d){dom[v]=d;changed=true}}}
        val retained=LongArray(n);order.forEach{retained[it]=sizes[it]};for(v in post){if(v!=0)retained[dom[v]]=Math.addExact(retained[dom[v]],retained[v])};dom[0]=-1;return Result(dom,retained)
    }
}
