package com.granulyx.fm.data

import android.database.Cursor
import android.database.MatrixCursor
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsProvider
import java.io.File
import java.io.FileNotFoundException

/** Private, test-owned provider. It never reads a user-selected folder. */
class StressDocumentsProvider : DocumentsProvider() {
    private val root get() = File(requireNotNull(context).filesDir, "cleaner-stress-documents")
    private val mode get() = File(root, "mode.txt").takeIf { it.isFile }?.readText().orEmpty()
    override fun onCreate(): Boolean = root.mkdirs() || root.isDirectory
    private val columns = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        DocumentsContract.Document.COLUMN_SIZE, DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        DocumentsContract.Document.COLUMN_FLAGS, DocumentsContract.Document.COLUMN_MIME_TYPE)
    private fun file(id: String): File {
        require(id in setOf("old.zip", "new.zip", "readonly.zip", "unknown.zip", "corrupt.zip", "fail.zip", "nested"))
        return File(root, id)
    }
    private fun row(cursor: MatrixCursor, id: String) {
        val f = if(id == "root") root else file(id)
        cursor.newRow().let { row -> cursor.columnNames.forEach { key -> row.add(key, when(key) {
            DocumentsContract.Document.COLUMN_DOCUMENT_ID -> id
            DocumentsContract.Document.COLUMN_DISPLAY_NAME -> id
            DocumentsContract.Document.COLUMN_SIZE -> null // Legal provider metadata; verifier counts bytes itself.
            DocumentsContract.Document.COLUMN_LAST_MODIFIED -> if(id == "unknown.zip") null else f.lastModified()
            DocumentsContract.Document.COLUMN_FLAGS -> if(id == "readonly.zip" || f.isDirectory) 0 else DocumentsContract.Document.FLAG_SUPPORTS_DELETE
            DocumentsContract.Document.COLUMN_MIME_TYPE -> if(f.isDirectory) DocumentsContract.Document.MIME_TYPE_DIR else "application/zip"
            else -> null
        }) } }
    }
    override fun queryRoots(projection: Array<out String>?): Cursor = MatrixCursor(projection ?: arrayOf(DocumentsContract.Root.COLUMN_ROOT_ID, DocumentsContract.Root.COLUMN_DOCUMENT_ID)).apply { newRow().let { row -> columnNames.forEach { row.add(it,"root") } } }
    override fun queryDocument(documentId: String, projection: Array<out String>?): Cursor = MatrixCursor(projection ?: columns).also {
        if(mode == "unavailable") throw FileNotFoundException("Test provider unavailable")
        if(documentId == "root" || file(documentId).exists()) row(it,documentId)
    }
    override fun queryChildDocuments(parentDocumentId: String, projection: Array<out String>?, sortOrder: String?): Cursor = MatrixCursor(projection ?: columns).also { cursor ->
        require(parentDocumentId == "root")
        if(mode == "unavailable") throw FileNotFoundException("Test folder unavailable")
        root.listFiles().orEmpty().filter { it.name.endsWith(".zip") || it.name == "nested" }.forEach { row(cursor,it.name) }
    }
    override fun openDocument(documentId: String, mode: String, cancellationSignal: CancellationSignal?): ParcelFileDescriptor {
        if(this.mode == "revoked") throw SecurityException("Test grant revoked")
        return ParcelFileDescriptor.open(file(documentId),ParcelFileDescriptor.MODE_READ_ONLY)
    }
    override fun deleteDocument(documentId: String) {
        if(documentId == "readonly.zip" || documentId == "fail.zip") throw FileNotFoundException("Test deletion unsupported")
        check(file(documentId).delete())
        if(mode == "block") {
            File(root,"checkpoint").writeText(documentId)
            // The external harness kills only this test package at this boundary.
            Thread.sleep(60000)
            error("Harness did not interrupt the owned test process")
        }
        if(mode == "lose-folder") File(root,"mode.txt").writeText("unavailable")
    }
    override fun isChildDocument(parentDocumentId: String, documentId: String) = parentDocumentId == "root" && runCatching { file(documentId) }.isSuccess
}
