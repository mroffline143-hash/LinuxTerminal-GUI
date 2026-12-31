package com.rk.terminal.ui.screens.downloader

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import com.rk.settings.Settings
import com.rk.terminal.ui.routes.MainActivityRoutes
import com.rk.terminal.ui.screens.settings.WorkingMode
import android.os.Build
import android.os.Environment
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.rk.libcommons.*
import com.rk.terminal.ui.activities.terminal.MainActivity
import com.rk.terminal.ui.screens.terminal.Rootfs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.net.UnknownHostException

@Composable
fun Downloader(
    modifier: Modifier = Modifier,
    mainActivity: MainActivity,
    navController: NavHostController
) {
    val context = LocalContext.current
    var progress by remember { mutableFloatStateOf(0f) }
    var progressText by remember { mutableStateOf("Installing") }
    var needsDownload by remember { mutableStateOf(false) }

    val arch = when (Build.SUPPORTED_ABIS.first()) { "arm64-v8a" -> "arm64"; "x86_64" -> "amd64"; else -> "armhf" }
    var source by remember { mutableStateOf("https://kali.download/nethunter-images/current/rootfs/kali-nethunter-rootfs-minimal-$arch.tar.xz") }
    var attempt by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    var permissionWait by remember { mutableStateOf<Job?>(null) }

    // Permission ke time app band ho gayi thi to yahin se install resume hoga
    LaunchedEffect(Unit) {
        val pending = pendingInstall(context) ?: return@LaunchedEffect
        setPendingInstall(context, null)
        source = pending
        if (Build.VERSION.SDK_INT >= 30 && Environment.isExternalStorageManager()) attempt++
    }

    // Extracting ke beech back dabane se install na toote
    BackHandler(enabled = busy) { toast("Install chal raha hai, rukiye") }

    LaunchedEffect(attempt) {
        if (attempt == 0) return@LaunchedEffect
        busy = true

        try {
            val abi = Build.SUPPORTED_ABIS.firstOrNull {
                it in abiMap
            } ?: throw RuntimeException("Unsupported CPU")

            val filesToDownload = listOf(
                "libtalloc.so.2" to abiMap[abi]!!.talloc,
                "proot" to abiMap[abi]!!.proot
            ).map { (name, url) -> DownloadFile(url, Rootfs.reTerminal.child(name)) }

            needsDownload = true

            // APK me bundled naya Termux proot (TCGETS2 fix) use karo
            val bundled = context.assets.list("termux").orEmpty()
            bundled.forEach { name ->
                val out = Rootfs.reTerminal.child(name)
                context.assets.open("termux/$name").use { i -> out.outputStream().use { i.copyTo(it) } }
                localBinDir().child(name).delete()
                localLibDir().child(name).delete()
            }

            setupEnvironment(
                filesToDownload,
                onProgress = { completed, total, currentProgress ->
                    if (needsDownload) {
                        progress = ((completed + currentProgress) / total).coerceIn(0f, 1f)
                        progressText = "Downloading.. ${(progress * 100).toInt()}%"
                    }
                },
                onComplete = { },
                onError = { error ->
                    toast(if (error is UnknownHostException) "Network Error" else "Setup Failed: ${error.message}")
                }
            )

            check(filesToDownload.all { it.outputFile.exists() }) { "proot download fail" }
            val src = source.trim()
            withContext(Dispatchers.IO) {
                val archive = if (src.startsWith("http://") || src.startsWith("https://")) {
                    val name = if (src.endsWith(".gz")) "rootfs.tar.gz" else "rootfs.tar.xz"
                    Rootfs.reTerminal.child(name).also { file ->
                        downloadFile(src, file) { done, total ->
                            progress = if (total > 0) done.toFloat() / total else 0f
                            progressText = "Downloading rootfs ${(progress * 100).toInt()}%"
                        }
                    }
                } else {
                    File(src).also { require(it.canRead()) { "File nahi mili ya storage permission nahi hai" } }
                }
                progressText = "Extracting..."
                installRootfs(archive, kaliDir()) { progressText = "Extracting... $it files" }
                if (archive.parentFile == Rootfs.reTerminal) archive.delete()
            }
            Rootfs.isDownloaded.value = true
            // Purani Android shell hata ke seedha Kali terminal kholo
            Settings.working_Mode = WorkingMode.KALI
            mainActivity.sessionBinder?.let { binder ->
                binder.terminateAllSessions()
                binder.getService().currentSession.value = Pair("main", WorkingMode.KALI)
            }
            toast("Kali install ho gaya")
            navController.popBackStack(MainActivityRoutes.MainScreen.route, inclusive = false)
        } catch (e: Throwable) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            toast(if (e is UnknownHostException) "Network Error" else "Setup Failed: ${e.message}")
        }
        busy = false
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
 Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (busy) {
                    Text(progressText)
                    Spacer(Modifier.height(16.dp))
                    if (progressText.startsWith("Extracting")) LinearProgressIndicator(Modifier.fillMaxWidth())
                    else LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                } else {
                    Text("Rootfs ka download link ya file path", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(value = source, onValueChange = { source = it }, modifier = Modifier.fillMaxWidth())
                    Text("Example: /storage/emulated/0/Download/kali-nethunter-rootfs-minimal-$arch.tar.xz", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = {
                        if (!source.trim().startsWith("http") && Build.VERSION.SDK_INT >= 30 && !Environment.isExternalStorageManager()) {
                            toast("All files access allow karein, install apne aap shuru hoga")
                            setPendingInstall(context, source.trim())
                            context.startActivity(android.content.Intent(
                                android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                android.net.Uri.parse("package:${context.packageName}")))
                            permissionWait?.cancel()
                            permissionWait = scope.launch {
                                repeat(240) {
                                    delay(500)
                                    if (Environment.isExternalStorageManager()) {
                                        // Settings screen band karke app wapas saamne lao
                                        context.startActivity(Intent(context, MainActivity::class.java)
                                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                                        setPendingInstall(context, null)
                                        attempt++
                                        return@launch
                                    }
                                }
                            }
                        } else attempt++
                    }) { Text("Install") }
                }
            }
    }
}

