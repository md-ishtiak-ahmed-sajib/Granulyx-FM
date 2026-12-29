package com.granulyx.fm.data

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import java.io.InputStream

data class BackupDocument(val key: String, val name: String, val size: Long?, val modified: Long?, val supportsDelete: Boolean)
interface BackupDocuments {
    fun list(folder: String): List<BackupDocument>
    fun open(key: String): InputStream
    fun delete(key: String): Boolean
    fun exists(key: String): Boolean
}
class SafBackupDocuments(private val resolver: ContentResolver) : BackupDocuments {
    override fun list(folder: String): List<BackupDocument> {
        val tree = Uri.parse(folder)
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree))
        val columns = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_SIZE, DocumentsContract.Document.COLUMN_LAST_MODIFIED, DocumentsContract.Document.COLUMN_FLAGS, DocumentsContract.Document.COLUMN_MIME_TYPE)
        val result = mutableListOf<BackupDocument>()
        val cursor = resolver.query(children,columns,null,null,null) ?: error("Backup folder is unavailable. Choose it again.")
        cursor.use { while(it.moveToNext()) {
            if(it.getString(5) == DocumentsContract.Document.MIME_TYPE_DIR) continue
            val name = it.getString(1) ?: "Unnamed file"
            if(!name.endsWith(".zip",ignoreCase = true)) continue
            result += BackupDocument(DocumentsContract.buildDocumentUriUsingTree(tree,it.getString(0)).toString(),name,if(it.isNull(2)) null else it.getLong(2).takeIf { n -> n >= 0 },if(it.isNull(3)) null else it.getLong(3),it.getInt(4) and DocumentsContract.Document.FLAG_SUPPORTS_DELETE != 0)
        } }
        return result
    }
    override fun open(key: String) = resolver.openInputStream(Uri.parse(key)) ?: throw java.io.IOException("Backup is unavailable.")
    override fun delete(key: String) = DocumentsContract.deleteDocument(resolver,Uri.parse(key))
    override fun exists(key: String): Boolean {
        val document = Uri.parse(key)
        val id = DocumentsContract.getDocumentId(document)
        // Some providers return null for a removed document. A successful listing
        // of its granted direct-parent folder can confirm absence without treating
        // a revoked grant or unavailable provider as successful deletion.
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(document,DocumentsContract.getTreeDocumentId(document))
        val cursor = resolver.query(children,arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID),null,null,null)
            ?: throw java.io.IOException("Backup folder is unavailable. Removal cannot be confirmed.")
        return cursor.use { while(it.moveToNext()) if(it.getString(0) == id) return@use true; false }
    }
}
