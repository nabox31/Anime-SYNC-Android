package fr.animesync.partage;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import android.widget.*;
import java.util.UUID;

public class OfflineScreen extends StudioScreen {
    private LinearLayout items;
    private final Handler timer=new Handler(Looper.getMainLooper());
    private static SharedPreferences index(Context c){return c.getSharedPreferences("offline-v1",MODE_PRIVATE);}
    static void enqueue(StudioScreen host,Uri uri,String kind,String title,int season,int episode){
        if(!"https".equals(uri.getScheme()) || !("MP4".equals(kind)||"WebM".equals(kind)))return;
        try {
            String label=title+" · S"+season+" · Épisode "+episode;
            String file=UUID.randomUUID()+("MP4".equals(kind)?".mp4":".webm");
            DownloadManager.Request request=new DownloadManager.Request(uri)
                .setTitle(label).setMimeType("MP4".equals(kind)?"video/mp4":"video/webm")
                .addRequestHeader("User-Agent",SourceReader.AGENT)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalFilesDir(host,Environment.DIRECTORY_MOVIES,file);
            long id=host.getSystemService(DownloadManager.class).enqueue(request);
            index(host).edit().putString(Long.toString(id),label).putString("name/"+id,title)
                .putInt("season/"+id,season).putInt("episode/"+id,episode).apply();
            host.toast("Téléchargement ajouté à Hors ligne.");
        }catch(RuntimeException e){host.toast("Téléchargement indisponible. Vérifie le stockage.");}
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);toolbar("Hors ligne");
        ScrollView scroll=new ScrollView(this);page.addView(scroll);items=column();scroll.addView(items);
    }
    @Override protected void onResume(){super.onResume();refresh();}
    @Override protected void onPause(){timer.removeCallbacksAndMessages(null);super.onPause();}
    private void refresh(){
        timer.removeCallbacksAndMessages(null);items.removeAllViews();
        DownloadManager manager=getSystemService(DownloadManager.class);
        boolean pending=false;
        try(Cursor c=manager.query(new DownloadManager.Query())){
            while(c!=null && c.moveToNext()){
                long id=c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_ID));
                String key=Long.toString(id),label=index(this).getString(key,null);
                if(label==null)continue;
                section(items,label);
                int status=c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                LinearLayout actions=line(items);
                if(status==DownloadManager.STATUS_SUCCESSFUL){
                    Uri local=manager.getUriForDownloadedFile(id);
                    if(local!=null)button(actions,"Lire",true,()->startActivity(new Intent(this,PlaybackScreen.class)
                        .setData(local).putExtra("title",index(this).getString("name/"+id,label))
                        .putExtra("season",index(this).getInt("season/"+id,1)).putExtra("number",index(this).getInt("episode/"+id,1))));
                }else if(status==DownloadManager.STATUS_FAILED)text(actions,"Échec",14,ui.muted);
                else {
                    long bytes=c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
                    text(actions,status==DownloadManager.STATUS_PAUSED?"En pause":(bytes/1048576)+" Mo reçus",14,ui.muted);
                    pending=true;
                }
                chip(actions,"Retirer",false,()->new AlertDialog.Builder(this).setMessage("Retirer « "+label+" » du téléphone ?")
                    .setNegativeButton("Garder",null).setPositiveButton("Retirer",(d,w)->{
                        manager.remove(id);index(this).edit().remove(key).remove("name/"+id).remove("season/"+id).remove("episode/"+id).apply();refresh();
                    }).show());
            }
        }catch(RuntimeException e){text(items,"Le gestionnaire de téléchargements est indisponible.",15,ui.muted);}
        if(items.getChildCount()==0)text(items,"Pendant la lecture d’un MP4 ou WebM, touche Télécharger pour le retrouver ici.",16,ui.muted);
        if(pending)timer.postDelayed(this::refresh,3000);
    }
}
