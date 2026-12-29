package fr.animesync.partage;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.widget.*;
import androidx.core.content.FileProvider;
import java.io.File;
import java.text.DateFormat;
import java.util.*;

public class UpdateScreen extends StudioScreen {
    private static final int INSTALL=31,ALERTS=32;
    private ScrollView scroll;
    private LinearLayout body;
    private Updates.Check check;
    private UpdateFiles transfer;
    private File ready;
    private ReleaseInfo downloaded;
    private String message="";
    private boolean foreground;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        toolbar("Mises à jour");
        scroll=new ScrollView(this);
        page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        body=column();
        scroll.addView(body);
    }
    @Override protected void onResume(){super.onResume();foreground=true;if(transfer==null)render();}
    @Override protected void onPause(){foreground=false;super.onPause();}
    @Override protected void onDestroy(){
        if(check!=null)check.stop();
        if(transfer!=null)transfer.cancel();
        super.onDestroy();
    }
    private LinearLayout card(String title) {
        gap(body,10);
        LinearLayout box=column();
        box.setBackground(panel(ui.surface,18));
        box.setPadding(dp(16),dp(13),dp(16),dp(12));
        body.addView(box);
        text(box,title,19,ui.ink);
        return box;
    }
    private void render() {
        body.removeAllViews();
        String version=Updates.installed(this);
        SharedPreferences p=Updates.prefs(this);
        ReleaseInfo release=Updates.cached(this);
        boolean available=release!=null&&release.newer(version);
        text(body,"Anime-SYNC Atelier  ·  "+version,14,ui.accent);
        if(!message.isEmpty())text(body,message,15,ui.ink);
        LinearLayout status=card(available?"Version "+release.version+" disponible":
            release==null?"Version installée · "+version:"Ton appli est à jour");
        if(available) {
            text(status,"Nouveautés et correctifs",15,ui.accent);
            text(status,release.notes,15,ui.ink);
            boolean valid=ready!=null&&ready.isFile()&&downloaded!=null&&downloaded.digest.equals(release.digest);
            text(status,String.format(Locale.FRANCE,"%.1f Mo  ·  Installation à confirmer dans Android",release.size/1000000.0),13,ui.muted);
            if(check==null) {
                if(valid)button(status,"Installer la mise à jour",true,this::install);
                else button(status,"Télécharger et installer",true,()->download(release));
            }
        }
        long checked=p.getLong("checked",0);
        if(checked>0)text(status,"Dernière vérification le "+DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT,Locale.FRANCE).format(new Date(checked)),13,ui.muted);
        Button verify=button(status,check==null?"Vérifier maintenant":"Vérification en cours…",!available,this::verify);
        verify.setEnabled(check==null);
        LinearLayout options=card("Alertes de version");
        Switch automatic=new Switch(this);
        automatic.setText("Vérification automatique");
        automatic.setTextColor(ui.ink);
        automatic.setMinHeight(dp(48));
        automatic.setChecked(Updates.automatic(this));
        options.addView(automatic);
        automatic.setOnCheckedChangeListener((b,on)->{
            p.edit().putBoolean("auto",on).apply();
            Updates.schedule(this);
            if(on&&check==null)verify();else render();
        });
        if(automatic.isChecked()) {
            text(options,"L’appli vérifie les versions à l’ouverture et environ deux fois par jour. Tu choisis quand télécharger l’APK.",14,ui.muted);
            boolean enabled=p.getBoolean("alerts",true)&&Updates.permitted(this);
            text(options,enabled?"Notifications activées":"Notifications désactivées",15,ui.ink);
            button(options,enabled?"Désactiver les notifications":"Activer les notifications",!enabled,()->{
                p.edit().putBoolean("asked",true).putBoolean("alerts",!enabled).apply();
                if(enabled){getSystemService(NotificationManager.class).cancel(Updates.NOTICE);render();}
                else enableAlerts();
            });
        }
        if(release!=null&&version.equals(release.version))text(card("Dans cette version"),release.notes,15,ui.muted);
        gap(body,20);
    }
    private void enableAlerts() {
        if(Updates.permitted(this)) {
            ReleaseInfo r=Updates.cached(this);
            if(r!=null)Updates.notifyUser(this,r);
            render();return;
        }
        SharedPreferences p=Updates.prefs(this);
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED&&
                (!p.getBoolean("requested",false)||shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))) {
            p.edit().putBoolean("requested",true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},ALERTS);
        } else try {
            startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()));
        }catch(ActivityNotFoundException e){toast("Ouvre les notifications de l’appli dans les paramètres Android.");}
    }
    @Override public void onRequestPermissionsResult(int code,String[] names,int[] results) {
        super.onRequestPermissionsResult(code,names,results);
        if(code==ALERTS)render();
    }
    private void verify() {
        if(check!=null||transfer!=null)return;
        message="";
        check=Updates.check(this,true,ok->{
            if(isDestroyed()||isFinishing())return;
            check=null;
            message=ok?"Vérification terminée.":"Vérification impossible. Vérifie ta connexion et réessaie. Les informations affichées peuvent dater.";
            render();
        });
        render();
    }
    private void download(ReleaseInfo release) {
        if(transfer!=null||check!=null)return;
        ready=null;message="";
        body.removeAllViews();scroll.scrollTo(0,0);
        LinearLayout box=card("Anime-SYNC "+release.version);
        TextView label=text(box,"Connexion…",16,ui.ink);
        ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        box.addView(bar,-1,dp(22));
        UpdateFiles task=new UpdateFiles();
        transfer=task;
        button(box,"Annuler",false,()->{task.cancel();transfer=null;message="Téléchargement annulé.";render();});
        new Thread(()->{
            try {
                File file=task.fetch(getApplicationContext(),release,n->runOnUiThread(()->{
                    if(task!=transfer||isDestroyed())return;
                    bar.setProgress(n);
                    label.setText(n==100?"Vérification de l’APK…":"Téléchargement · "+n+" %");
                }));
                runOnUiThread(()->{
                    if(task!=transfer||isFinishing()||isDestroyed()){file.delete();return;}
                    ready=file;downloaded=release;transfer=null;
                    render();if(foreground)install();
                });
            }catch(Exception e){
                runOnUiThread(()->{
                    if(task!=transfer||isDestroyed())return;
                    transfer=null;
                    message=e instanceof SecurityException?"Fichier non conforme. Installation bloquée.":
                        "Téléchargement interrompu. Vérifie ta connexion et l’espace disponible puis réessaie.";
                    render();
                });
            }
        },"atelier-apk").start();
    }
    private void install() {
        if(ready==null||!ready.isFile()){message="Fichier expiré. Relance le téléchargement.";render();return;}
        if(!getPackageManager().canRequestPackageInstalls()){
            new AlertDialog.Builder(this).setTitle("Autoriser Anime-SYNC Atelier")
                .setMessage("Dans les réglages Android, active « Autoriser cette source », puis reviens ici pour confirmer la mise à jour.")
                .setNegativeButton("Plus tard",null).setPositiveButton("Ouvrir les réglages",(d,i)->{
                    try{startActivityForResult(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())),INSTALL);}
                    catch(ActivityNotFoundException|SecurityException e){toast("Installation non autorisée sur cet appareil.");}
                }).show();
            return;
        }
        try {
            Uri file=FileProvider.getUriForFile(this,getPackageName()+".updates",ready);
            startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(file,"application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
        }catch(ActivityNotFoundException|SecurityException e){toast("Installateur Android indisponible.");}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==INSTALL&&getPackageManager().canRequestPackageInstalls())install();
    }
}
