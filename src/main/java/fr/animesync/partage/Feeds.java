package fr.animesync.partage;

import android.content.Context;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;

final class Feeds {
    static String read(InputStream stream) throws IOException {
        try (BufferedReader r=new BufferedReader(new InputStreamReader(stream,StandardCharsets.UTF_8))) {
            StringBuilder b=new StringBuilder();
            String line;
            while ((line=r.readLine())!=null) b.append(line).append('\n');
            return b.toString();
        }
    }

    static String title(JSONObject m) { return display(m,"romaji"); }

    static String display(JSONObject m,String language) {
        JSONObject names=m.optJSONObject("title");
        if (names!=null) {
            for (String field:new String[]{language,"romaji","english","native"})
                if (!names.isNull(field) && !names.optString(field).trim().isEmpty()) return names.optString(field);
        }
        return "Animé";
    }

    static String cover(JSONObject m) {
        JSONObject img=m.optJSONObject("coverImage");
        return img==null?"":img.optString("large","");
    }

    static String formats(JSONObject m) {
        String format=m.optString("format","");
        switch (format) {
            case "MOVIE": format="Film"; break;
            case "TV": format="Série"; break;
            case "TV_SHORT": format="Série courte"; break;
            case "SPECIAL": format="Spécial"; break;
            case "MUSIC": format="Clip"; break;
            case "null": format=""; break;
        }
        if (m.optInt("seasonYear")>0) format+=(format.isEmpty()?"":"  ·  ")+m.optInt("seasonYear");
        return format;
    }

    static boolean visible(JSONObject media) {
        return media!=null && media.optInt("id")>0 && !media.optBoolean("isAdult",true)
            && "ANIME".equals(media.optString("type","ANIME"));
    }

    private static JSONObject query(Context c,String asset,JSONObject vars) throws Exception {
        JSONObject request=new JSONObject().put("query",read(c.getAssets().open(asset))).put("variables",vars);
        HttpURLConnection conn=(HttpURLConnection)new URL("https://graphql.anilist.co").openConnection();
        try {
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(7000);
            conn.setReadTimeout(10000);
            conn.setRequestProperty("Content-Type","application/json");
            conn.setDoOutput(true);
            try (OutputStream out=conn.getOutputStream()) {
                out.write(request.toString().getBytes(StandardCharsets.UTF_8));
            }
            int code=conn.getResponseCode();
            if (code==429) throw new IOException("Réessaie dans un instant.");
            if (code!=200) throw new IOException("AniList indisponible.");
            return new JSONObject(read(conn.getInputStream())).getJSONObject("data");
        } finally { conn.disconnect(); }
    }

    static JSONObject platforms(Context c,int id) throws Exception {
        return query(c,"playback.graphql",new JSONObject().put("id",id)).getJSONObject("Media");
    }

    private static final okhttp3.OkHttpClient catalogue=new okhttp3.OkHttpClient.Builder()
        .callTimeout(15,java.util.concurrent.TimeUnit.SECONDS).build();

    static okhttp3.Call catalogueCall(Context c,boolean agenda,JSONObject vars)throws Exception {
        String graph=read(c.getAssets().open(agenda?"agenda.graphql":"explore.graphql"));
        String json=new JSONObject().put("query",graph).put("variables",vars).toString();
        return catalogue.newCall(new okhttp3.Request.Builder().url("https://graphql.anilist.co")
            .post(okhttp3.RequestBody.create(json,okhttp3.MediaType.get("application/json"))).build());
    }

    static JSONObject cataloguePage(okhttp3.Call call,boolean agenda)throws Exception {
        JSONObject feed;
        try(okhttp3.Response response=call.execute()) {
            if(!response.isSuccessful() || response.body()==null)throw new IOException("Catalogue indisponible");
            feed=new JSONObject(response.body().string()).getJSONObject("data").getJSONObject("Page");
        }
        JSONArray raw=feed.getJSONArray(agenda?"airingSchedules":"media");
        JSONArray rows=new JSONArray();
        for (int i=0;i<raw.length();i++) {
            JSONObject item=raw.getJSONObject(i);
            JSONObject media=agenda?item.optJSONObject("media"):item;
            if (!visible(media)) continue;
            if (agenda) media.put("airingAt",item.getLong("airingAt")).put("airEpisode",item.getInt("episode"));
            rows.put(media);
        }
        return new JSONObject().put("items",rows).put("more",feed.getJSONObject("pageInfo").optBoolean("hasNextPage"));
    }

    static JSONObject details(Context c,int id,int mal) throws Exception {
        if (id<=0 && mal<=0) throw new IOException("Identifiant inconnu.");
        JSONObject vars=id>0?new JSONObject().put("id",id):new JSONObject().put("mal",mal);
        JSONObject media=query(c,"related.graphql",vars).getJSONObject("Media");
        if (!visible(media)) throw new IOException("Fiche indisponible.");
        return media;
    }

    static JSONObject agendaWindow(LocalDate date,ZoneId zone,int days,long now) throws JSONException {
        long start=date.atStartOfDay(zone).toEpochSecond();
        long end=date.plusDays(days).atStartOfDay(zone).toEpochSecond();
        return new JSONObject().put("from",Math.max(start-1,now)).put("until",end);
    }

    /** Reuse the weekly cache for a date or collection filter while the request runs. */
    static JSONArray cachedAgenda(JSONArray week,JSONObject window) {
        long from=window.optLong("from"),until=window.optLong("until");
        JSONArray ids=window.optJSONArray("ids");
        Set<Integer> wanted=new HashSet<>();
        if(ids!=null)for(int i=0;i<ids.length();i++)wanted.add(ids.optInt(i));
        JSONArray result=new JSONArray();
        for(int i=0;i<week.length();i++) {
            JSONObject item=week.optJSONObject(i);
            if(!visible(item) || (ids!=null && !wanted.contains(item.optInt("id"))))continue;
            long time=item.optLong("airingAt");
            if(time>from && time<until)result.put(item);
        }
        return result;
    }

    static String genre(String genre) {
        switch (genre) {
            case "Adventure": return "Aventure";
            case "Comedy": return "Comédie";
            case "Drama": return "Drame";
            case "Mystery": return "Mystère";
            case "Horror": return "Horreur";
            case "Psychological": return "Psychologique";
            case "Slice of Life": return "Tranche de vie";
            case "Supernatural": return "Surnaturel";
            case "Sci-Fi": return "Science-fiction";
            case "Sports": return "Sport";
            case "Music": return "Musique";
            default: return genre;
        }
    }
}
