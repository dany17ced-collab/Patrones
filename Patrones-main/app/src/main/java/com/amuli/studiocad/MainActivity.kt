package com.amuli.studiocad

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.amuli.studiocad.model.AppStore
import com.amuli.studiocad.ui.AmuliApp

class MainActivity : ComponentActivity() {
    private lateinit var store: AppStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashLog.install(this)
        val crash = CrashLog.read(this)
        store = try {
            AppStore(applicationContext)
        } catch (e: Throwable) {
            // datos guardados dañados: se limpian para poder abrir la app
            getSharedPreferences("amuli_studio_cad", MODE_PRIVATE).edit().clear().apply()
            AppStore(applicationContext)
        }
        setContent {
            AmuliApp(store, crash) { CrashLog.clear(applicationContext) }
        }
    }

    override fun onPause() {
        super.onPause()
        store.save()
    }
}
