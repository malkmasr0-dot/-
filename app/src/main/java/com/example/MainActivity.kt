package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.example.ui.DolabMasrApp
import com.example.ui.theme.DolabMasrTheme

class MainActivity : ComponentActivity() {
    private var selectedTheme by mutableStateOf("rose")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        selectedTheme = getSharedPreferences("app_appearance", MODE_PRIVATE).getString("theme", "rose") ?: "rose"
        setContent {
            DolabMasrTheme(themeId = selectedTheme) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    DolabMasrApp(
                        themeId = selectedTheme,
                        onThemeChange = { id ->
                            selectedTheme = id
                            getSharedPreferences("app_appearance", MODE_PRIVATE).edit().putString("theme", id).apply()
                        }
                    )
                }
            }
        }
    }
}
