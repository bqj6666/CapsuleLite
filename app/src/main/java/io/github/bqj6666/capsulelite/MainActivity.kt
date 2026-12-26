package io.github.bqj6666.capsulelite

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.bqj6666.capsulelite.ui.CapsuleHomeScreen
import io.github.bqj6666.capsulelite.ui.CapsuleLiteTheme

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
