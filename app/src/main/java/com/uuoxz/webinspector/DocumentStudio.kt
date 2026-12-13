package com.uuoxz.webinspector

import org.jsoup.Jsoup

object DocumentStudio {
    fun select(html:String,base:String,selector:String):String {
        require(selector.length in 1..500)
        val nodes=Jsoup.parse(html,base).select(selector)
        return "Совпадений: ${nodes.size}\n\n"+nodes.take(100).joinToString("\n\n"){it.outerHtml().take(1200)}.take(100_000)
    }
    fun setInlineStyle(html:String,base:String,selector:String,style:String):String {
        require(selector.length in 1..500&&style.length<=4000)
        val doc=Jsoup.parse(html,base);doc.select(selector).attr("style",style);return doc.outerHtml().also{require(it.length<=200_000){"Результат больше лимита редактора"}}
    }
    fun audit(html:String,base:String):String {
        val d=Jsoup.parse(html,base);val title=d.title();val desc=d.selectFirst("meta[name=description]")?.attr("content").orEmpty();val images=d.select("img");val missing=images.count{!it.hasAttr("alt")};val h1=d.select("h1").size;val viewport=d.select("meta[name=viewport]").isNotEmpty();val lang=d.selectFirst("html")?.attr("lang").orEmpty()
        return buildString{appendLine("Статический HTML-аудит (не Lighthouse)");appendLine("Title: ${title.ifBlank{"отсутствует"}} (${title.length})");appendLine("Description: ${desc.ifBlank{"отсутствует"}} (${desc.length})");appendLine("H1: $h1");appendLine("Viewport: $viewport");appendLine("Lang: ${lang.ifBlank{"отсутствует"}}");appendLine("Изображения без alt: $missing / ${images.size}");appendLine("Скрипты: ${d.select("script").size}");appendLine("CSS: ${d.select("link[rel=stylesheet],style").size}");appendLine("Canonical: ${d.selectFirst("link[rel=canonical]")?.attr("href").orEmpty()}");appendLine("Формы: ${d.select("form").size}");appendLine("Размер HTML: ${html.toByteArray().size} bytes")}
    }
}
