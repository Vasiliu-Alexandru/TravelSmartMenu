package com.example.travelsmartmenu

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.travelsmartmenu.ui.TravelSmartMenuRoot
import com.example.travelsmartmenu.ui.theme.TravelSmartMenuTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TravelSmartMenuTheme {
                TravelSmartMenuRoot()
            }
        }
    }
}
