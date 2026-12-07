package dev.ad.soap;

import android.annotation.TargetApi;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.media.tv.TvContract;
import android.media.tv.TvContract.WatchNextPrograms;
import android.net.Uri;
import android.os.Build;
import android.util.Log;

@TargetApi(26)
final class SystemWatchNext {
    private static final String PREFIX = "continue:";
    private static final String[] COLUMNS = {WatchNextPrograms._ID, WatchNextPrograms.COLUMN_PACKAGE_NAME,
        WatchNextPrograms.COLUMN_INTERNAL_PROVIDER_ID, WatchNextPrograms.COLUMN_CONTENT_ID, WatchNextPrograms.COLUMN_BROWSABLE};

    private SystemWatchNext() {}

    private static boolean available(Context context) {
        return Build.VERSION.SDK_INT >= 26 && context.getPackageManager().hasSystemFeature(PackageManager.FEATURE_LEANBACK);
    }

    static void publish(Context context, ContinueWatching.Entry entry) {
        if (!available(context)) return;
        ContinueWatching.Episode episode = entry.episode();
        String key = PREFIX + episode.sid();
        String contentId = "episode:" + episode.sid() + ":" + episode.season() + ":" + episode.number();
        ContentValues values = new ContentValues();
        values.put(WatchNextPrograms.COLUMN_TYPE, WatchNextPrograms.TYPE_TV_EPISODE);
        values.put(WatchNextPrograms.COLUMN_WATCH_NEXT_TYPE, WatchNextPrograms.WATCH_NEXT_TYPE_CONTINUE);
        values.put(WatchNextPrograms.COLUMN_INTERNAL_PROVIDER_ID, key);
        values.put(WatchNextPrograms.COLUMN_CONTENT_ID, contentId);
        values.put(WatchNextPrograms.COLUMN_SERIES_ID, Integer.toString(episode.sid()));
        values.put(WatchNextPrograms.COLUMN_TITLE, entry.title());
        values.put(WatchNextPrograms.COLUMN_EPISODE_TITLE, entry.episodeTitle());
        values.put(WatchNextPrograms.COLUMN_SEASON_DISPLAY_NUMBER, Integer.toString(episode.season()));
        values.put(WatchNextPrograms.COLUMN_EPISODE_DISPLAY_NUMBER, Integer.toString(episode.number()));
        values.put(WatchNextPrograms.COLUMN_POSTER_ART_URI, entry.art().isEmpty() ? Api.cover(episode.sid()) : entry.art());
        values.put(WatchNextPrograms.COLUMN_LAST_PLAYBACK_POSITION_MILLIS, entry.position());
        if (entry.duration() > 0) values.put(WatchNextPrograms.COLUMN_DURATION_MILLIS, entry.duration());
        else values.putNull(WatchNextPrograms.COLUMN_DURATION_MILLIS);
        values.put(WatchNextPrograms.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS, entry.updated());
        values.put(WatchNextPrograms.COLUMN_INTENT_URI, new Intent(Intent.ACTION_VIEW, episode.link(), context, LinkActivity.class)
            .toUri(Intent.URI_INTENT_SCHEME));

        ContentResolver resolver = context.getContentResolver();
        try (Cursor rows = resolver.query(WatchNextPrograms.CONTENT_URI, COLUMNS, null, null, null)) {
            if (rows != null) {
                while (rows.moveToNext()) {
                    if (!context.getPackageName().equals(rows.getString(1)) || !key.equals(rows.getString(2))) continue;
                    Uri row = TvContract.buildWatchNextProgramUri(rows.getLong(0));
                    if (rows.getInt(4) == 0) {
                        if (contentId.equals(rows.getString(3))) return;
                        resolver.delete(row, null, null);
                        break;
                    }
                    if (resolver.update(row, values, null, null) > 0) return;
                }
            }
            resolver.insert(WatchNextPrograms.CONTENT_URI, values);
        } catch (RuntimeException e) {
            Log.w("SoapTv", "Не удалось обновить Watch Next", e);
        }
    }

    static void remove(Context context, int sid) {
        if (!available(context)) return;
        ContentResolver resolver = context.getContentResolver();
        try (Cursor rows = resolver.query(WatchNextPrograms.CONTENT_URI, COLUMNS, null, null, null)) {
            if (rows == null) return;
            while (rows.moveToNext()) {
                String key = rows.getString(2);
                if (!context.getPackageName().equals(rows.getString(1)) || key == null) continue;
                if (sid == 0 ? key.startsWith(PREFIX) : key.equals(PREFIX + sid)) {
                    resolver.delete(TvContract.buildWatchNextProgramUri(rows.getLong(0)), null, null);
                }
            }
        } catch (RuntimeException e) {
            Log.w("SoapTv", "Не удалось удалить записи из Watch Next", e);
        }
    }
}
