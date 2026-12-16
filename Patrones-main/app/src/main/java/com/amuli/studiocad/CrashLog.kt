package com.amuli.studiocad

import android.content.Context
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/**
 * Guarda el error que cierra la app para mostrarlo la próxima vez que se abra
 * (el teléfono no tiene logcat, así se puede copiar el texto exacto del fallo).
 */
object CrashLog {
    private const val FILE = "last_crash.txt"

    fun install(ctx: Context) {
        val app = ctx.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val sw = StringWriter()
                error.printStackTrace(PrintWriter(sw))
                File(app.filesDir, FILE).writeText("Hilo: " + thread.name + "\n" + sw.toString())
            } catch (e: Throwable) {
                // nada que hacer si no se puede escribir
            }
            if (previous != null) {
                previous.uncaughtException(thread, error)
            }
        }
    }

    fun read(ctx: Context): String? {
        return try {
            val f = File(ctx.filesDir, FILE)
            if (f.exists()) f.readText() else null
        } catch (e: Throwable) {
            null
        }
    }

    fun clear(ctx: Context) {
        try {
            File(ctx.filesDir, FILE).delete()
        } catch (e: Throwable) {
            // ignorar
        }
    }
}
