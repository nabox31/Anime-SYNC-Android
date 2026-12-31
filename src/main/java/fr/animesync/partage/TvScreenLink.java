package fr.animesync.partage;

import android.app.AlertDialog;
import android.content.*;
import android.net.*;
import android.provider.Settings;
import android.text.TextUtils;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/** Hands the selected HTTPS stream to a browser on the same Wi-Fi. */
final class TvScreenLink {
    private volatile ServerSocket listener;
    void choose(StudioScreen host,Uri media){
        new AlertDialog.Builder(host).setTitle("Regarder sur la télévision").setItems(
            new String[]{"Navigateur de la Smart TV","Diffuser l’écran Android"},(d,i)->{
                if(i==1){
                    try{host.startActivity(new Intent(Settings.ACTION_CAST_SETTINGS));}
                    catch(ActivityNotFoundException e){host.toast("Diffusion indisponible sur ce téléphone.");}
                }else if(media==null || VideoLinks.safe(media.toString()).isEmpty()){
                    host.toast("Lance d’abord une vidéo en lecture native ou utilise la diffusion d’écran.");
                }else open(host,media.toString());
            }).show();
    }
    private void open(StudioScreen host,String url){
        close();
        ConnectivityManager networks=host.getSystemService(ConnectivityManager.class);
        Network active=networks.getActiveNetwork();
        NetworkCapabilities caps=networks.getNetworkCapabilities(active);
        LinkProperties properties=networks.getLinkProperties(active);
        if(caps==null || !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || properties==null){
            host.toast("Connecte le téléphone et la télé au même Wi-Fi.");return;
        }
        InetAddress local=null;
        for(LinkAddress link:properties.getLinkAddresses())if(link.getAddress() instanceof Inet4Address && link.getAddress().isSiteLocalAddress()){
            local=link.getAddress();break;
        }
        if(local==null){host.toast("Adresse Wi-Fi IPv4 indisponible.");return;}
        try{
            ServerSocket socket=new ServerSocket(0,4,local);
            listener=socket;
            String address="http://"+local.getHostAddress()+":"+socket.getLocalPort();
            String pin=String.format(Locale.ROOT,"%06d",new SecureRandom().nextInt(1000000));
            AlertDialog dialog=new AlertDialog.Builder(host).setTitle("Navigateur de la TV")
                .setMessage("Sur la télé, ouvre "+address+" puis saisis le code "+pin+". Garde cette fenêtre ouverte pendant la connexion (5 min).")
                .setNegativeButton("Fermer",null).create();
            dialog.setOnDismissListener(d->close());dialog.show();
            new Thread(()->{
                try(ServerSocket connection=socket){
                    socket.setSoTimeout(2000);
                    long end=System.nanoTime()+TimeUnit.MINUTES.toNanos(5);
                    int wrong=0;
                    while(System.nanoTime()<end && wrong<8){
                        try(Socket tv=connection.accept()){
                            tv.setSoTimeout(2500);
                            InputStream input=tv.getInputStream();StringBuilder line=new StringBuilder();int ch;
                            while(line.length()<512 && (ch=input.read())!=-1 && ch!='\n')line.append((char)ch);
                            String path=line.toString();
                            boolean paired=path.startsWith("GET /?code="+pin+" HTTP/");
                            if(path.startsWith("GET /?code=") && !paired)wrong++;
                            String body=paired?"<video controls autoplay playsinline style='width:100%;height:90vh' src=\""+TextUtils.htmlEncode(url)+"\"></video>":
                                "<h1>Anime-SYNC</h1><form><label>Code du téléphone <input name=code inputmode=numeric maxlength=6></label> <button>Regarder</button></form>";
                            byte[] bytes=("<!doctype html><meta charset=utf-8><meta name=referrer content=no-referrer><body style='background:#141419;color:white;font:2em sans-serif'>"+body).getBytes(StandardCharsets.UTF_8);
                            OutputStream out=tv.getOutputStream();
                            out.write(("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nCache-Control: no-store\r\nConnection: close\r\nContent-Length: "+bytes.length+"\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                            out.write(bytes);out.flush();
                            if(paired)break;
                        }catch(SocketTimeoutException timeout){/* Recheck expiry. */}
                    }
                }catch(IOException ignored){}
                host.runOnUiThread(()->{if(!host.isDestroyed() && dialog.isShowing())dialog.dismiss();});
            },"tv-pairing").start();
        }catch(IOException e){host.toast("Impossible d’ouvrir la connexion TV.");}
    }
    void close(){ServerSocket s=listener;listener=null;if(s!=null)try{s.close();}catch(IOException ignored){}}
}
