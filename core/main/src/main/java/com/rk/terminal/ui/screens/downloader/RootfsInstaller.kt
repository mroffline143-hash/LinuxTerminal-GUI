package com.rk.terminal.ui.screens.downloader

import android.system.Os
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import java.io.File

/** .tar.xz / .tar.gz ko Java me extract karta hai (Android me xz nahi hota). */
fun installRootfs(archive: File, dest: File, onFile: (Int) -> Unit) {
    dest.deleteRecursively()
    dest.mkdirs()
    val root = dest.canonicalPath
    val input = archive.inputStream().buffered()
    val unzipped = if (archive.name.endsWith(".xz")) XZCompressorInputStream(input) else GzipCompressorInputStream(input)
    val hardLinks = mutableListOf<Pair<File, String>>()

    // "kali-arm64/usr/..." -> "usr/..."
    fun strip(name: String): String {
        val n = name.removePrefix("./").trimEnd('/')
        return if (n.startsWith("kali-")) n.substringAfter('/', "") else n
    }
    fun resolve(path: String): File {
        val f = File(dest, path)
        val parent = f.parentFile!!.canonicalPath
        require(parent == root || parent.startsWith("$root/")) { "Unsafe path: $path" }
        return f
    }

    TarArchiveInputStream(unzipped).use { tar ->
        var count = 0
        while (true) {
            val e = tar.nextEntry ?: break
            val path = strip(e.name)
            if (path.isEmpty()) continue
            val out = resolve(path)
            out.parentFile!!.mkdirs()
            when {
                e.isDirectory -> out.mkdirs()
                e.isSymbolicLink -> { out.delete(); Os.symlink(e.linkName, out.path) }
                e.isLink -> hardLinks.add(out to strip(e.linkName))
                e.isFile -> {
                    out.delete()
                    out.outputStream().use { tar.copyTo(it) }
                    Os.chmod(out.path, (e.mode and 511) or 384)
                }
            }
            if (++count % 200 == 0) onFile(count)
        }
    }
    // Android hard link allow nahi karta, isliye copy
    for ((out, target) in hardLinks) {
        val src = resolve(target)
        src.copyTo(out, overwrite = true)
        out.setExecutable(src.canExecute(), false)
    }
    check(File(dest, "usr/bin/bash").exists()) { "Ye Kali rootfs nahi lag raha" }
    File(dest, ".installed").createNewFile()
}
