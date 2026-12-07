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
        store = AppStore(applicationContext)
        setContent {
            AmuliApp(store)
        }
    }

    override fun onPause() {
        super.onPause()
        store.save()
    }
}
