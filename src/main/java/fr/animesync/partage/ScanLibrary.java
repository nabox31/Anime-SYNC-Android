package fr.animesync.partage;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.widget.Toast;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.*;
import android.widget.FrameLayout;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;

public final class ScanLibrary extends Activity {
    private static final String LOCAL="lectures.animesync.invalid", HOST="https://anime-sama.tv";
    private static final Pattern SECTION=Pattern.compile("panneauScan\\(\\s*[\"'](.*?)[\"']\\s*,\\s*[\"']([a-zA-Z0-9_/-]+/vf)/?[\"']\\s*\\)");
    private static final Pattern CALL=Pattern.compile("\\b(resetListe|creerListe|newSPF?|finirListe)\\(([^)]*)\\)");
    private WebView web;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        android.content.SharedPreferences prefs=getSharedPreferences("preferences",MODE_PRIVATE);
        Atelier.Palette palette=Atelier.Palette.read(prefs);
        FrameLayout root=new FrameLayout(this);
        root.setBackgroundColor(0xff171819);
        root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
        setContentView(root);web=new WebView(this);root.addView(web);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setAllowFileAccess(false);web.getSettings().setAllowContentAccess(false);
        web.setBackgroundColor(0xff171819);
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){
                Uri u=r.getUrl();
                if(r.isForMainFrame() && "https".equals(u.getScheme()) && LOCAL.equals(u.getHost())
                    && "/catalogue".equals(u.getPath())){finish();return true;}
                if(r.isForMainFrame() && r.hasGesture() && "https".equals(u.getScheme())
                    && "actualitte.com".equals(u.getEncodedAuthority()) && u.getPath()!=null
                    && u.getPath().startsWith("/livres/")){
                    try {startActivity(new Intent(Intent.ACTION_VIEW,u));}
                    catch(ActivityNotFoundException e){Toast.makeText(ScanLibrary.this,"Aucun navigateur disponible.",Toast.LENGTH_SHORT).show();}
                    return true;
                }
                return !("https".equals(u.getScheme())&&LOCAL.equals(u.getHost())&&"/manhwa.html".equals(u.getPath()));
            }
            @Override public WebResourceResponse shouldInterceptRequest(WebView w,WebResourceRequest r){
                Uri u=r.getUrl();
                if(!LOCAL.equals(u.getHost()))return null;
                try{
                    String path=u.getPath();
                    if("/decor.webp".equals(path))
                        return new WebResourceResponse("image/webp",null,getResources().openRawResource(palette.artwork()));
                    if("/manhwa.html".equals(path)||"/manhwa-index.js".equals(path)||"/lectures.js".equals(path)||"/lectures.css".equals(path)){
                        String type=path.endsWith(".js")?"application/javascript":path.endsWith(".css")?"text/css":"text/html";
                        return new WebResourceResponse(type,"UTF-8",getAssets().open(path.substring(1)));
                    }
                    String slug=u.getQueryParameter("s");
                    if(slug==null||!slug.matches("[a-z0-9_-]+"))throw new IOException();
                    if("/fiche".equals(path))return json(fiche(slug));
                    String group=u.getQueryParameter("g");
                    if("/chapitres".equals(path)&&group!=null&&group.matches("[A-Za-z0-9_-]+(?:/[A-Za-z0-9_-]+)*/vf"))
                        return json(chapters(slug,group));
                }catch(Exception ignored){}
                return json(new JSONObject());
            }
        });
        Uri.Builder entry=Uri.parse("https://"+LOCAL+"/manhwa.html").buildUpon()
            .appendQueryParameter("theme",palette.name().toLowerCase(Locale.ROOT))
            .appendQueryParameter("light",prefs.getBoolean("night",true)?"0":"1");
        String slug=getIntent().getStringExtra("slug");
        if(slug!=null && slug.matches("[a-z0-9_-]+"))entry.appendQueryParameter("entry",slug).fragment(slug);
        web.loadUrl(entry.build().toString());
    }
    private static WebResourceResponse json(JSONObject obj){
        return new WebResourceResponse("application/json","UTF-8",new ByteArrayInputStream(obj.toString().getBytes(StandardCharsets.UTF_8)));
    }
    private static String script(Element e){
        return e.data().replaceAll("(?s)/\\*.*?\\*/","").replaceAll("(?m)^\\s*//.*$","");
    }
    private static Document page(String url)throws IOException{
        return Jsoup.connect(url).timeout(16000).maxBodySize(2000000).get();
    }
    private static JSONObject fiche(String slug)throws Exception{
        Document doc=page(HOST+"/catalogue/"+slug+"/");
        Element synopsis=doc.selectFirst("#synopsisText");
        JSONArray groups=new JSONArray();Set<String> seen=new HashSet<>();
        for(Element e:doc.select("script:not([src])")){
            Matcher match=SECTION.matcher(script(e));
            while(match.find())if(seen.add(match.group(2)))groups.put(new JSONArray().put(match.group(1)).put(match.group(2)));
        }
        if(doc.selectFirst("#synopsisText,.oe-genres,.oe-h2")==null && seen.isEmpty())throw new IOException();
        return new JSONObject().put("summary",synopsis==null?"":synopsis.text())
            .put("genres",new JSONArray(doc.select(".oe-genres .genre-pill").eachText())).put("groups",groups);
    }
    private static JSONObject chapters(String slug,String group)throws Exception{
        Document doc=page(HOST+"/catalogue/"+slug+"/"+group+"/");
        Element header=doc.selectFirst("#titreOeuvre");
        if(header==null)throw new IOException();
        String name=header.html();
        String raw=Jsoup.connect(HOST+"/s2/scans/get_nb_chap_et_img.php").data("oeuvre",name)
            .timeout(16000).ignoreContentType(true).execute().body();
        if(raw.trim().equals("[]"))raw="{}";
        JSONObject counts=new JSONObject(raw);TreeMap<Integer,Integer> ids=new TreeMap<>();
        for(Iterator<String> it=counts.keys();it.hasNext();){
            String key=it.next();int pages=counts.optInt(key);
            if(key.matches("[1-9][0-9]{0,4}")&&pages>0)ids.put(Integer.parseInt(key),pages);
        }
        ArrayList<String> labels=new ArrayList<>();int specials=0,max=ids.isEmpty()?0:ids.lastKey();
        for(Element e:doc.select("script:not([src])")){
            Matcher m=CALL.matcher(script(e));
            while(m.find()){
                String fn=m.group(1),arg=m.group(2).trim().replaceAll("^[\"']|[\"']$","");
                if(fn.equals("resetListe")){labels.clear();specials=0;}
                else if(fn.startsWith("newSP")){labels.add(fn.equals("newSPF")?arg:"Chapitre "+arg);specials++;}
                else {
                    String[] range=arg.split("\\s*,\\s*");
                    if(!range[0].matches("[0-9]{1,5}"))continue;
                    int first=Integer.parseInt(range[0]),end=max-specials;
                    if(fn.equals("creerListe")){
                        if(range.length!=2||!range[1].matches("[0-9]{1,5}"))continue;
                        end=Integer.parseInt(range[1]);
                    }
                    for(int i=first;i<=end&&labels.size()<max;i++)labels.add("Chapitre "+i);
                }
            }
        }
        JSONArray chapters=new JSONArray();
        for(Map.Entry<Integer,Integer> e:ids.entrySet()){
            int id=e.getKey();chapters.put(new JSONArray().put(id).put(id<=labels.size()?labels.get(id-1):"Chapitre "+id).put(e.getValue()));
        }
        return new JSONObject().put("name",name).put("chapters",chapters);
    }
    @Override public void onBackPressed(){web.evaluateJavascript("typeof goBack==='function' && goBack()",value->{if(!"true".equals(value))finish();});}
    @Override protected void onDestroy(){web.stopLoading();web.destroy();super.onDestroy();}
}
