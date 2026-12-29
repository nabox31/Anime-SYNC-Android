package fr.animesync.partage;

import org.json.*;
import java.util.*;
import java.time.*;
import java.text.Normalizer;

/** One snapshot for the local seasons, episode history and notebook. */
final class CollectionData {
    static final int HISTORY_LIMIT = 1000;
    final Map<String,JSONObject> seasons = new LinkedHashMap<>();
    final List<JSONObject> entries = new ArrayList<>();
    final JSONObject notes = new JSONObject();

    static String key(String title, int season) {
        return title.trim().toLowerCase(Locale.ROOT) + "/" + season;
    }

    static String key(JSONObject row) {
        return key(row.optString("title"), row.optInt("season", 1));
    }

    static String normalize(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).toLowerCase(Locale.ROOT)
            .replaceAll("\\p{M}+", "").replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    }

    static boolean matches(JSONObject row, String query) {
        if (normalize(row.optString("title")).contains(query)) return true;
        JSONObject media = row.optJSONObject("media");
        JSONObject names = media == null ? null : media.optJSONObject("title");
        if (names == null) return false;
        for (String field : new String[]{"english","native","romaji"}) {
            if (!names.isNull(field) && normalize(names.optString(field)).contains(query)) return true;
        }
        return false;
    }

    static int duration(JSONObject row) {
        JSONObject media = row.optJSONObject("media");
        int length = media == null ? 0 : media.optInt("duration");
        return length > 0 && length <= 1440 ? length : 0;
    }

    static int remaining(JSONObject row) {
        int total = row.optInt("total");
        return total > 0 ? Math.max(0, total - row.optInt("number")) : -1;
    }

    static boolean canAdvance(JSONObject row) {
        return row.optInt("number") < 9999 && remaining(row) != 0 && !"Terminé".equals(row.optString("status"));
    }

    static String time(long minutes) {
        if (minutes < 60) return minutes + " min";
        return minutes / 60 + " h" + (minutes % 60 == 0 ? "" : String.format(Locale.FRANCE, " %02d", minutes % 60));
    }

    static int session(int minutes, int duration, int remaining) {
        if (minutes < 0 || duration <= 0) return 0;
        int fits = minutes / duration;
        return remaining < 0 ? fits : Math.min(fits,remaining);
    }

    JSONObject export() throws JSONException {
        return new JSONObject().put("version",1).put("collection",new JSONArray(seasons.values()))
            .put("journal",new JSONArray(entries)).put("carnet",notes);
    }

    static CollectionData read(JSONObject root) throws JSONException {
        CollectionData data = new CollectionData();
        for (int i=0; i<root.getJSONArray("collection").length(); i++) {
            JSONObject row = root.getJSONArray("collection").getJSONObject(i);
            data.seasons.put(key(row),row);
        }
        JSONArray history = root.getJSONArray("journal");
        for (int i=0; i<history.length(); i++) data.entries.add(history.getJSONObject(i));
        JSONObject notebook = root.getJSONObject("carnet");
        for (Iterator<String> it=notebook.keys(); it.hasNext();) {
            String name=it.next();
            data.notes.put(name,notebook.get(name));
        }
        return data;
    }

    static CollectionData fromStream(java.io.InputStream in) throws java.io.IOException,JSONException {
        if (in==null) throw new java.io.IOException("Fichier inaccessible");
        java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
        byte[] buffer=new byte[16384];
        for (int n;(n=in.read(buffer))!=-1;) {
            if (n+bytes.size()>16*1024*1024) throw new java.io.IOException("Fichier trop volumineux");
            bytes.write(buffer,0,n);
        }
        return backup(new JSONObject(bytes.toString("UTF-8")));
    }

    static CollectionData backup(JSONObject root) throws JSONException {
        if (root.getInt("version")!=1) throw new JSONException("Version inconnue");
        JSONArray seasons = root.getJSONArray("collection");
        JSONArray history = root.getJSONArray("journal");
        JSONObject notes = root.getJSONObject("carnet");
        for (int i=0; i<seasons.length(); i++) {
            JSONObject row = seasons.getJSONObject(i);
            validate(row,0);
            if (!Arrays.asList(Shelf.STATES).contains(row.getString("status")) ||
                row.optInt("total") < 0 || row.optInt("total") > 9999 ||
                row.optString("group").length()>60) throw new JSONException("Saison invalide");
            if (row.has("media")) {
                JSONObject media=row.getJSONObject("media");
                if (media.getInt("id") <= 0 || media.toString().length()>60000 ||
                        media.getJSONObject("title").getString("romaji").trim().isEmpty())
                    throw new JSONException("Fiche invalide");
                media.remove("relations");
                media.remove("recommendations");
            }
        }
        for (int i=0; i<history.length(); i++) {
            JSONObject row = history.getJSONObject(i);
            validate(row,1);
            if (row.getLong("time") < 0 || row.getLong("time") > System.currentTimeMillis()+86400000L)
                throw new JSONException("Date invalide");
            row.put("key",key(row)+"/"+row.getInt("number"));
        }
        for (Iterator<String> it=notes.keys(); it.hasNext();) {
            String k=it.next();
            if (!k.matches("anime-[0-9]{1,10}(-score)?")) throw new JSONException("Carnet invalide");
            if (k.endsWith("-score")) {
                if (notes.getDouble(k)<0 || notes.getDouble(k)>5) throw new JSONException("Note invalide");
            } else if (!(notes.get(k) instanceof String)) throw new JSONException("Texte invalide");
        }
        CollectionData result = read(root);
        if (result.seasons.size()!=seasons.length()) throw new JSONException("Saison en double");
        return result;
    }

    private static void validate(JSONObject row, int minimum) throws JSONException {
        if (!(row.get("title") instanceof String) || row.getString("title").trim().isEmpty() ||
                row.getString("title").length()>300 || row.getInt("season")<1 || row.getInt("season")>999 ||
                row.getInt("number")<minimum || row.getInt("number")>9999)
            throw new JSONException("Épisode invalide");
    }

    void merge(CollectionData incoming) throws JSONException {
        for (JSONObject other:incoming.seasons.values()) {
            JSONObject row=seasons.get(key(other));
            if (row==null) seasons.put(key(other),other);
            else {
                if (other.optInt("number")>row.optInt("number")) {
                    row.put("number",other.optInt("number")).put("status",other.optString("status"));
                }
                for (String field:new String[]{"media","image","total","group","updated"}) {
                    if (!row.has(field) && other.has(field)) row.put(field,other.get(field));
                }
                if (other.optBoolean("favorite")) row.put("favorite",true);
            }
        }
        Map<String,JSONObject> byKey=new LinkedHashMap<>();
        for (JSONObject row:entries) byKey.put(row.getString("key"),row);
        for (JSONObject row:incoming.entries) {
            String key=row.getString("key");
            if (!byKey.containsKey(key)) byKey.put(key,row);
        }
        entries.clear();
        entries.addAll(byKey.values());
        entries.sort((a,b)->Long.compare(b.optLong("time"),a.optLong("time")));
        trim();
        for (Iterator<String> it=incoming.notes.keys(); it.hasNext();) {
            String k=it.next();
            if (!notes.has(k)) notes.put(k,incoming.notes.get(k));
        }
    }

    void trim() {
        if (entries.size()>HISTORY_LIMIT) entries.subList(HISTORY_LIMIT,entries.size()).clear();
    }

    void correct(String key,int number,long time) throws JSONException {
        JSONObject row=seasons.get(key);
        if (row==null || number<0 || number>9999 || (row.optInt("total")>0 && number>row.optInt("total")))
            throw new JSONException("Progression invalide");
        String state=number==0?"À voir":number==row.optInt("total")?"Terminé":"En cours";
        row.put("number",number).put("status",state).put("updated",time);
    }

    boolean recordNext(Episode episode,JSONObject media,long time) throws JSONException {
        JSONObject row=seasons.get(key(episode.title,episode.season));
        if(row==null || !Tonight.eligible(row) || episode.number!=row.optInt("number")+1)return false;
        JSONObject linked=row.optJSONObject("media");
        if(media!=null && linked!=null && linked.optInt("id")!=media.optInt("id"))return false;
        record(episode,false,time);
        return true;
    }

    void record(Episode episode, boolean synced, long time) throws JSONException {
        // A delayed network acknowledgement must not undo a progress correction.
        if (synced) {
            for (JSONObject row:entries)
                if (episode.key().equals(row.optString("key"))) row.put("synced",true);
            return;
        }
        String k=key(episode.title,episode.season);
        JSONObject row=seasons.get(k);
        if (row==null) {
            row=new JSONObject().put("title",episode.title).put("season",episode.season);
            seasons.put(k,row);
        }
        int number=Math.max(episode.number,row.optInt("number"));
        String status=row.optString("status","En cours");
        if (number>row.optInt("number")) status="En cours";
        if (row.optInt("total")>0 && number>=row.optInt("total")) status="Terminé";
        row.put("number",number).put("status",status).put("updated",time);
        JSONObject event=new JSONObject().put("key",episode.key()).put("title",episode.title)
            .put("season",episode.season).put("number",episode.number).put("time",time);
        for (Iterator<JSONObject> it=entries.iterator();it.hasNext();) {
            JSONObject prev=it.next();
            if (episode.key().equals(prev.optString("key"))) {
                if (prev.optBoolean("synced")) event.put("synced",true);
                it.remove();
            }
        }
        entries.add(0,event);
        trim();
    }

    int[] week(LocalDate today, ZoneId zone) {
        LocalDate monday=today.minusDays(today.getDayOfWeek().getValue()-1);
        int[] counts=new int[7];
        for (JSONObject event:entries) {
            LocalDate day=Instant.ofEpochMilli(event.optLong("time")).atZone(zone).toLocalDate();
            if (!day.isBefore(monday) && !day.isAfter(today)) counts[day.getDayOfWeek().getValue()-1]++;
        }
        return counts;
    }

    JSONObject find(JSONObject media) {
        int id=media.optInt("id");
        for (JSONObject row:seasons.values()) {
            JSONObject linked=row.optJSONObject("media");
            if (id>0 && linked!=null && linked.optInt("id")==id) return row;
        }
        JSONObject same=seasons.get(key(Feeds.title(media),1));
        return same!=null && same.has("media") ? null : same;
    }

    Set<LocalDate> activeDays(ZoneId zone) {
        Set<LocalDate> days=new HashSet<>();
        for (JSONObject row:entries)
            days.add(Instant.ofEpochMilli(row.optLong("time")).atZone(zone).toLocalDate());
        return days;
    }

    static int streak(Set<LocalDate> days, LocalDate today) {
        LocalDate day=days.contains(today)?today:today.minusDays(1);
        int count=0;
        while (days.contains(day)) {
            count++;
            day=day.minusDays(1);
        }
        return count;
    }
}
