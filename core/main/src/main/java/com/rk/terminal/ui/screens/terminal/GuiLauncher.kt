package com.rk.terminal.ui.screens.terminal

import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.rk.libcommons.child
import com.rk.libcommons.kaliDir
import com.rk.terminal.ui.screens.settings.WorkingMode
import com.termux.terminal.TerminalSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

object GuiLauncher {
    private val scope = CoroutineScope(Dispatchers.Main)
    private var waiter: Job? = null
    private var server: Process? = null

    fun open(context: Context, mode: Int?, session: TerminalSession?) {
        val kali = kaliDir()
        if (mode != WorkingMode.KALI || session == null || !kali.child(".installed").exists()) {
            toast(context, "Pehle Kali session kholo")
            return
        }
        if (server?.isAlive == true && xfceRunning()) {
            showWindow(context)
            return
        }
        if (waiter?.isActive == true) {
            toast(context, "GUI setup chal raha hai, terminal dekho")
            return
        }

        val app = context.applicationContext
        val ready = kali.child("tmp/.gui-ready")
        val failed = kali.child("tmp/.gui-failed")
        ready.delete()
        failed.delete()

        if (!xfceRunning()) {
            kali.child("root/.gui-setup.sh").writeText(
                app.assets.open("gui-setup.sh").bufferedReader().use { it.readText() })
            // \u0015 = adhuri typed line saaf karo
            session.write("\u0015bash /root/.gui-setup.sh\r")
        } else {
            ready.createNewFile()
        }

        waiter = scope.launch {
            while (!ready.exists() && !failed.exists() && session.isRunning) delay(2000)
            if (!ready.exists()) return@launch
            runCatching {
                startServer(app, kali)
                showWindow(app)
            }.onFailure { toast(app, "X11 error: ${it.message}") }
        }
    }

    private fun startServer(context: Context, kali: File) {
        if (server?.isAlive == true) return
        val tmp = kali.child("tmp").apply { mkdirs() }
        tmp.child(".X0-lock").delete()
        tmp.child(".X11-unix/X0").delete()

        val info = context.applicationInfo
        server = ProcessBuilder("/system/bin/app_process", "/", "com.termux.x11.CmdEntryPoint", ":0")
            .redirectErrorStream(true)
            .redirectOutput(tmp.child("x11.log"))
            .apply {
                environment().apply {
                    remove("LD_LIBRARY_PATH")
                    remove("LD_PRELOAD")
                    put("CLASSPATH", info.sourceDir)
                    put("XLORIE_LIB", "${info.nativeLibraryDir}/libXlorie.so")
                    put("TMPDIR", tmp.absolutePath)
                    put("XKB_CONFIG_ROOT", kali.child("usr/share/X11/xkb").absolutePath)
                }
            }
            .start()
    }

    private fun showWindow(context: Context) {
        context.startActivity(
            Intent().setClassName(context, "com.termux.x11.MainActivity")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        )
    }

    private fun xfceRunning(): Boolean = File("/proc").listFiles().orEmpty().any { dir ->
        dir.name.all { it.isDigit() } && runCatching {
            File(dir, "cmdline").readText().contains("xfce4-session")
        }.getOrDefault(false)
    }

    private fun toast(context: Context, text: String) =
        Toast.makeText(context, text, Toast.LENGTH_LONG).show()
}
