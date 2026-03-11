package com.bluezchips.filebrowser.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast

object IntentUtils {
    fun openPdf(context: Context, uri: Uri) {
        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e("IntentUtils", "Erro ao abrir PDF: ${e.message}")
            Toast.makeText(context, "Nenhum visualizador de PDF encontrado", Toast.LENGTH_SHORT).show()
        }
    }
}
