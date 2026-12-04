package com.amozeshyar.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.amozeshyar.app.data.JsonStore
import com.amozeshyar.app.data.UiPrefs
import com.amozeshyar.app.ui.AmoozeshyarTheme
import com.amozeshyar.app.ui.ManagerApp

class AdminActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        UiPrefs.init(this)
        val store = JsonStore.manager(this)
        setContent {
            AmoozeshyarTheme {
                ManagerApp(store)
            }
        }
    }
}
