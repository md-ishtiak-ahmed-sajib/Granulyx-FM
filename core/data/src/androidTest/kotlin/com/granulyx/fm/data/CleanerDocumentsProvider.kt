package com.granulyx.fm.data

import android.database.Cursor
import android.database.MatrixCursor
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsProvider
import com.granulyx.fm.model.ReportJson
import kotlinx.serialization.encodeToString
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class CleanerDocumentsProvider : DocumentsProvider() {
    private val root get() = File(requireNotNull(context).cacheDir,"cleaner-provider-fixtures")
    override fun onCreate(): Boolean {
        root.mkdirs()
        for(name in listOf("old.zip","new.zip")) File(root,name).let { file ->
            ZipOutputStream(file.outputStream()).use { zip -> zip.putNextEntry(ZipEntry("manifest.json")); zip.write(ReportJson.encodeToString(BackupManifest(1,emptyList(),emptyList(),emptyList(),emptyList())).toByteArray()); zip.closeEntry() }
            file.setLastModified(System.currentTimeMillis() - (if(name == "old.zip") 40L else 1L) * 86400000)
        }
        return true
    }
    private val columns get() = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_SIZE,DocumentsContract.Document.COLUMN_LAST_MODIFIED,DocumentsContract.Document.COLUMN_FLAGS,DocumentsContract.Document.COLUMN_MIME_TYPE)
    override fun queryRoots(projection: Array<out String>?): Cursor = MatrixCursor(projection ?: arrayOf(DocumentsContract.Root.COLUMN_ROOT_ID,DocumentsContract.Root.COLUMN_DOCUMENT_ID,DocumentsContract.Root.COLUMN_TITLE,DocumentsContract.Root.COLUMN_FLAGS)).apply {
        val row = newRow(); columnNames.forEach { key -> row.add(key,when(key) { DocumentsContract.Root.COLUMN_ROOT_ID,DocumentsContract.Root.COLUMN_DOCUMENT_ID -> "root"; DocumentsContract.Root.COLUMN_TITLE -> "Granulyx cleaner test backups"; DocumentsContract.Root.COLUMN_FLAGS -> DocumentsContract.Root.FLAG_SUPPORTS_IS_CHILD; else -> null }) }
    }
    private fun row(cursor: MatrixCursor,id: String) { val f = File(root,id); cursor.newRow().let { row -> cursor.columnNames.forEach { key -> row.add(key,when(key) {
        DocumentsContract.Document.COLUMN_DOCUMENT_ID -> id
        DocumentsContract.Document.COLUMN_DISPLAY_NAME -> if(id == "root") "Granulyx cleaner test backups" else id
        DocumentsContract.Document.COLUMN_SIZE -> if(id == "root") null else f.length()
        DocumentsContract.Document.COLUMN_LAST_MODIFIED -> f.lastModified()
        DocumentsContract.Document.COLUMN_FLAGS -> if(id == "root") 0 else DocumentsContract.Document.FLAG_SUPPORTS_DELETE
        DocumentsContract.Document.COLUMN_MIME_TYPE -> if(id == "root") DocumentsContract.Document.MIME_TYPE_DIR else "application/zip"
        else -> null
    }) } } }
    override fun queryDocument(documentId: String,projection: Array<out String>?): Cursor = MatrixCursor(projection ?: columns).also { if(documentId == "root" || File(root,documentId).isFile) row(it,documentId) }
    override fun queryChildDocuments(parentDocumentId: String,projection: Array<out String>?,sortOrder: String?): Cursor = MatrixCursor(projection ?: columns).also { cursor -> require(parentDocumentId == "root"); root.listFiles().orEmpty().filter { it.isFile }.forEach { row(cursor,it.name) } }
    override fun openDocument(documentId: String,mode: String,cancellationSignal: CancellationSignal?): ParcelFileDescriptor { require(documentId in setOf("old.zip","new.zip")); return ParcelFileDescriptor.open(File(root,documentId),ParcelFileDescriptor.MODE_READ_ONLY) }
    override fun deleteDocument(documentId: String) { require(documentId in setOf("old.zip","new.zip")); check(File(root,documentId).delete()) }
    override fun isChildDocument(parentDocumentId: String,documentId: String) = parentDocumentId == "root" && documentId in setOf("old.zip","new.zip")
}
