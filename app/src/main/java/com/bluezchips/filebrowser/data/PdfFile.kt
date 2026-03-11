package com.bluezchips.filebrowser.data

import android.net.Uri

data class PdfFile(
    val id: Long,
    val name: String,
    val uri: Uri,
    val directoryPath: String,
    val sizeBytes: Long,
    val dateModified: Long
)
