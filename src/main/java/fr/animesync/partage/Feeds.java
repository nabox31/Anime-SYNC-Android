package fr.animesync.partage;

import android.content.Context;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

final class Feeds {
    static String read(InputStream stream)throws IOException {
        try(BufferedReader r=new BufferedReader(new InputStreamReader(stream,StandardCharsets.UTF_8))){
            StringBuilder b=new StringBuilder();String line;
            while((line=r.readLine())!=null)b.append(line).append('\n');
            return b.toString();
        }
    }
    static String title(JSONObject m){
        JSONObject names=m.optJSONObject("title");
        return names==null?"Animé":names.optString("romaji","Animé");
    }
    static String cover(JSONObject m){
        JSONObject img=m.optJSONObject("coverImage");return img==null?"":img.optString("large","");
    }
    static String formats(JSONObject m){
        String format=m.optString("format","");
        if("MOVIE".equals(format))format="Film";
        if("TV".equals(format))format="Série TV";
        if("null".equals(format))format="";
        return format+(m.optInt("seasonYear")>0?"   ·   "+m.optInt("seasonYear"):"");
    }
    static JSONObject load(Context c,String mode,String term,int page)throws Exception{
        boolean agenda="Agenda".equals(mode);
        JSONObject vars=new JSONObject().put("calendar",agenda).put("page",page)
            .put("from",System.currentTimeMillis()/1000);
        String sort="Tendances".equals(mode)?"TRENDING_DESC":"Classement".equals(mode)?"SCORE_DESC":"Recherche".equals(mode)?"SEARCH_MATCH":"POPULARITY_DESC";
        vars.put("sort",new JSONArray().put(sort));
        if("Recherche".equals(mode))vars.put("term",term);
        if("Genres".equals(mode))vars.put("genre",term);
        JSONObject request=new JSONObject().put("query",read(c.getAssets().open(agenda?"agenda.graphql":"explore.graphql"))).put("variables",vars);
        HttpURLConnection conn=(HttpURLConnection)new URL("https://graphql.anilist.co").openConnection();
        try{
            conn.setRequestMethod("POST");conn.setConnectTimeout(8000);conn.setReadTimeout(12000);
            conn.setRequestProperty("Content-Type","application/json");conn.setDoOutput(true);
            try(OutputStream out=conn.getOutputStream()){out.write(request.toString().getBytes(StandardCharsets.UTF_8));}
            int code=conn.getResponseCode();
            if(code==429)throw new IOException("AniList reçoit trop de demandes. Réessaie dans un moment.");
            if(code!=200)throw new IOException("AniList est indisponible (HTTP "+code+").");
            JSONObject feed=new JSONObject(read(conn.getInputStream())).getJSONObject("data").getJSONObject("Page");
            JSONArray raw=feed.getJSONArray(agenda?"airingSchedules":"media"), rows=new JSONArray();
            for(int i=0;i<raw.length();i++){
                JSONObject item=raw.getJSONObject(i),m=agenda?item.optJSONObject("media"):item;
                if(m==null||m.optBoolean("isAdult",true))continue;
                if(agenda)m.put("airingAt",item.getLong("airingAt")).put("airEpisode",item.getInt("episode"));
                rows.put(m);
            }
            return new JSONObject().put("items",rows).put("more",feed.getJSONObject("pageInfo").optBoolean("hasNextPage"));
        }finally{conn.disconnect();}
    }
}
