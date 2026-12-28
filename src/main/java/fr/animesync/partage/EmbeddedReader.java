package fr.animesync.partage;

import android.graphics.Color;
import android.view.*;
import android.webkit.*;
import java.util.Locale;

/** A single publisher-supplied iframe, opened explicitly. No Java bridge, traffic inspection or popups. */
final class EmbeddedReader {
    private static final String SHELL="https://player.invalid/";
    private final PlaybackScreen host;
    private WebView web;
    private View video;
    private WebChromeClient.CustomViewCallback custom;

    EmbeddedReader(PlaybackScreen host) {this.host=host;}

    static String document(String address) {
        String safe=VideoLinks.safe(address);
        if(safe.isEmpty())throw new IllegalArgumentException("Invalid reader");
        String escaped=safe.replace("&","&amp;").replace("\"","&quot;").replace("<","&lt;").replace(">","&gt;");
        return "<!doctype html><meta name='viewport' content='width=device-width,initial-scale=1'>"+
            "<meta name='referrer' content='no-referrer'>"+
            "<style>body{margin:0;background:#000}iframe{position:fixed;inset:0;top:0;left:0;border:0;width:100%;height:100%}</style>"+
            "<iframe title='Lecteur vidéo' sandbox='allow-scripts allow-same-origin allow-presentation' "+
            "allow='fullscreen; picture-in-picture' allowfullscreen src=\""+escaped+"\"></iframe>";
    }

    boolean open(VoiranimePage.Reader reader) {
        close();
        if(!reader.embeddable || VideoLinks.safe(reader.link.url).isEmpty())return false;
        try {
            WebView view=new WebView(host);
            web=view;
            view.setBackgroundColor(Color.BLACK);
            WebSettings prefs=view.getSettings();
            prefs.setJavaScriptEnabled(true);
            prefs.setAllowFileAccess(false);
            prefs.setAllowContentAccess(false);
            prefs.setAllowUniversalAccessFromFileURLs(false);
            prefs.setAllowFileAccessFromFileURLs(false);
            prefs.setMediaPlaybackRequiresUserGesture(true);
            prefs.setJavaScriptCanOpenWindowsAutomatically(false);
            prefs.setSupportMultipleWindows(true);
            prefs.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
            prefs.setDomStorageEnabled(true);
            CookieManager.getInstance().setAcceptThirdPartyCookies(view,false);
            view.setWebViewClient(new WebViewClient() {
                @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req) {
                    if(req.isForMainFrame())return true;
                    String scheme=req.getUrl().getScheme();
                    return !"https".equals(scheme) || VideoLinks.safe(req.getUrl().toString()).isEmpty();
                }
                @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest req) {
                    String scheme=String.valueOf(req.getUrl().getScheme()).toLowerCase(Locale.ROOT);
                    if("data".equals(scheme) || "blob".equals(scheme))return null;
                    if(!VideoLinks.safe(req.getUrl().toString()).isEmpty())return null;
                    return new WebResourceResponse("text/plain","utf-8",null);
                }
                @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail) {
                    if(web==v) {
                        close();
                        host.embedFailed();
                    }
                    return true;
                }
                @Override public void onReceivedError(WebView v,WebResourceRequest req,WebResourceError error) {
                    if(web==v && (req.isForMainFrame() || reader.link.url.equals(req.getUrl().toString())))
                        host.embedFailed();
                }
                @Override public void onReceivedHttpError(WebView v,WebResourceRequest req,WebResourceResponse error) {
                    if(web==v && reader.link.url.equals(req.getUrl().toString()))host.embedFailed();
                }
            });
            view.setWebChromeClient(new WebChromeClient(){
                @Override public void onShowCustomView(View content,CustomViewCallback callback) {
                    if(web!=view || video!=null){callback.onCustomViewHidden();return;}
                    video=content;
                    custom=callback;
                    host.page.setVisibility(View.GONE);
                    host.addContentView(video,new ViewGroup.LayoutParams(-1,-1));
                }
                @Override public void onHideCustomView(){exitFullscreen();}
            });
            host.page.addView(view,2);
            resize();
            view.loadDataWithBaseURL(SHELL,document(reader.link.url),"text/html","UTF-8",null);
            return true;
        } catch(RuntimeException e) {
            close();
            return false;
        }
    }

    void resize() {
        if(web==null)return;
        int w=host.getResources().getDisplayMetrics().widthPixels-host.page.getPaddingLeft()-host.page.getPaddingRight();
        int h=Math.min(w*9/16,host.getResources().getDisplayMetrics().heightPixels/2);
        web.setLayoutParams(new android.widget.LinearLayout.LayoutParams(-1,h));
    }

    boolean exitFullscreen() {
        if(video==null)return false;
        if(video.getParent() instanceof ViewGroup)((ViewGroup)video.getParent()).removeView(video);
        video=null;
        host.page.setVisibility(View.VISIBLE);
        WebChromeClient.CustomViewCallback callback=custom;
        custom=null;
        callback.onCustomViewHidden();
        return true;
    }

    void pause(){if(web!=null)web.onPause();}
    void resume(){if(web!=null)web.onResume();}

    void close() {
        exitFullscreen();
        if(web==null)return;
        WebView old=web;
        web=null;
        host.page.removeView(old);
        old.destroy();
    }
}
