package fr.animesync.partage;

import android.app.*;
import android.content.*;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import org.json.*;
import java.util.List;

/** Explicitly opened, restricted site player. Only the visible page's normal controls are used. */
public final class SiteScreen extends StudioScreen {
    private WebView web;
    private LinearLayout choices;
    private TextView status;
    private String address,script;
    private int episode,revision;
    private WebChromeClient.CustomViewCallback custom;
    private View video;
    private boolean error;
    private boolean franime;
    private String searchTitle;
    private int requestedReader=-1;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        address=VideoLinks.safe(getIntent().getStringExtra("url"));
        franime=Sites.franime(address);
        searchTitle=getIntent().getStringExtra("title");
        episode=getIntent().getIntExtra("episode",1);
        if(VoiranimePage.route(address)!=null)requestedReader=getIntent().getIntExtra("reader",-1);
        if(Sites.name(address).isEmpty() || episode<1 || episode>9999){finish();return;}
        try {
            script=Feeds.read(getAssets().open("player-controls.js"));
            web=new WebView(this);
        } catch(Exception e) {
            toolbar(Sites.name(address));
            section(page,"Lecteur web indisponible");
            text(page,"Cette page a besoin d’Android System WebView. Tu peux l’ouvrir dans ton navigateur ou revenir aux sources directes.",16,ui.muted);
            button(page,"Ouvrir dans le navigateur",true,this::external);
            button(page,"Retour aux sources",false,this::finish);
            return;
        }
        LinearLayout row=toolbar(Sites.name(address));
        if(franime)chip(row,"Recherche",false,()->web.loadUrl(Sites.franimeSearch(searchTitle)));
        else chip(row,"Extraire",true,()->run("extract",0));
        chip(row,"Site ↗",false,this::external);
        status=text(page,"Ouverture de "+Uri.parse(address).getHost()+"…",13,ui.muted);
        choices=rail(page);
        page.addView(web,new LinearLayout.LayoutParams(-1,0,1));
        WebSettings prefs=web.getSettings();
        prefs.setAllowFileAccess(false);
        prefs.setAllowContentAccess(false);
        prefs.setAllowFileAccessFromFileURLs(false);
        prefs.setAllowUniversalAccessFromFileURLs(false);
        prefs.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        prefs.setMediaPlaybackRequiresUserGesture(true);
        prefs.setJavaScriptCanOpenWindowsAutomatically(false);
        prefs.setSupportMultipleWindows(true);
        prefs.setDomStorageEnabled(true);
        prefs.setJavaScriptEnabled(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest request) {
                if(!"https".equals(request.getUrl().getScheme()))return true;
                return request.isForMainFrame() && !allowed(request.getUrl().toString());
            }
            @Override public void onPageStarted(WebView v,String url,Bitmap icon) {
                revision++;
                error=false;
                choices.removeAllViews();
                if(!allowed(url)) {
                    v.stopLoading();
                    status.setText(R.string.browser_blocked);
                }
            }
            @Override public void onPageFinished(WebView v,String url) {
                if(error || !allowed(url) || !allowed(v.getUrl()))return;
                if(franime) {
                    String reader=getIntent().getStringExtra("frReader");
                    if(reader!=null && address.equals(url)){
                        try {
                            JSONObject q=new JSONObject(getIntent().getStringExtra("frQuery")).put("select",reader);
                            selectFranime(Feeds.read(getAssets().open("franime-episode.js"))+"("+q+")",reader,revision,0);
                        }catch(Exception e){status.setText("Choisis le lecteur dans le menu FRAnime.");}
                        return;
                    }
                    status.setText("Choisis la langue, l’épisode et le lecteur dans FRAnime.");
                    return;
                }
                int token=revision;
                v.postDelayed(()->{
                    if(token!=revision || isFinishing() || web==null || error)return;
                    int slot=Sites.canonical(address).equals(Sites.canonical(v.getUrl()))?requestedReader:-1;
                    requestedReader=-1;
                    run("init",slot);
                },450);
            }
            @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e) {
                if(r.isForMainFrame())failed();
            }
            @Override public void onReceivedHttpError(WebView v,WebResourceRequest r,WebResourceResponse e) {
                if(r.isForMainFrame())failed();
            }
        });
        web.setWebChromeClient(new WebChromeClient(){
            @Override public void onShowCustomView(View view,CustomViewCallback callback) {
                if(video!=null){callback.onCustomViewHidden();return;}
                video=view;
                custom=callback;
                page.setVisibility(View.GONE);
                addContentView(video,new ViewGroup.LayoutParams(-1,-1));
            }
            @Override public void onHideCustomView(){exitVideo();}
        });
        web.loadUrl(address);
    }

    private void selectFranime(String command,String reader,int token,int attempt) {
        if(web==null || token!=revision || !address.equals(web.getUrl()) || isFinishing())return;
        web.evaluateJavascript(command,raw->{
            if(web==null || token!=revision || isFinishing())return;
            try {
                if(new JSONObject(raw).optBoolean("selected")){
                    status.setText(reader+" · Appuie sur Regarder l’épisode.");return;
                }
            }catch(JSONException ignored){}
            if(attempt<35)web.postDelayed(()->selectFranime(command,reader,token,attempt+1),350);
            else status.setText("Ce lecteur a changé. Vérifie le menu FRAnime.");
        });
    }

    private boolean allowed(String url) {
        String clean=VideoLinks.safe(url);
        if(franime)return Sites.franime(clean);
        return !clean.isEmpty() && Uri.parse(address).getHost().equalsIgnoreCase(Uri.parse(clean).getHost());
    }

    private void failed() {
        error=true;
        status.setText(R.string.page_offline);
        choices.removeAllViews();
        String current=allowed(web.getUrl())?web.getUrl():address;
        chip(choices,"Réessayer",false,()->web.loadUrl(current));
    }

    private void run(String action,int index) {
        if(web==null || !allowed(web.getUrl()))return;
        int token=revision;
        // Only constants and integer indices are interpolated, never text from the page.
        web.evaluateJavascript(script+"("+episode+",'"+action+"',"+index+")",raw->{
            if(token!=revision || isFinishing() || web==null || !allowed(web.getUrl()))return;
            try {
                if(raw==null || raw.length()>90000)throw new JSONException("Invalid controls");
                JSONObject data=new JSONObject(raw);
                JSONArray names=data.getJSONArray("choices");
                String pageUrl=VideoLinks.safe(web.getUrl());
                Episode known=ShareLink.resolve(pageUrl,0);
                boolean match=(known==null || known.number==episode) &&
                    (data.isNull("episode")?!Sites.seasonPage(pageUrl):data.optInt("episode")==episode);
                boolean landing="/".equals(Uri.parse(pageUrl).getPath());
                status.setText(landing?"Recherche le titre sur "+Uri.parse(address).getHost()+" et ouvre la saison.":
                    match?"Ép. "+episode+"   ·   "+Uri.parse(address).getHost()+"   ·   Lance la vidéo sur la page":
                    "Vérifie l’épisode "+episode+" dans le menu du site.");
                choices.removeAllViews();
                int selected=data.optInt("current",-1);
                if(index>=0 && "init".equals(action) && selected!=index)
                    status.setText(R.string.menu_changed);
                for(int i=0;i<Math.min(VideoLinks.LIMIT,names.length());i++) {
                    if(names.isNull(i))continue;
                    int which=i;
                    Button item=chip(choices,names.optString(i,"Lecteur "+(i+1)),i==selected,()->run("reader",which));
                    if(i==selected)item.post(()->item.requestRectangleOnScreen(
                        new android.graphics.Rect(0,0,item.getWidth(),item.getHeight()),true));
                }
                if(!landing) {
                    chip(choices,"Voir le lecteur",false,()->run("focus",0));
                    chip(choices,"Ajouter cette page",false,()->{
                        setResult(RESULT_OK,new Intent().putExtra("url",pageUrl).putExtra("page",true));
                        finish();
                    });
                }
                if("extract".equals(action)) {
                    if(!match){toast("Choisis d’abord l’épisode "+episode+" sur le site.");return;}
                    offer(data.getJSONArray("links"));
                }
            } catch(JSONException e) {
                status.setText(R.string.web_player);
            }
        });
    }

    private void offer(JSONArray found) throws JSONException {
        VideoLinks result=new VideoLinks();
        for(int i=0;i<Math.min(13,found.length());i++) {
            JSONObject item=found.getJSONObject(i);
            String link=VideoLinks.safe(item.optString("url"));
            if(link.isEmpty() || link.equals(address))continue;
            result.add(new VideoLinks.Link(link,VideoLinks.format(link,item.optString("type")),""));
        }
        List<VideoLinks.Link> list=result.all();
        if(list.isEmpty()){toast("Pas de lien public. Utilise le lecteur de la page.");return;}
        String[] labels=new String[list.size()];
        for(int i=0;i<list.size();i++) {
            VideoLinks.Link l=list.get(i);
            labels[i]=(l.playable()?"Lire · "+l.kind:"Analyser le lecteur")+" · "+l.host();
        }
        new AlertDialog.Builder(this).setTitle("Sources de la page").setItems(labels,(d,i)->{
            VideoLinks.Link item=list.get(i);
            String type="HLS".equals(item.kind)?"application/x-mpegURL":
                "DASH".equals(item.kind)?"application/dash+xml":item.playable()?"video/*":"";
            setResult(RESULT_OK,new Intent().putExtra("url",item.url).putExtra("type",type));
            finish();
        }).setNegativeButton("Rester sur la page",null).show();
    }

    private void exitVideo() {
        if(video==null)return;
        ((ViewGroup)video.getParent()).removeView(video);
        video=null;
        page.setVisibility(View.VISIBLE);
        custom.onCustomViewHidden();
        custom=null;
    }

    private void external() {
        String pageUrl=web!=null && allowed(web.getUrl())?web.getUrl():address;
        try {startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(pageUrl)).addCategory(Intent.CATEGORY_BROWSABLE));}
        catch(ActivityNotFoundException e){toast("Navigateur indisponible.");}
    }

    @Override public void onBackPressed(){
        if(video!=null)exitVideo();
        else if(web!=null && web.canGoBack())web.goBack();
        else super.onBackPressed();
    }
    @Override protected void onPause(){if(web!=null)web.onPause();super.onPause();}
    @Override protected void onResume(){super.onResume();if(web!=null)web.onResume();}
    @Override protected void onDestroy() {
        revision++;
        exitVideo();
        if(web!=null) {
            web.stopLoading();
            page.removeView(web);
            web.destroy();
            web=null;
        }
        super.onDestroy();
    }
}
