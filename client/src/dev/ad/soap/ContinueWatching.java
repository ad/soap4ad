package dev.ad.soap;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Predicate;

final class ContinueWatching {
    static final Uri URI = Uri.parse("content://dev.ad.soap.continue/episodes");
    private static final ExecutorService WRITES = Executors.newSingleThreadExecutor();

    record Episode(int sid, int season, int number) {
        static Episode from(int sid, JSONObject episode) {
            return new Episode(sid, episode.optInt("season", -1), episode.optInt("episode", -1));
        }

        boolean valid() {
            return sid > 0 && season >= 0 && number >= 0;
        }

        Uri link() {
            return new Uri.Builder().scheme("soap4ad").authority("resume")
                .appendQueryParameter("sid", Integer.toString(sid))
                .appendQueryParameter("season", Integer.toString(season))
                .appendQueryParameter("episode", Integer.toString(number)).build();
        }

        static Episode fromLink(Uri uri) {
            if (!uri.isHierarchical() || !"soap4ad".equals(uri.getScheme()) || !"resume".equals(uri.getHost())) return null;
            try {
                Episode episode = new Episode(Integer.parseInt(uri.getQueryParameter("sid")),
                    Integer.parseInt(uri.getQueryParameter("season")), Integer.parseInt(uri.getQueryParameter("episode")));
                return episode.valid() ? episode : null;
            } catch (NumberFormatException e) {
                return null;
            }
        }
    }

    record Entry(Episode episode, int eid, String title, String episodeTitle, String art, long position,
                 long duration, long updated) {
        String toJson() throws JSONException {
            return new JSONObject().put("sid", episode.sid()).put("season", episode.season())
                .put("episode", episode.number()).put("eid", eid).put("title", title)
                .put("episodeTitle", episodeTitle).put("art", art).put("position", position)
                .put("duration", duration).put("updated", updated).toString();
        }

        static Entry fromJson(String raw) {
            if (raw == null) return null;
            try {
                JSONObject o = new JSONObject(raw);
                return new Entry(Episode.from(o.getInt("sid"), o), o.getInt("eid"), o.getString("title"),
                    o.getString("episodeTitle"), o.getString("art"), o.getLong("position"),
                    o.getLong("duration"), o.getLong("updated"));
            } catch (JSONException e) {
                return null;
            }
        }
    }

    private ContinueWatching() {}

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("continue_watching", Context.MODE_PRIVATE);
    }

    static Entry saved(Context context, int sid) {
        return Entry.fromJson(prefs(context).getString(Integer.toString(sid), null));
    }

    static List<Entry> list(Context context) {
        List<Entry> entries = new ArrayList<>();
        if (context.getSharedPreferences("auth", Context.MODE_PRIVATE).getString("token", null) == null) return entries;
        for (Object raw : prefs(context).getAll().values()) {
            Entry entry = Entry.fromJson((String) raw);
            if (entry != null) entries.add(entry);
        }
        entries.sort(Comparator.comparingLong(Entry::updated).reversed());
        return entries;
    }

    static void save(Context context, Entry entry) {
        Context app = context.getApplicationContext();
        WRITES.execute(() -> {
            if (app.getSharedPreferences("auth", Context.MODE_PRIVATE).getString("token", null) == null) return;
            try {
                prefs(app).edit().putString(Integer.toString(entry.episode().sid()), entry.toJson()).apply();
                app.getContentResolver().notifyChange(URI, null);
                SystemWatchNext.publish(app, entry);
            } catch (JSONException e) {
                Log.w("SoapTv", "Не удалось сохранить прогресс просмотра", e);
            }
        });
    }

    static void remove(Context context, int sid, Predicate<Episode> matches) {
        Context app = context.getApplicationContext();
        WRITES.execute(() -> {
            Entry entry = saved(app, sid);
            if (entry == null || !matches.test(entry.episode())) return;
            prefs(app).edit().remove(Integer.toString(sid)).apply();
            app.getContentResolver().notifyChange(URI, null);
            SystemWatchNext.remove(app, sid);
        });
    }

    static void clear(Context context) {
        Context app = context.getApplicationContext();
        WRITES.execute(() -> {
            prefs(app).edit().clear().apply();
            app.getContentResolver().notifyChange(URI, null);
            SystemWatchNext.remove(app, 0);
        });
    }
}
