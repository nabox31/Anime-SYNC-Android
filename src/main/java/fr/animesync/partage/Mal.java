package fr.animesync.partage;

import android.content.*;
import android.net.Uri;
import android.util.Base64;
import org.json.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.*;

final class Mal {
    static final String REDIRECT="fr.animesync.atelier.lectures://oauth/callback", API="https://api.myanimelist.net/v2/";
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("mal",Context.MODE_PRIVATE);}
    static String random(){byte[] bytes=new byte[48];new SecureRandom().nextBytes(bytes);return Base64.encodeToString(bytes,Base64.URL_SAFE|Base64.NO_WRAP|Base64.NO_PADDING);}
    static Uri login(Context c,String client){
        String state=random(), verifier=random();
        prefs(c).edit().putString("pendingClient",client).putString("state",state).putString("verifier",verifier).apply();
        return Uri.parse("https://myanimelist.net/v1/oauth2/authorize").buildUpon()
          .appendQueryParameter("response_type","code").appendQueryParameter("client_id",client)
          .appendQueryParameter("redirect_uri",REDIRECT).appendQueryParameter("state",state)
          .appendQueryParameter("code_challenge",verifier).appendQueryParameter("code_challenge_method","plain").build();
    }
    static String form(String... args){
        Uri.Builder b=new Uri.Builder();for(int i=0;i<args.length;i+=2)b.appendQueryParameter(args[i],args[i+1]);return b.build().getEncodedQuery();
    }
    static JSONObject request(String url,String method,String token,String body)throws Exception {
        HttpURLConnection conn=(HttpURLConnection)new URL(url).openConnection();
        try{
            conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(12000);conn.setReadTimeout(12000);conn.setRequestMethod(method);
            if(token!=null)conn.setRequestProperty("Authorization","Bearer "+token);
            if(body!=null){conn.setDoOutput(true);conn.setRequestProperty("Content-Type","application/x-www-form-urlencoded");try(OutputStream out=conn.getOutputStream()){out.write(body.getBytes(StandardCharsets.UTF_8));}}
            int code=conn.getResponseCode();
            if(code<200||code>=300)throw new IOException("MyAnimeList a répondu HTTP "+code+".");
            StringBuilder result=new StringBuilder();try(BufferedReader r=new BufferedReader(new InputStreamReader(conn.getInputStream(),StandardCharsets.UTF_8))){String line;while((line=r.readLine())!=null)result.append(line);}
            return new JSONObject(result.toString());
        }finally{conn.disconnect();}
    }
    static synchronized void authorize(Context c,Uri callback)throws Exception {
        SharedPreferences p=prefs(c);String state=p.getString("state",""),client=p.getString("pendingClient","");
        if(!REDIRECT.equals(callback.buildUpon().clearQuery().fragment(null).build().toString())||state.isEmpty()||!state.equals(callback.getQueryParameter("state")))throw new Exception("Retour de connexion invalide.");
        String code=callback.getQueryParameter("code");if(code==null)throw new Exception("Connexion annulée.");
        String verifier=p.getString("verifier","");
        p.edit().remove("state").remove("verifier").remove("pendingClient").apply();
        tokens(p,client,form("grant_type","authorization_code","client_id",client,"code",code,"code_verifier",verifier,"redirect_uri",REDIRECT));
    }
    static void tokens(SharedPreferences p,String client,String payload)throws Exception {
        JSONObject data=request("https://myanimelist.net/v1/oauth2/token","POST",null,payload);
        p.edit().putString("client",client).putString("access",data.getString("access_token")).putString("refresh",data.getString("refresh_token"))
          .putLong("expires",System.currentTimeMillis()+1000L*data.getLong("expires_in")).apply();
    }
    static String normalize(String s){return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+"," ").trim();}
    private static String access(Context c)throws Exception {
        SharedPreferences p=prefs(c);
        if(!p.contains("access"))throw new Exception("Connecte ton compte depuis Espace → Réglages.");
        if(p.getLong("expires",0)<System.currentTimeMillis()+60000)
            tokens(p,p.getString("client",""),form("grant_type","refresh_token","client_id",p.getString("client",""),"refresh_token",p.getString("refresh","")));
        return p.getString("access","");
    }
    static long lastUpdate(String date) {
        try { return java.time.OffsetDateTime.parse(date).toInstant().toEpochMilli(); }
        catch (java.time.DateTimeException ignored) {return 0;}
    }
    static synchronized JSONArray collection(Context c)throws Exception {
        String token=access(c);
        JSONArray result=new JSONArray();
        for(int offset=0;;offset+=100){
            JSONObject page=request(API+"users/@me/animelist?"+form("fields","list_status,num_episodes,main_picture","limit","100","offset",""+offset),"GET",token,null);
            JSONArray data=page.getJSONArray("data");
            for(int i=0;i<data.length();i++){
                JSONObject entry=data.getJSONObject(i), node=entry.getJSONObject("node"), ls=entry.getJSONObject("list_status");
                JSONObject pic=node.optJSONObject("main_picture");
                result.put(new JSONObject().put("title",node.getString("title")).put("id",node.getInt("id"))
                    .put("status",Shelf.status(ls.optString("status"))).put("number",ls.optInt("num_episodes_watched"))
                    .put("total",node.optInt("num_episodes")).put("score",ls.optInt("score"))
                    .put("updated",lastUpdate(ls.optString("updated_at")))
                    .put("image",pic==null?"":pic.optString("medium")));
            }
            if(data.length()==0 || page.optJSONObject("paging")==null || !page.getJSONObject("paging").has("next"))break;
        }
        if(!token.equals(prefs(c).getString("access","")))throw new Exception("La connexion au compte a changé.");
        prefs(c).edit().putString("catalogue",result.toString()).apply();
        return result;
    }
    static synchronized JSONObject entry(Context c,int id)throws Exception {
        return request(API+"anime/"+id+"?fields=num_episodes,my_list_status","GET",access(c),null);
    }
    static synchronized void updateEntry(Context c,int id,String status,int watched,int score,JSONObject before)throws Exception {
        List<String> fields=new ArrayList<>();
        if(before==null || !status.equals(before.optString("status")))Collections.addAll(fields,"status",status);
        if(before==null || watched!=before.optInt("num_episodes_watched"))Collections.addAll(fields,"num_watched_episodes",String.valueOf(watched));
        if(before==null || score!=before.optInt("score"))Collections.addAll(fields,"score",String.valueOf(score));
        if(fields.isEmpty())return;
        request(API+"anime/"+id+"/my_list_status","PUT",access(c),form(fields.toArray(new String[0])));
        prefs(c).edit().remove("catalogue").apply();
    }
    static synchronized void save(Context c,String title,int season,int ep)throws Exception {
        String token=access(c),query=season==1?title:title+" Season "+season;
        JSONArray list=request(API+"anime?"+form("q",query,"limit","20","fields","alternative_titles,media_type"),"GET",token,null).getJSONArray("data");
        Set<Integer> ids=new HashSet<>();
        for(int i=0;i<list.length();i++){
            JSONObject n=list.getJSONObject(i).getJSONObject("node");
            if(!"tv".equals(n.optString("media_type")))continue;
            List<String> names=new ArrayList<>();names.add(n.optString("title"));JSONObject alt=n.optJSONObject("alternative_titles");
            if(alt!=null){names.add(alt.optString("en"));JSONArray synonyms=alt.optJSONArray("synonyms");if(synonyms!=null)for(int j=0;j<synonyms.length();j++)names.add(synonyms.optString(j));}
            for(String name:names)if(normalize(name).equals(normalize(query)))ids.add(n.getInt("id"));
        }
        if(ids.size()!=1)throw new Exception("Série ou saison ambiguë sur MyAnimeList. Mise à jour suspendue.");
        String url=API+"anime/"+ids.iterator().next();
        JSONObject anime=request(url+"?fields=num_episodes,my_list_status","GET",token,null), status=anime.optJSONObject("my_list_status");
        int total=anime.optInt("num_episodes");
        if(total>0&&ep>total)throw new Exception("Numéro hors saison sur MyAnimeList.");
        if(status!=null && status.optInt("num_episodes_watched")>=ep)return;
        request(url+"/my_list_status","PUT",token,form("num_watched_episodes",""+ep,"status",total==ep?"completed":"watching"));
    }
}
