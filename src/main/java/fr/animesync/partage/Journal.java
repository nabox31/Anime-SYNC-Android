package fr.animesync.partage;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;

final class Journal {
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("journal", Context.MODE_PRIVATE); }
    static JSONArray read(Context c) {
        try { return new JSONArray(prefs(c).getString("entries", "[]")); }
        catch (JSONException e) { return new JSONArray(); }
    }
    static synchronized void record(Context c, Episode episode, boolean synced) {
        Shelf.remember(c,episode);
        JSONArray previous = read(c), next = new JSONArray();
        try {
            JSONObject first = previous.optJSONObject(0);
            if (!synced && first != null && episode.key().equals(first.optString("key"))) return;
            JSONObject item = new JSONObject().put("key", episode.key()).put("title", episode.title)
                .put("season", episode.season).put("number", episode.number).put("time", System.currentTimeMillis());
            for (int i=0; i<previous.length(); i++) {
                JSONObject row = previous.getJSONObject(i);
                if (episode.key().equals(row.optString("key"))) synced |= row.optBoolean("synced");
            }
            next.put(item.put("synced", synced));
            for (int i=0; i<previous.length() && next.length()<30; i++) {
                JSONObject row = previous.getJSONObject(i);
                if (!episode.key().equals(row.optString("key"))) next.put(row);
            }
            prefs(c).edit().putString("entries",next.toString()).apply();
        } catch (JSONException ignored) { }
    }
}
