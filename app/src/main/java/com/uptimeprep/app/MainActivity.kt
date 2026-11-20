package com.uptimeprep.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.uptimeprep.app.ui.StepwiseApp
import com.uptimeprep.app.ui.theme.StepwiseTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { StepwiseTheme { StepwiseApp() } }
    }
}
