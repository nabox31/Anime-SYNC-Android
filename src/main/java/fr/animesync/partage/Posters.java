package fr.animesync.partage;

import android.graphics.*;
import android.os.*;
import android.util.LruCache;
import android.widget.ImageView;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

final class Posters {
    private final ExecutorService pool=Executors.newFixedThreadPool(3);
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final Map<String,List<WeakReference<ImageView>>> waiting=new HashMap<>();
    private final LruCache<String,Bitmap> images=new LruCache<String,Bitmap>(4*1024*1024){
        protected int sizeOf(String key,Bitmap image){return image.getByteCount();}
    };
    void load(String url,ImageView view){
        if(!url.startsWith("https://cdn.myanimelist.net/") && !url.startsWith("https://s4.anilist.co/") && !url.startsWith("https://s.anilist.co/"))return;
        Bitmap cached=images.get(url);
        if(cached!=null){view.setImageBitmap(cached);return;}
        List<WeakReference<ImageView>> views=waiting.get(url);
        if(views!=null){views.add(new WeakReference<>(view));return;}
        views=new ArrayList<>();views.add(new WeakReference<>(view));waiting.put(url,views);
        pool.execute(()->{
            Bitmap bitmap=null;HttpURLConnection connection=null;
            try{
                connection=(HttpURLConnection)new URL(url).openConnection();
                connection.setInstanceFollowRedirects(false);connection.setConnectTimeout(5000);connection.setReadTimeout(5000);
                if(connection.getResponseCode()==200)try(InputStream input=connection.getInputStream()){
                    BitmapFactory.Options options=new BitmapFactory.Options();options.inSampleSize=2;
                    bitmap=BitmapFactory.decodeStream(input,null,options);
                }
            }catch(java.io.IOException ignored){}finally{if(connection!=null)connection.disconnect();}
            Bitmap result=bitmap;
            ui.post(()->{
                List<WeakReference<ImageView>> targets=waiting.remove(url);
                if(targets==null||result==null)return;
                images.put(url,result);
                for(WeakReference<ImageView> target:targets){ImageView image=target.get();if(image!=null)image.setImageBitmap(result);}
            });
        });
    }
    void close(){waiting.clear();pool.shutdownNow();images.evictAll();}
}
