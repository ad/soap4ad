package dev.ad.soap;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class ContinueHistory {
    private static final long REFRESH_MS = 60_000L;
    private static int requestedGeneration = -1;
    private static long requestedAt;
    private static boolean loading;

    record Snapshot(List<ContinueWatching.Entry> unfinished, Map<ContinueWatching.Episode, Long> watched,
                    Set<Integer> unavailable) {}

    private ContinueHistory() {}

    static synchronized void refresh(Context context) {
        int generation = ContinueWatching.generation();
        long now = SystemClock.elapsedRealtime();
        if (generation == requestedGeneration && (loading || now - requestedAt < REFRESH_MS)) return;
        Context app = context.getApplicationContext();
        SharedPreferences auth = app.getSharedPreferences("auth", Context.MODE_PRIVATE);
        String token = auth.getString("token", "");
        if (token.isEmpty()) return;
        Api api = new Api(token, auth.getString("session", ""));
        requestedGeneration = generation;
        requestedAt = now;
        loading = true;
        long startedAt = System.currentTimeMillis();
        new Thread(() -> {
            try {
                ContinueWatching.sync(app, generation, startedAt, fetch(app, api));
            } catch (IOException e) {
                Log.w("SoapTv", "Не удалось загрузить историю просмотра");
            } finally {
                synchronized (ContinueHistory.class) {
                    if (generation == requestedGeneration) loading = false;
                }
            }
        }, "continue-history").start();
    }

    private static Snapshot fetch(Context context, Api api) throws IOException {
        List<ContinueWatching.Entry> unfinished = new ArrayList<>();
        Map<ContinueWatching.Episode, Long> watched = new HashMap<>();
        Set<Integer> unavailable = new HashSet<>();
        Map<Integer, Map<ContinueWatching.Episode, JSONObject>> details = new HashMap<>();
        for (JSONObject recent : Data.sorted(api.array("/episodes/continue"), "played")) {
            int sid = recent.optInt("sid");
            ContinueWatching.Episode key = ContinueWatching.Episode.from(sid, recent);
            long played = recent.optLong("played") * 1000L;
            if (!key.valid() || played <= 0 || unavailable.contains(sid)) continue;
            Map<ContinueWatching.Episode, JSONObject> series = details.get(sid);
            if (series == null) {
                try {
                    JSONArray episodes = api.object("/episodes/" + sid + "?nodesc").optJSONArray("episodes");
                    if (episodes == null) {
                        unavailable.add(sid);
                        continue;
                    }
                    series = new HashMap<>();
                    for (JSONObject episode : Data.list(episodes)) {
                        series.put(ContinueWatching.Episode.from(sid, episode), episode);
                    }
                    details.put(sid, series);
                } catch (IOException e) {
                    unavailable.add(sid);
                    continue;
                }
            }
            JSONObject episode = series.get(key);
            if (episode == null) continue;
            int watchedFlag = episode.optInt("watched", -1);
            if (watchedFlag == 1) watched.putIfAbsent(key, played);
            if (watchedFlag != 0) continue;
            long position = episode.optLong("start_from", recent.optLong("time")) * 1000L;
            if (position <= ContinueWatching.MIN_POSITION_MS) continue;
            JSONObject file = Playback.pickFile(context, episode.optJSONArray("files"), 0);
            String ru = recent.optString("soap_ru");
            String title = Api.text(ru.isEmpty() ? recent.optString("soap") : ru);
            if (file == null || title.isEmpty()) continue;
            unfinished.add(new ContinueWatching.Entry(key, file.optInt("eid"), title, Data.episodeTitle(episode),
                Data.episodeImage(episode), position, 0, played, true));
        }
        return new Snapshot(unfinished, watched, unavailable);
    }
}
