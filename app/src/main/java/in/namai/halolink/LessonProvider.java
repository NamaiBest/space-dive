// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;

/** Lets the one app the person picks in the share sheet read the shared copy of the improvement file, and nothing else. */
public final class LessonProvider extends ContentProvider {
    static final Uri FILE=Uri.parse("content://in.namai.halolink.lessons/space-dive-rsi.md");
    @Override public boolean onCreate(){return true;}
    @Override public String getType(Uri u){return FILE.equals(u)?"text/plain":null;}
    @Override public ParcelFileDescriptor openFile(Uri u,String mode)throws FileNotFoundException{
        if(!FILE.equals(u)||!"r".equals(mode))throw new FileNotFoundException();
        return ParcelFileDescriptor.open(LessonBook.shared(getContext()),ParcelFileDescriptor.MODE_READ_ONLY);
    }
    @Override public Cursor query(Uri u,String[] columns,String a,String[] b,String o){
        if(!FILE.equals(u))return null;
        MatrixCursor c=new MatrixCursor(new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE});
        c.addRow(new Object[]{"space-dive-rsi.md",LessonBook.shared(getContext()).length()});return c;
    }
    @Override public Uri insert(Uri u,ContentValues v){return null;}
    @Override public int delete(Uri u,String a,String[] b){return 0;}
    @Override public int update(Uri u,ContentValues v,String a,String[] b){return 0;}
}
