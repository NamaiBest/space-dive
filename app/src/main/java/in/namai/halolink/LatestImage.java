// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.MediaStore.Images.Media;

/** A single on-demand lookup. Call off the main thread after checking media access. */
final class LatestImage {
    private LatestImage() {}

    static Uri find(Context context) {
        ContentResolver resolver = context.getContentResolver();
        long now = System.currentTimeMillis();
        // A download may have old EXIF data, and screenshots may have no capture date.
        // The maximum across both clocks must be one of their two individual maxima.
        // Separate bounded queries avoid unsupported expressions in MediaStore's sort order.
        Candidate added = newest(resolver, Media.DATE_ADDED, now / 1000L);
        Candidate taken = newest(resolver, Media.DATE_TAKEN, now);
        if (added == null) return taken == null ? null : taken.uri;
        if (taken == null) return added.uri;
        if (taken.millis != added.millis) return taken.millis > added.millis ? taken.uri : added.uri;
        return taken.id > added.id ? taken.uri : added.uri;
    }

    private static Candidate newest(ContentResolver resolver, String column, long cutoff) {
        String where = Media.IS_PENDING + "=0 AND " + Media.SIZE + ">0 AND "
                + column + ">0 AND " + column + "<=?";
        if (Build.VERSION.SDK_INT >= 30) where += " AND " + Media.IS_TRASHED + "=0";
        Bundle args = new Bundle();
        args.putString(ContentResolver.QUERY_ARG_SQL_SELECTION, where);
        args.putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS,
                new String[] {Long.toString(cutoff)});
        args.putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER,
                column + " DESC, " + Media._ID + " DESC");
        args.putInt(ContentResolver.QUERY_ARG_LIMIT, 1);
        String[] columns = {Media._ID, column, Media.VOLUME_NAME};
        try (Cursor row = resolver.query(Media.EXTERNAL_CONTENT_URI, columns, args, null)) {
            if (row == null || !row.moveToFirst()) return null;
            long id = row.getLong(0);
            long millis = row.getLong(1) * (Media.DATE_ADDED.equals(column) ? 1000L : 1L);
            String volume = row.getString(2);
            Uri collection = volume == null || volume.isEmpty()
                    ? Media.EXTERNAL_CONTENT_URI : Media.getContentUri(volume);
            return new Candidate(ContentUris.withAppendedId(collection, id), id, millis);
        }
    }

    private static final class Candidate {
        final Uri uri;
        final long id, millis;

        Candidate(Uri uri, long id, long millis) {
            this.uri = uri;
            this.id = id;
            this.millis = millis;
        }
    }
}
