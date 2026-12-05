package com.slatepdf.reader

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.slatepdf.reader.ui.WorkspaceScreen
import com.slatepdf.reader.ui.theme.SlatePdfTheme
import com.slatepdf.reader.viewmodel.WorkspaceViewModel

class MainActivity : ComponentActivity() {

    private val workspaceViewModel: WorkspaceViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        handleIncomingIntent(intent)

        setContent {
            SlatePdfTheme {
                WorkspaceScreen(viewModel = workspaceViewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { uri ->
                workspaceViewModel.openPdfInPane(uri)
            }
        }
    }
}
