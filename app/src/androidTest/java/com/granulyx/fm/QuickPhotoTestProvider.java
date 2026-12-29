package com.granulyx.fm;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;

/** Test APK only. Synthetic photograph and isolated pilot test documents only. */
public final class QuickPhotoTestProvider extends ContentProvider {
    public boolean onCreate() { return true; }
    public String getType(Uri uri) { return "image/jpeg"; }
    public Cursor query(Uri uri,String[] projection,String selection,String[] args,String sort) {
        MatrixCursor cursor=new MatrixCursor(new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE});
        cursor.addRow(new Object[]{"synthetic-quick.jpg",0}); return cursor;
    }
    public ParcelFileDescriptor openFile(Uri uri,String mode) throws FileNotFoundException {
        if ("com.granulyx.fm".equals(getCallingPackage()) && uri.getPath() != null && uri.getPath().matches("/pilot/[a-f0-9-]{36}")) {
            File test = new File(getContext().getCacheDir(), "pilot-" + uri.getLastPathSegment() + ".json");
            if ("wt".equals(mode)) return ParcelFileDescriptor.open(test, ParcelFileDescriptor.MODE_CREATE
                    | ParcelFileDescriptor.MODE_TRUNCATE | ParcelFileDescriptor.MODE_WRITE_ONLY);
            if ("r".equals(mode)) return ParcelFileDescriptor.open(test, ParcelFileDescriptor.MODE_READ_ONLY);
        }
        if(!"r".equals(mode) || !"/fixture".equals(uri.getPath())) throw new FileNotFoundException();
        File file=new File(getContext().getCacheDir(),"quick-import-test.jpg");
        try(InputStream input=getContext().getAssets().open("synthetic-quick.jpg");OutputStream output=new FileOutputStream(file)) {
            byte[] buffer=new byte[65536]; int count; while((count=input.read(buffer))>=0) output.write(buffer,0,count);
        } catch(IOException exception) { throw new FileNotFoundException(exception.getMessage()); }
        return ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY);
    }
    public Uri insert(Uri uri,ContentValues values) { throw new UnsupportedOperationException(); }
    public int delete(Uri uri,String selection,String[] args) { throw new UnsupportedOperationException(); }
    public int update(Uri uri,ContentValues values,String selection,String[] args) { throw new UnsupportedOperationException(); }
}
