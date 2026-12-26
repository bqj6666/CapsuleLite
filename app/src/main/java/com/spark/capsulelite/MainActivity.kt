package com.spark.capsulelite

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.spark.capsulelite.ui.CapsuleHomeScreen
import com.spark.capsulelite.ui.CapsuleLiteTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CapsuleLiteTheme {
                CapsuleHomeScreen()
            }
        }
    }
}