fun pendingInstall(context: Context): String? =
    context.getSharedPreferences("installer", Context.MODE_PRIVATE).getString("pending", null)

private fun setPendingInstall(context: Context, source: String?) {
    // commit(): app kill hone se pehle disk par likh jaye
    context.getSharedPreferences("installer", Context.MODE_PRIVATE).edit().putString("pending", source).commit()
}

private data class DownloadFile(val url: String, val outputFile: File)

private suspend fun setupEnvironment(
    filesToDownload: List<DownloadFile>,
    onProgress: (Int, Int, Float) -> Unit,
    onComplete: () -> Unit,
    onError: (Exception) -> Unit
) {
    withContext(Dispatchers.IO) {
        try {
            var completedFiles = 0
            val totalFiles = filesToDownload.size

            filesToDownload.forEach { file ->
                val outputFile = file.outputFile.apply { parentFile?.mkdirs() }
                if (!outputFile.exists()) {
                    downloadFile(file.url, outputFile) { downloaded, total ->
                        runOnUiThread { onProgress(completedFiles, totalFiles, downloaded.toFloat() / total) }
                    }
                }
                completedFiles++
                runOnUiThread { onProgress(completedFiles, totalFiles, 1f) }
                outputFile.setExecutable(true, false)
            }
            runOnUiThread { onComplete() }
        } catch (e: Exception) {
            filesToDownload.forEach { it.outputFile.delete() }
            withContext(Dispatchers.Main) { onError(e) }
        }
    }
}

private suspend fun downloadFile(url: String, outputFile: File, onProgress: (Long, Long) -> Unit) {
    withContext(Dispatchers.IO) {
        OkHttpClient().newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) throw Exception("Failed to download file: ${response.code}")

            val body = response.body ?: throw Exception("Empty response body")
            val totalBytes = body.contentLength()
            var downloadedBytes = 0L

            outputFile.outputStream().use { output ->
                body.byteStream().use { input ->
                    val buffer = ByteArray(8 * 1024)
                    var bytesRead: Int
                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        output.write(buffer, 0, bytesRead)
                        downloadedBytes += bytesRead
                        withContext(Dispatchers.Main) { onProgress(downloadedBytes, totalBytes) }
                    }
                }
            }
        }
    }
}

private val abiMap = mapOf(
    "x86_64" to AbiUrls(
        talloc = "https://raw.githubusercontent.com/Xed-Editor/Karbon-PackagesX/main/x86_64/libtalloc.so.2",
        proot = "https://raw.githubusercontent.com/Xed-Editor/Karbon-PackagesX/main/x86_64/proot"
    ),
    "arm64-v8a" to AbiUrls(
        talloc = "https://raw.githubusercontent.com/Xed-Editor/Karbon-PackagesX/main/aarch64/libtalloc.so.2",
        proot = "https://raw.githubusercontent.com/Xed-Editor/Karbon-PackagesX/main/aarch64/proot"
    ),
    "armeabi-v7a" to AbiUrls(
        talloc = "https://raw.githubusercontent.com/Xed-Editor/Karbon-PackagesX/main/arm/libtalloc.so.2",
        proot = "https://raw.githubusercontent.com/Xed-Editor/Karbon-PackagesX/main/arm/proot"
    )
)

private data class AbiUrls(val talloc: String, val proot: String)
