package com.bluezchips.filebrowser.viewmodel

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bluezchips.filebrowser.data.MediaStoreRepository
import com.bluezchips.filebrowser.data.PdfFile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SearchViewModel : ViewModel() {

    private val repository = MediaStoreRepository()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    // Mantemos uma lista em memória de todos os PDFs encontrados na MediaStore
    private val _allPdfs = MutableStateFlow<List<PdfFile>>(emptyList())

    // A lista de resultados é a combinação de TODOS OS PDFs filtrados pela QUERY
    val searchResults: StateFlow<List<PdfFile>> = combine(
        _allPdfs,
        _searchQuery
    ) { pdfs, query ->
        if (query.isBlank()) {
            pdfs // Se não tiver busca, mostra tudo (ou podemos retornar emptyList() se preferir que comece vazio)
        } else {
            val lowerQuery = query.lowercase()
            pdfs.filter { it.name.lowercase().contains(lowerQuery) }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun updateQuery(query: String) {
        _searchQuery.value = query
    }

    fun loadLocalPdfs(context: Context) {
        viewModelScope.launch {
            val pdfs = repository.getLocalPdfs(context)
            _allPdfs.value = pdfs
        }
    }

    fun openPdf(context: Context, pdfFile: PdfFile) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(pdfFile.uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) // Necessário se chamado fora de uma Activity
        }
        
        // Verifica se existe algum app capaz de abrir o Intent (opcional, mas recomendado)
        if (intent.resolveActivity(context.packageManager) != null) {
            ContextCompat.startActivity(context, intent, null)
        }
    }
}
