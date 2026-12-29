package fr.animesync.partage;

import android.app.AlertDialog;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.util.Base64;
import android.widget.LinearLayout;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.concurrent.*;
import okhttp3.*;
import org.json.*;

/** Experimental HTTP activity publisher. Credentials remain in app-private storage. */
final class DiscordActivity {
    static final String ID="1587546686950211647", SCHEME="discord-"+ID;
    static final String REDIRECT=SCHEME+":/authorize/callback", SCOPE="sdk.social_layer_presence";
    private static final String API="https://discord.com/api/v10";
    private static final ExecutorService queue=Executors.newSingleThreadExecutor();
    private static final OkHttpClient http=new OkHttpClient.Builder().followRedirects(false).build();
    private static final Handler main=new Handler(Looper.getMainLooper());
    private static DiscordActivity owner;
    private Runnable renew;
    private Context context;
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("discordOAuth",0);}
    private static String encode(byte[] bytes){return Base64.encodeToString(bytes,Base64.URL_SAFE|Base64.NO_WRAP|Base64.NO_PADDING);}
    private static String random(){byte[] bytes=new byte[32];new SecureRandom().nextBytes(bytes);return encode(bytes);}
    static void controls(Home h,LinearLayout box,Runnable redraw){
        SharedPreferences p=prefs(h);
        h.text(box,"Activité Discord sur mobile",18,h.ui.ink);
        h.text(box,p.getString("status","Connexion facultative · expérimental"),14,h.ui.muted);
        if(p.contains("access")){
            h.button(box,"Déconnecter Discord",false,()->{
                if(owner!=null)owner.stop();
                queue.execute(()->{
                    try{remove(h);}catch(Exception ignored){}
                    p.edit().clear().apply();
                    h.runOnUiThread(()->{if(!h.isDestroyed())redraw.run();});
                });
            });
        }else h.button(box,"Connecter Discord",false,()->new AlertDialog.Builder(h)
            .setTitle("Autoriser Anime-SYNC")
            .setMessage("Discord demande aussi le droit de gérer tes amis et utilisateurs bloqués, de voir leur statut et de gérer des invitations. Anime-SYNC utilise cette autorisation pour afficher le titre et l’épisode pendant la lecture. Le mode privé désactive le partage. Tu peux révoquer l’accès dans Discord → Applications autorisées.")
            .setNegativeButton("Annuler",null).setPositiveButton("Continuer vers Discord",(d,w)->{
                try{
                    String verifier=random(),state=random();
                    String challenge=encode(MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
                    p.edit().putString("verifier",verifier).putString("state",state).putLong("started",System.currentTimeMillis()).apply();
                    Uri url=Uri.parse("https://discord.com/oauth2/authorize").buildUpon()
                        .appendQueryParameter("client_id",ID).appendQueryParameter("redirect_uri",REDIRECT)
                        .appendQueryParameter("response_type","code").appendQueryParameter("scope",SCOPE)
                        .appendQueryParameter("state",state).appendQueryParameter("code_challenge",challenge)
                        .appendQueryParameter("code_challenge_method","S256").build();
                    h.startActivity(new Intent(Intent.ACTION_VIEW,url));
                }catch(Exception e){h.toast("Impossible d’ouvrir Discord.");}
            }).show());
    }
    static boolean callback(Home h,Uri uri,Runnable redraw){
        if(!SCHEME.equals(uri.getScheme()))return false;
        SharedPreferences p=prefs(h);
        String state=p.getString("state",""),v=p.getString("verifier","");
        if(!REDIRECT.equals(uri.buildUpon().clearQuery().fragment(null).build().toString())||state.isEmpty()||
            !state.equals(uri.getQueryParameter("state"))||System.currentTimeMillis()-p.getLong("started",0)>600000)return true;
        p.edit().remove("verifier").remove("state").remove("started").apply();
        String code=uri.getQueryParameter("code");
        if(code==null){p.edit().putString("status","Autorisation annulée.").apply();return true;}
        queue.execute(()->{
            try{
                tokens(p,new FormBody.Builder().add("grant_type","authorization_code").add("code",code)
                    .add("redirect_uri",REDIRECT).add("code_verifier",v));
                p.edit().putString("status","Connecté · en attente de lecture").apply();
            }catch(Exception e){p.edit().putString("status","Connexion refusée · "+error(e)).apply();}
            h.runOnUiThread(()->{if(!h.isDestroyed())redraw.run();});
        });
        return true;
    }
    private static String error(Exception e){return e instanceof HttpError?"Discord HTTP "+((HttpError)e).status:"réponse ou réseau indisponible";}
    private static final class HttpError extends Exception{final int status;HttpError(int status){this.status=status;}}
    private static JSONObject request(String path,RequestBody body,String bearer)throws Exception{
        Request.Builder b=new Request.Builder().url(API+path).post(body);
        if(bearer!=null)b.header("Authorization","Bearer "+bearer);
        try(Response r=http.newCall(b.build()).execute()){
            if(!r.isSuccessful())throw new HttpError(r.code());
            return r.code()==204?new JSONObject():new JSONObject(r.body().string());
        }
    }
    private static void tokens(SharedPreferences p,FormBody.Builder form)throws Exception{
        JSONObject t=request("/oauth2/token",form.add("client_id",ID).build(),null);
        p.edit().putString("access",t.getString("access_token")).putString("refresh",t.optString("refresh_token",p.getString("refresh","")))
            .putLong("expires",System.currentTimeMillis()+1000L*t.getLong("expires_in")).apply();
    }
    private static String bearer(SharedPreferences p)throws Exception{
        if(System.currentTimeMillis()+30000>=p.getLong("expires",0))
            tokens(p,new FormBody.Builder().add("grant_type","refresh_token").add("refresh_token",p.getString("refresh","")));
        return p.getString("access","");
    }
    private static RequestBody json(JSONObject v){return RequestBody.create(MediaType.parse("application/json"),v.toString());}
    private static void remove(Context c)throws Exception{
        SharedPreferences p=prefs(c);
        if(!p.contains("session")||!p.contains("access"))return;
        try{request("/users/@me/headless-sessions/delete",json(new JSONObject().put("token",p.getString("session",""))),bearer(p));}
        catch(HttpError e){if(e.status!=404)throw e;}
        p.edit().remove("session").putString("status","Connecté · lecture arrêtée").apply();
    }
    void play(Context c,String title,String episode){
        if(!prefs(c).contains("access"))return;
        if(owner!=null)owner.stop();
        owner=this;
        context=c.getApplicationContext();
        renew=new Runnable(){public void run(){
            queue.execute(()->{
                SharedPreferences p=prefs(context);
                if(!p.contains("access"))return;
                try{
                    JSONObject a=new JSONObject().put("name","Anime-SYNC").put("type",3).put("platform","android")
                        .put("application_id",ID).put("details",title).put("state",episode);
                    JSONObject body=new JSONObject().put("activities",new JSONArray().put(a));
                    if(p.contains("session"))body.put("token",p.getString("session",""));
                    JSONObject out=request("/users/@me/headless-sessions",json(body),bearer(p));
                    p.edit().putString("session",out.getString("token")).putString("status","Épisode publié sur Discord").apply();
                }catch(Exception e){p.edit().putString("status","Publication interrompue · "+error(e)).apply();}
            });
            main.postDelayed(this,TimeUnit.MINUTES.toMillis(12));
        }};
        renew.run();
    }
    void stop(){
        if(owner!=this)return;
        owner=null;main.removeCallbacks(renew);
        queue.execute(()->{try{remove(context);}catch(Exception e){prefs(context).edit().putString("status","Arrêt à confirmer · "+error(e)).apply();}});
    }
}
