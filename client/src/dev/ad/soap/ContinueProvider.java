package dev.ad.soap;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;

public final class ContinueProvider extends ContentProvider {
    @Override public boolean onCreate() {
        return true;
    }

    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] args, String sort) {
        if (!"dev.ad.tv".equals(getCallingPackage())) throw new SecurityException();
        if (!ContinueWatching.URI.equals(uri.buildUpon().clearQuery().build())) throw new IllegalArgumentException();
        boolean includeUnknownDuration = uri.getBooleanQueryParameter("includeUnknownDuration", false);
        ContinueHistory.refresh(getContext());

        MatrixCursor cursor = new MatrixCursor(new String[] {"sid", "season", "episode", "title", "art", "cover",
            "position", "duration", "uri"});
        for (ContinueWatching.Entry entry : ContinueWatching.list(getContext())) {
            if (!includeUnknownDuration && entry.duration() <= 0) continue;
            ContinueWatching.Episode episode = entry.episode();
            cursor.addRow(new Object[] {episode.sid(), episode.season(), episode.number(), entry.title(), entry.art(),
                Api.cover(episode.sid()), entry.position(), entry.duration(), episode.link().toString()});
        }
        return cursor;
    }

    @Override public String getType(Uri uri) {
        return "vnd.android.cursor.dir/vnd.dev.ad.soap.episode";
    }

    @Override public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException();
    }

    @Override public int delete(Uri uri, String selection, String[] args) {
        throw new UnsupportedOperationException();
    }

    @Override public int update(Uri uri, ContentValues values, String selection, String[] args) {
        throw new UnsupportedOperationException();
    }
}
