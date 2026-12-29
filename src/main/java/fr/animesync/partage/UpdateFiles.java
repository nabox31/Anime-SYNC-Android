package fr.animesync.partage;

import android.content.Context;
import android.content.pm.*;
import android.os.Build;
import okhttp3.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.IntConsumer;

final class UpdateFiles {
    private static final OkHttpClient HTTP=new OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .connectTimeout(12,TimeUnit.SECONDS).readTimeout(20,TimeUnit.SECONDS).callTimeout(5,TimeUnit.MINUTES).build();
    private volatile Call running;
    private volatile boolean cancelled;
    void cancel() {
        cancelled=true;
        Call call=running;
        if(call!=null)call.cancel();
    }
    private Response get(String url)throws IOException {
        Call call=HTTP.newCall(new Request.Builder().url(url).header("User-Agent","Anime-SYNC-Atelier").build());
        if(url.equals(ReleaseInfo.FEED))call.timeout().timeout(25,TimeUnit.SECONDS);
        running=call;
        if(cancelled)throw new InterruptedIOException();
        return call.execute();
    }
    String metadata()throws IOException {
        try(Response r=get(ReleaseInfo.FEED)) {
            if(r.code()!=200||r.body()==null)throw new IOException();
            try(InputStream in=r.body().byteStream();ByteArrayOutputStream data=new ByteArrayOutputStream()){
                byte[] buf=new byte[8192];
                for(int n;(n=in.read(buf))!=-1;) {
                    if(data.size()+n>256*1024)throw new IOException();
                    data.write(buf,0,n);
                }
                return data.toString(StandardCharsets.UTF_8.name());
            }
        }
    }
    private Response open(ReleaseInfo release)throws IOException {
        String url=release.url;
        for(int i=0;i<4;i++) {
            Response r=get(url);
            if(r.code()==200&&r.body()!=null)return r;
            String location=r.header("Location","");
            boolean redirect=r.isRedirect();
            r.close();
            if(!redirect||!ReleaseInfo.cdn(location))throw new IOException();
            url=location;
        }
        throw new IOException();
    }
    File fetch(Context c,ReleaseInfo release,IntConsumer progress)throws Exception {
        File dir=new File(c.getCacheDir(),"updates");
        if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException();
        File[] old=dir.listFiles();
        if(old!=null)for(File f:old)if(f.lastModified()<System.currentTimeMillis()-86400000L)f.delete();
        File file=File.createTempFile("atelier-",".apk",dir);
        boolean valid=false;
        try {
            MessageDigest hash=MessageDigest.getInstance("SHA-256");
            try(Response r=open(release);InputStream in=r.body().byteStream();OutputStream out=new FileOutputStream(file)) {
                byte[] buf=new byte[32768];
                long total=0;int percent=-1;
                for(int n;(n=in.read(buf))!=-1;){
                    total+=n;
                    if(cancelled)throw new InterruptedIOException();
                    if(total>release.size)throw new SecurityException();
                    out.write(buf,0,n);
                    hash.update(buf,0,n);
                    int next=(int)(total*100/release.size);
                    if(next!=percent)progress.accept(percent=next);
                }
                StringBuilder hex=new StringBuilder();
                for(byte b:hash.digest())hex.append(Integer.toHexString((b&255)|256).substring(1));
                if(total!=release.size||!release.digest.contentEquals(hex))throw new SecurityException();
            }
            verify(c,file,release.version);
            if(cancelled)throw new InterruptedIOException();
            valid=true;
            return file;
        }finally{if(!valid)file.delete();}
    }
    @SuppressWarnings("deprecation")
    static void verify(Context c,File file,String version)throws PackageManager.NameNotFoundException {
        PackageManager pm=c.getPackageManager();
        int flags=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
        PackageInfo here=pm.getPackageInfo(c.getPackageName(),flags),next=pm.getPackageArchiveInfo(file.getPath(),flags);
        if(next==null||!here.packageName.equals(next.packageName)||!version.equals(next.versionName)
            ||next.applicationInfo==null||next.applicationInfo.minSdkVersion>Build.VERSION.SDK_INT)throw new SecurityException();
        Signature[] a,b;
        if(Build.VERSION.SDK_INT>=28) {
            if(next.getLongVersionCode()<=here.getLongVersionCode()||next.signingInfo==null||here.signingInfo==null)throw new SecurityException();
            a=here.signingInfo.getApkContentsSigners();b=next.signingInfo.getApkContentsSigners();
        } else {
            if(next.versionCode<=here.versionCode)throw new SecurityException();
            a=here.signatures;b=next.signatures;
        }
        if(a==null||a.length==0||b==null||!new HashSet<>(Arrays.asList(a)).equals(new HashSet<>(Arrays.asList(b))))throw new SecurityException();
    }
}
