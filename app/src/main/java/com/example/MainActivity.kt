package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.ui.KronoAppShell
import com.example.ui.KronoViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: KronoViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        viewModel.refreshPermissions()
        setContent {
            KronoAppShell(viewModel = viewModel)
        }
    }

    override fun onResume() {
        super.onResume()
        // Immediate refresh after returning from MANAGE_EXTERNAL_STORAGE settings bridge
        viewModel.refreshPermissions()
    }
}
