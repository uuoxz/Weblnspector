package com.uuoxz.webinspector

import java.io.File
import java.io.FileOutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.URLDecoder
import java.util.zip.ZipInputStream
import kotlin.concurrent.thread

/**
 * Safe loopback-only browser for WebInspector offline-site ZIP exports.
 * It never uses WebView, never exposes arbitrary device files, and extracts only bounded relative paths.
 */
class OfflineArchivePreview private constructor(
    private val root: File,
    private val deleteRoot: Boolean = true,
) : AutoCloseable {
    private val socket = ServerSocket().apply {
        reuseAddress = true
        bind(InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 8)
    }
    val url: String = "http://127.0.0.1:${socket.localPort}/"

    private val worker = thread(isDaemon = true, name = "wi-offline-preview") {
        while (!socket.isClosed) {
            try {
                socket.accept().use { client ->
                    client.soTimeout = 4_000
                    val input = client.getInputStream()
                    val header = java.io.ByteArrayOutputStream()
                    var tail = 0
                    while (header.size() < 16_384) {
                        val b = input.read()
                        if (b < 0) break
                        header.write(b)
                        tail = (tail shl 8) or b
                        if (tail == 0x0d0a0d0a) break
                    }
                    val request = header.toString(Charsets.ISO_8859_1.name()).substringBefore("\r\n")
                    val parts = request.split(' ')
                    val method = parts.getOrNull(0).orEmpty()
                    val rawPath = parts.getOrNull(1).orEmpty().substringBefore('?')
                    val relative = safeRequestPath(rawPath)
                    val target = relative?.let { File(root, it) }?.takeIf { it.isFile && isInside(root, it) }
                    val body = target?.takeIf { it.length() <= MAX_FILE_BYTES }?.readBytes()
                    val ok = body != null && method in setOf("GET", "HEAD")
                    val payload = if (ok) body!! else "Not found".toByteArray()
                    val type = if (ok) contentType(target!!) else "text/plain; charset=utf-8"
                    val response = buildString {
                        append("HTTP/1.1 ").append(if (ok) "200 OK" else "404 Not Found").append("\r\n")
                        append("Content-Type: ").append(type).append("\r\n")
                        append("Content-Length: ").append(payload.size).append("\r\n")
                        append("Cache-Control: no-store\r\n")
                        append("X-Content-Type-Options: nosniff\r\n")
                        append("Referrer-Policy: no-referrer\r\n")
                        append("Content-Security-Policy: ")
                        if (type.startsWith("text/html")) append("sandbox allow-scripts; ")
                        append("default-src 'self' data:; connect-src 'none'; object-src 'none'; frame-src 'none'; form-action 'none'; base-uri 'none'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; font-src 'self' data:; media-src 'self'\r\n")
                        append("Connection: close\r\n\r\n")
                    }
                    client.getOutputStream().use { out ->
                        out.write(response.toByteArray(Charsets.ISO_8859_1))
                        if (method != "HEAD") out.write(payload)
                        out.flush()
                    }
                }
            } catch (_: Exception) {
                if (socket.isClosed) break
            }
        }
    }

    override fun close() {
        runCatching { socket.close() }
        if (deleteRoot) runCatching { root.deleteRecursively() }
    }

    companion object {
        private const val MAX_ENTRIES = 5_000
        private const val MAX_TOTAL_BYTES = 512L * 1024 * 1024
        private const val MAX_FILE_BYTES = 64L * 1024 * 1024

        fun fromZip(zipFile: File, cacheDir: File): OfflineArchivePreview {
            require(zipFile.isFile && zipFile.length() in 1..MAX_TOTAL_BYTES) { "Invalid archive size" }
            val root = File(cacheDir, "offline-preview-${System.nanoTime()}").apply { mkdirs() }
            val canonicalRoot = root.canonicalFile
            var entries = 0
            var total = 0L
            try {
                ZipInputStream(zipFile.inputStream().buffered()).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        entries++
                        require(entries <= MAX_ENTRIES) { "Too many archive entries" }
                        require(!entry.isDirectory || entry.size <= 0) { "Invalid directory entry" }
                        val name = entry.name.replace('\\', '/')
                        require(name.isNotBlank() && !name.startsWith('/') && !name.contains("\u0000")) { "Unsafe archive path" }
                        require(name.split('/').none { it == ".." || it.isBlank() }) { "Unsafe archive path" }
                        val out = File(canonicalRoot, name).canonicalFile
                        require(isInside(canonicalRoot, out)) { "ZIP Slip blocked" }
                        if (entry.isDirectory) {
                            out.mkdirs()
                        } else {
                            out.parentFile?.mkdirs()
                            FileOutputStream(out).use { output ->
                                val buffer = ByteArray(32 * 1024)
                                var fileBytes = 0L
                                while (true) {
                                    val n = zip.read(buffer)
                                    if (n < 0) break
                                    fileBytes += n
                                    total += n
                                    require(fileBytes <= MAX_FILE_BYTES) { "Archive file too large" }
                                    require(total <= MAX_TOTAL_BYTES) { "Archive expands beyond safety limit" }
                                    output.write(buffer, 0, n)
                                }
                            }
                        }
                        zip.closeEntry()
                    }
                }
                require(entries > 0) { "Empty archive" }
                val entryPoint = listOf("index.html", "p0/index.html").map { File(canonicalRoot, it) }.firstOrNull { it.isFile }
                    ?: canonicalRoot.walkTopDown().firstOrNull { it.isFile && it.name.equals("index.html", true) }
                    ?: error("Archive has no index.html")
                if (entryPoint.parentFile != canonicalRoot) {
                    val launcher = File(canonicalRoot, "index.html")
                    val rel = canonicalRoot.toPath().relativize(entryPoint.toPath()).toString().replace(File.separatorChar, '/')
                    val encoded = rel.split('/').joinToString("/") { java.net.URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
                    launcher.writeText("<!doctype html><meta charset=utf-8><meta http-equiv=refresh content=\"0;url=$encoded\"><a href=\"$encoded\">Open archive</a>")
                }
                return OfflineArchivePreview(canonicalRoot)
            } catch (t: Throwable) {
                root.deleteRecursively()
                throw t
            }
        }

        private fun safeRequestPath(raw: String): String? {
            val decoded = runCatching { URLDecoder.decode(raw.ifBlank { "/" }, "UTF-8") }.getOrNull() ?: return null
            val path = decoded.removePrefix("/").ifBlank { "index.html" }.replace('\\', '/')
            if (path.contains('\u0000') || path.split('/').any { it == ".." || it.isBlank() }) return null
            return path
        }

        private fun isInside(root: File, file: File): Boolean {
            val r = root.canonicalPath.trimEnd(File.separatorChar) + File.separator
            val f = file.canonicalPath
            return f == root.canonicalPath || f.startsWith(r)
        }

        private fun contentType(file: File): String = when (file.extension.lowercase()) {
            "html", "htm" -> "text/html; charset=utf-8"
            "css" -> "text/css; charset=utf-8"
            "js", "mjs" -> "text/javascript; charset=utf-8"
            "json" -> "application/json; charset=utf-8"
            "svg" -> "image/svg+xml"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "ico" -> "image/x-icon"
            "woff" -> "font/woff"
            "woff2" -> "font/woff2"
            "ttf" -> "font/ttf"
            "otf" -> "font/otf"
            "mp3" -> "audio/mpeg"
            "ogg" -> "audio/ogg"
            "mp4" -> "video/mp4"
            "webm" -> "video/webm"
            "txt", "md" -> "text/plain; charset=utf-8"
            else -> "application/octet-stream"
        }
    }
}
