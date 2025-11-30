package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.navigation.AppNavigation
import com.example.ui.theme.DocExplainerTheme
import com.example.viewmodel.VaultViewModel

class MainActivity : ComponentActivity() {
    private var vaultViewModel: VaultViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DocExplainerTheme {
                val vm: VaultViewModel = viewModel()
                vaultViewModel = vm
                AppNavigation(viewModel = vm)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vaultViewModel?.onResumeActivity()
    }
}
