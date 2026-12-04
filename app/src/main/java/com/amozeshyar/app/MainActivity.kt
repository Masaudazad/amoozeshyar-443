package com.amozeshyar.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.amozeshyar.app.data.JsonStore
import com.amozeshyar.app.data.UiPrefs
import com.amozeshyar.app.ui.AmoozeshyarTheme
import com.amozeshyar.app.ui.TeacherApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        UiPrefs.init(this)
        val store = JsonStore.teacher(this)
        setContent {
            AmoozeshyarTheme {
                TeacherApp(store)
            }
        }
    }
}
