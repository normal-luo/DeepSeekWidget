package com.overwater.deepseekwidget

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.overwater.deepseekwidget.ui.AppRoot
import com.overwater.deepseekwidget.ui.DeepSeekTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        setContent {
            DeepSeekTheme {
                AppRoot()
            }
        }
    }

    companion object {
        const val ACTION_OPEN_FROM_WIDGET =
            "com.overwater.deepseekwidget.action.OPEN_FROM_WIDGET"
    }
}
