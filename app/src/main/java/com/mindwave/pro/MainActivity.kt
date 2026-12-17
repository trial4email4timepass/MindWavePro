package com.mindwave.pro

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.mindwave.pro.ui.MindWaveRoot
import com.mindwave.pro.ui.theme.MindWaveTheme
import com.mindwave.pro.viewmodel.MindWaveViewModel

class MainActivity : ComponentActivity() {

    private val vm: MindWaveViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MindWaveTheme {
                MindWaveRoot(vm, onKeepScreenOn = { on ->
                    if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                })
            }
        }
    }
}
