package com.uuoxz.webinspector

import android.content.Context
import android.os.Binder
import android.os.Build
import android.os.Process
import android.os.StatFs
import java.io.File

/**
 * Shizuku/Sui UserService with a deliberately fixed, read-only diagnostics API.
 * It does not expose a shell, arbitrary paths, writes, or plugin-controlled calls.
 */
class DeviceDiagnosticsService(private val context:Context):IDeviceDiagnostics.Stub(){
    private val owner=context.applicationInfo.uid
    private fun allowed(){check(Binder.getCallingUid()==owner){"Unexpected diagnostic caller"}}
    private fun read(path:String,limit:Int=16_384)=runCatching{File(path).inputStream().use{readBounded(it,limit).toString(Charsets.UTF_8)}}.getOrDefault("Unavailable")
    private fun disk(path:String):String=runCatching{val s=StatFs(path);"$path total=${s.totalBytes} free=${s.availableBytes} block=${s.blockSizeLong}"}.getOrElse{"$path unavailable"}
    private fun processes():String{
        val rows=File("/proc").listFiles()?.asSequence()?.filter{it.name.all(Char::isDigit)}?.take(256)?.mapNotNull{dir->
            runCatching{
                val status=read("${dir.path}/status",4096)
                val name=status.lineSequence().firstOrNull{it.startsWith("Name:")}?.substringAfter(':')?.trim().orEmpty()
                val uid=status.lineSequence().firstOrNull{it.startsWith("Uid:")}?.substringAfter(':')?.trim()?.substringBefore('\t').orEmpty()
                val rss=status.lineSequence().firstOrNull{it.startsWith("VmRSS:")}?.substringAfter(':')?.trim().orEmpty()
                val cmd=read("${dir.path}/cmdline",2048).replace('\u0000',' ').trim().ifBlank{name}
                "pid=${dir.name} uid=$uid rss=$rss cmd=${cmd.take(180)}"
            }.getOrNull()
        }?.toList().orEmpty()
        return if(rows.isEmpty())"Unavailable" else rows.joinToString("\n")
    }
    private fun installedApps():String=runCatching{
        context.packageManager.getInstalledApplications(0).asSequence().take(512).map{"${it.packageName} uid=${it.uid} system=${(it.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM)!=0}"}.joinToString("\n")
    }.getOrDefault("Unavailable")
    override fun snapshot():String{
        allowed()
        val fields=setOf("MemTotal","MemAvailable","SwapTotal","SwapFree","Buffers","Cached","SReclaimable","Shmem","Dirty","Writeback")
        val mem=read("/proc/meminfo").lineSequence().filter{it.substringBefore(':') in fields}.joinToString("\n")
        val vm=read("/proc/vmstat",64*1024).lineSequence().filter{it.substringBefore(' ') in setOf("pgfault","pgmajfault","pswpin","pswpout","oom_kill")}.joinToString("\n")
        return buildString{
            appendLine("Service UID: ${Process.myUid()} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("== Memory ==");appendLine(mem.ifBlank{"Unavailable"})
            appendLine("== Pressure ==");appendLine("memory: ${read("/proc/pressure/memory",2048).take(2048)}");appendLine("cpu: ${read("/proc/pressure/cpu",2048).take(2048)}");appendLine("io: ${read("/proc/pressure/io",2048).take(2048)}")
            appendLine("== CPU / uptime ==");appendLine(read("/proc/loadavg",256).take(256));appendLine(read("/proc/stat",8192).lineSequence().take(20).joinToString("\n"));appendLine("online=${read("/sys/devices/system/cpu/online",256).take(256)}");appendLine("uptime=${read("/proc/uptime",256).take(256)}")
            appendLine("== Storage / I-O ==");appendLine(disk("/data"));appendLine(disk("/storage/emulated/0"));appendLine(read("/proc/diskstats",32*1024).take(32*1024));appendLine("file-nr=${read("/proc/sys/fs/file-nr",256).take(256)}")
            appendLine("== VM counters ==");appendLine(vm.take(4096))
            appendLine("== Network sockets (kernel tables) ==");for(p in listOf("/proc/net/tcp","/proc/net/tcp6","/proc/net/udp","/proc/net/udp6","/proc/net/unix")){appendLine("-- $p");appendLine(read(p,24*1024).lineSequence().take(128).joinToString("\n"))}
            appendLine("== Processes (bounded) ==");appendLine(processes())
            appendLine("== Installed applications (bounded) ==");appendLine(installedApps())
        }.take(512*1024)
    }
    override fun destroy(){check(Binder.getCallingUid() in setOf(owner,0,2000,Process.myUid()));Process.killProcess(Process.myPid())}
}
