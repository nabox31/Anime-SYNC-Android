package fr.animesync.partage;

import android.content.Context;
import org.json.JSONArray;

final class Journal {
    static JSONArray read(Context c) {
        return new JSONArray(Shelf.read(c).entries);
    }

    static void record(Context c, Episode episode, boolean synced) {
        Shelf.update(c,data->data.record(episode,synced,System.currentTimeMillis()));
        PlayHistory.forget(c,episode.key());
    }
}
