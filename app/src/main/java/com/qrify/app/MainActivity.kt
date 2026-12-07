package com.qrify.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import com.qrify.app.data.QrifyViewModel
import com.qrify.app.ui.QrifyApp
import com.qrify.app.ui.theme.QrifyTheme

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val viewModel: QrifyViewModel = viewModel()
            QrifyTheme(viewModel = viewModel) {
                QrifyApp(viewModel = viewModel)
            }
        }
    }
}
