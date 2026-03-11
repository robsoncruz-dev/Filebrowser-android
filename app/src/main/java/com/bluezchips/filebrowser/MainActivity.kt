package com.bluezchips.filebrowser

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bluezchips.filebrowser.ui.FilebrowserTheme
import com.bluezchips.filebrowser.ui.SearchScreen
import com.bluezchips.filebrowser.viewmodel.SearchViewModel

class MainActivity : ComponentActivity() {

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            // A permissão foi concedida. Devemos dizer pro ViewModel buscar os PDFs
            // A instância real do viewModel está no escopo de setContent, mas
            // podemos forçar um recarregamento se ele não tiver inicializado direito.
            // Para o MVP, isso basta para recarregar o Lifecycle do Compose.
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestStoragePermission()

        setContent {
            FilebrowserTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val viewModel: SearchViewModel = viewModel()
                    // Dispara a busca local na criacao (se já tem permissao, vai carregar logo)
                    LaunchedEffect(Unit) {
                        if (ContextCompat.checkSelfPermission(
                                this@MainActivity, 
                                Manifest.permission.READ_EXTERNAL_STORAGE
                            ) == android.content.pm.PackageManager.PERMISSION_GRANTED ||
                            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && 
                             ContextCompat.checkSelfPermission(
                                 this@MainActivity, 
                                 Manifest.permission.READ_MEDIA_DOCUMENTS
                             ) == android.content.pm.PackageManager.PERMISSION_GRANTED)
                        ) {
                            viewModel.loadLocalPdfs(this@MainActivity)
                        }
                    }
                    SearchScreen(viewModel = viewModel)
                }
            }
        }
    }

    private fun requestStoragePermission() {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_DOCUMENTS
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        permissionLauncher.launch(permission)
    }
}
