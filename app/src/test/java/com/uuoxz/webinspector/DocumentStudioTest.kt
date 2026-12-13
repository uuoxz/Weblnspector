package com.uuoxz.webinspector
import org.junit.Test
import org.junit.Assert.*
class DocumentStudioTest {
    private val html="<html lang='en'><head><title>Demo</title></head><body><h1>Test</h1><img src='/test.png'></body></html>"
    private val url="https://example.com/"
    @Test fun selectors(){assertTrue(DocumentStudio.select(html,url,"h1").contains("<h1>Test</h1>"))}
    @Test fun style(){assertTrue(DocumentStudio.setInlineStyle(html,url,"h1","color:red").contains("style=\"color:red\""))}
    @Test fun audit(){assertTrue(DocumentStudio.audit(html,url).contains("Изображения без alt: 1 / 1"))}
}
