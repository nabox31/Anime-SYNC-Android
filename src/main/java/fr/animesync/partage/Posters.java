package fr.animesync.partage;

import android.graphics.*;
import android.os.*;
import android.util.LruCache;
import android.widget.ImageView;
import java.io.*;
import java.lang.ref.WeakReference;
import java.net.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.*;

final class Posters {
    private static final long DISK_LIMIT=48*1024*1024;
    // A cached cover must not wait behind network requests for the previous page.
    private static final ExecutorService disk=Executors.newSingleThreadExecutor();
    private static final ExecutorService pool=Executors.newFixedThreadPool(3);
    private static final Handler ui=new Handler(Looper.getMainLooper());
    private static final LruCache<String,Bitmap> images=new LruCache<String,Bitmap>(12*1024*1024) {
        protected int sizeOf(String key,Bitmap image) { return image.getByteCount(); }
    };
    private final Map<String,List<WeakReference<ImageView>>> waiting=new HashMap<>();
    private volatile boolean closed;
    private volatile int generation;

    void load(String url,ImageView view) {
        if (closed || !(url.startsWith("https://cdn.myanimelist.net/") || url.startsWith("https://s4.anilist.co/")
                || url.startsWith("https://cdn.jsdelivr.net/gh/Anime-Sama/IMG@img/contenu/thumb/")
                || url.startsWith("https://s.anilist.co/") || VoirCatalogue.coverAllowed(url))) return;
        view.setTag(url);
        Bitmap cached=images.get(url);
        if (cached!=null) { view.setImageBitmap(cached); return; }
        List<WeakReference<ImageView>> views=waiting.get(url);
        if (views!=null) { views.add(new WeakReference<>(view)); return; }
        views=new ArrayList<>();
        views.add(new WeakReference<>(view));
        waiting.put(url,views);
        File folder=new File(view.getContext().getCacheDir(),"posters");
        int token=generation;
        disk.execute(()->{
            if(closed || token!=generation)return;
            File file;
            try {
                byte[] digest=MessageDigest.getInstance("SHA-256").digest(url.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                file=new File(folder,android.util.Base64.encodeToString(digest,android.util.Base64.URL_SAFE
                    | android.util.Base64.NO_WRAP | android.util.Base64.NO_PADDING)+".art");
            } catch(NoSuchAlgorithmException e){deliver(url,null,token);return;}
            if(file.isFile()) {
                Bitmap saved=decode(file);
                if(saved!=null) {
                    file.setLastModified(System.currentTimeMillis());
                    deliver(url,saved,token);
                    return;
                }
            }
            pool.execute(()->{
                if(!closed && token==generation)deliver(url,fetch(folder,file,url,token),token);
            });
        });
    }

    private void deliver(String url,Bitmap result,int token) {
        ui.post(()->{
            if(closed || token!=generation)return;
            List<WeakReference<ImageView>> targets=waiting.remove(url);
            if(targets==null || result==null)return;
            images.put(url,result);
            for(WeakReference<ImageView> target:targets) {
                ImageView image=target.get();
                if(image!=null && url.equals(image.getTag()))image.setImageBitmap(result);
            }
        });
    }

    private Bitmap fetch(File folder,File file,String url,int token) {
        HttpURLConnection connection=null;
        File tmp=null;
        try {
            folder.mkdirs();
            connection=(HttpURLConnection)new URL(url).openConnection();
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(7000);
            if (connection.getResponseCode()!=200) return null;
            tmp=File.createTempFile("img",".tmp",folder);
            try (InputStream input=connection.getInputStream();FileOutputStream stream=new FileOutputStream(tmp)) {
                byte[] buffer=new byte[16384];
                int n;
                while ((n=input.read(buffer))!=-1) {
                    if (closed || token!=generation || tmp.length()+n>5_000_000) return null;
                    stream.write(buffer,0,n);
                }
            }
            Bitmap image=decode(tmp);
            if (image!=null && tmp.renameTo(file)) prune(folder);
            return image;
        } catch (IOException ignored) {
            return null;
        } finally {
            if (tmp!=null) tmp.delete();
            if (connection!=null) connection.disconnect();
        }
    }

    private static Bitmap decode(File file) {
        BitmapFactory.Options options=new BitmapFactory.Options();
        options.inJustDecodeBounds=true;
        BitmapFactory.decodeFile(file.getPath(),options);
        if (options.outWidth<=0 || options.outHeight<=0) return null;
        options.inJustDecodeBounds=false;
        options.inSampleSize=1;
        while (Math.max(options.outWidth,options.outHeight)/options.inSampleSize>1300) options.inSampleSize*=2;
        return BitmapFactory.decodeFile(file.getPath(),options);
    }

    private static synchronized void prune(File folder) {
        File[] files=folder.listFiles((dir,name)->name.endsWith(".art"));
        if (files==null) return;
        long used=0;
        for (File file:files) used+=file.length();
        if (used<=DISK_LIMIT) return;
        Arrays.sort(files,Comparator.comparingLong(File::lastModified));
        for (File file:files) {
            long length=file.length();
            if (file.delete()) used-=length;
            if (used<=DISK_LIMIT*3/4) break;
        }
    }

    void reset() { generation++; waiting.clear(); }
    void close() { closed=true; reset(); }
}
