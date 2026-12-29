package com.granulyx.fm;

import android.database.Cursor;
import android.database.MatrixCursor;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.provider.DocumentsContract;
import android.provider.DocumentsProvider;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import java.io.FileOutputStream;

/** Own test fixtures only. Java keeps the standalone test-provider process independent of target APK classes. */
public final class CleanerDocumentsProvider extends DocumentsProvider {
    private File root() { return new File(getContext().getCacheDir(), "cleaner-provider-fixtures"); }
    @Override public boolean onCreate() {
        root().mkdirs();
        for(String name : new String[]{"old.zip", "new.zip"}) {
            File file = new File(root(),name);
            try(ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(file))) {
                zip.putNextEntry(new ZipEntry("manifest.json"));
                zip.write("{\"version\":1,\"reports\":[],\"records\":[],\"links\":[],\"files\":[],\"legacy\":[],\"legacyImages\":[],\"legacySieves\":[]}".getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            } catch(IOException e) { throw new IllegalStateException(e); }
            file.setLastModified(System.currentTimeMillis()-(name.equals("old.zip") ? 40L : 1L)*86400000L);
        }
        return true;
    }
    private String[] documentColumns() { return new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_SIZE, DocumentsContract.Document.COLUMN_LAST_MODIFIED, DocumentsContract.Document.COLUMN_FLAGS, DocumentsContract.Document.COLUMN_MIME_TYPE}; }
    @Override public Cursor queryRoots(String[] projection) {
        MatrixCursor cursor = new MatrixCursor(projection != null ? projection : new String[]{DocumentsContract.Root.COLUMN_ROOT_ID,DocumentsContract.Root.COLUMN_DOCUMENT_ID,DocumentsContract.Root.COLUMN_TITLE,DocumentsContract.Root.COLUMN_FLAGS});
        MatrixCursor.RowBuilder row = cursor.newRow();
        for(String key : cursor.getColumnNames()) {
            Object value = null;
            if(key.equals(DocumentsContract.Root.COLUMN_ROOT_ID)||key.equals(DocumentsContract.Root.COLUMN_DOCUMENT_ID)) value="root";
            else if(key.equals(DocumentsContract.Root.COLUMN_TITLE)) value="Granulyx app cleaner fixtures";
            else if(key.equals(DocumentsContract.Root.COLUMN_FLAGS)) value=DocumentsContract.Root.FLAG_SUPPORTS_IS_CHILD;
            row.add(key,value);
        }
        return cursor;
    }
    private void addDocument(MatrixCursor cursor,String id) {
        File file = new File(root(),id); MatrixCursor.RowBuilder row = cursor.newRow();
        for(String key : cursor.getColumnNames()) {
            Object value=null;
            if(key.equals(DocumentsContract.Document.COLUMN_DOCUMENT_ID)) value=id;
            else if(key.equals(DocumentsContract.Document.COLUMN_DISPLAY_NAME)) value=id.equals("root") ? "Granulyx app cleaner fixtures" : id;
            else if(key.equals(DocumentsContract.Document.COLUMN_SIZE)) value=id.equals("root") ? null : file.length();
            else if(key.equals(DocumentsContract.Document.COLUMN_LAST_MODIFIED)) value=file.lastModified();
            else if(key.equals(DocumentsContract.Document.COLUMN_FLAGS)) value=id.equals("root") ? 0 : DocumentsContract.Document.FLAG_SUPPORTS_DELETE;
            else if(key.equals(DocumentsContract.Document.COLUMN_MIME_TYPE)) value=id.equals("root") ? DocumentsContract.Document.MIME_TYPE_DIR : "application/zip";
            row.add(key,value);
        }
    }
    @Override public Cursor queryDocument(String id,String[] projection) { MatrixCursor cursor=new MatrixCursor(projection != null ? projection : documentColumns()); if(id.equals("root") || new File(root(),id).isFile()) addDocument(cursor,id); return cursor; }
    @Override public Cursor queryChildDocuments(String parent,String[] projection,String order) { if(!parent.equals("root")) throw new IllegalArgumentException(); MatrixCursor cursor=new MatrixCursor(projection != null ? projection : documentColumns()); File[] files=root().listFiles(); if(files != null) for(File f : files) if(f.isFile()) addDocument(cursor,f.getName()); return cursor; }
    @Override public ParcelFileDescriptor openDocument(String id,String mode,CancellationSignal signal) throws java.io.FileNotFoundException { if(!id.equals("old.zip")&&!id.equals("new.zip")) throw new java.io.FileNotFoundException(); return ParcelFileDescriptor.open(new File(root(),id),ParcelFileDescriptor.MODE_READ_ONLY); }
    @Override public void deleteDocument(String id) { if(!id.equals("old.zip")&&!id.equals("new.zip")) throw new IllegalArgumentException(); if(!new File(root(),id).delete()) throw new IllegalStateException("Fixture not deleted"); }
    @Override public boolean isChildDocument(String parent,String id) { return parent.equals("root") && (id.equals("old.zip")||id.equals("new.zip")); }
    @Override public DocumentsContract.Path findDocumentPath(String parent,String id) {
        if(!id.equals("root")&&!id.equals("old.zip")&&!id.equals("new.zip")) throw new IllegalArgumentException();
        return new DocumentsContract.Path("root",id.equals("root") ? java.util.Collections.singletonList("root") : java.util.Arrays.asList("root",id));
    }
}
