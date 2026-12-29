package fr.animesync.partage;

import android.net.LocalServerSocket;
import android.net.LocalSocket;
import org.json.JSONObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Only an authorized adb shell on this device can read the opt-in activity. */
final class WatchPresence {
    private LocalServerSocket socket;
    void start(String title,String episode){
        stop();
        try {
            LocalServerSocket server=new LocalServerSocket("animesync_beta_presence");
            socket=server;
            byte[] data=new JSONObject().put("title",title).put("episode",episode).toString().getBytes(StandardCharsets.UTF_8);
            new Thread(()->{
                try {
                    while(true)try(LocalSocket peer=server.accept()){
                        if(peer.getPeerCredentials().getUid()==2000)peer.getOutputStream().write(data);
                    }
                }catch(IOException closed){/* Paused or stopped. */}
            },"watch-presence").start();
        }catch(Exception unavailable){stop();}
    }
    void stop(){
        if(socket==null)return;
        try{socket.close();}catch(IOException ignored){}
        socket=null;
    }
}
