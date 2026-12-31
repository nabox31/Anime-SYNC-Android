package fr.animesync.partage;

import android.Manifest;
import android.app.*;
import android.app.job.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.widget.LinearLayout;
import java.util.concurrent.*;
import java.util.function.Consumer;

final class Updates {
    static final int NOTICE=3101,JOB=3102;
    static final String CHANNEL="atelier_updates";
    private static final ExecutorService CHECKS=Executors.newSingleThreadExecutor();
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("updates",Context.MODE_PRIVATE);}
    static String installed(Context c) {
        try{return c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionName;}
        catch(PackageManager.NameNotFoundException e){return "?";}
    }
    static ReleaseInfo cached(Context c) {
        String data=prefs(c).getString("release","");
        try{return data.isEmpty()?null:ReleaseInfo.parse(data);}
        catch(Exception invalid){return null;}
    }
    static boolean automatic(Context c){return prefs(c).getBoolean("auto",false);}
    static boolean permitted(Context c) {
        NotificationManager m=c.getSystemService(NotificationManager.class);
        NotificationChannel channel=m.getNotificationChannel(CHANNEL);
        return (Build.VERSION.SDK_INT<33||c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED)
            &&m.areNotificationsEnabled()&&(channel==null||channel.getImportance()!=NotificationManager.IMPORTANCE_NONE);
    }
    static void schedule(Context c) {
        JobScheduler jobs=c.getSystemService(JobScheduler.class);
        if(!automatic(c)){jobs.cancel(JOB);c.getSystemService(NotificationManager.class).cancel(NOTICE);return;}
        if(jobs.getPendingJob(JOB)==null)try {
            jobs.schedule(new JobInfo.Builder(JOB,new ComponentName(c,UpdateJob.class)).setPersisted(true)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(TimeUnit.HOURS.toMillis(12)).build());
        }catch(IllegalStateException|SecurityException ignored){}
    }
    static void start(Explore screen,Runnable refresh) {
        Context c=screen.getApplicationContext();
        schedule(c);
        ReleaseInfo release=cached(c);
        if(release==null||!release.newer(installed(c)))c.getSystemService(NotificationManager.class).cancel(NOTICE);
        if(!automatic(c))return;
        if(release!=null)notifyUser(c,release);
        check(c,false,ok->{if(ok)refresh.run();});
    }
    static void banner(Explore screen,LinearLayout parent){
        if(!automatic(screen))return;
        ReleaseInfo release=cached(screen);
        boolean available=release!=null && release.newer(installed(screen));
        SharedPreferences p=prefs(screen);
        if(available) {
            screen.button(parent,"Version "+release.version+" disponible · Voir les correctifs",true,
                ()->screen.startActivity(new Intent(screen,UpdateScreen.class)));
        } else if(Build.VERSION.SDK_INT>=33&&!permitted(screen)&&!p.getBoolean("asked",false)) {
            LinearLayout row=screen.line(parent);
            screen.expand(screen.button(row,"Alertes de mise à jour",false,()->{
                p.edit().putBoolean("asked",true).apply();
                screen.startActivity(new Intent(screen,UpdateScreen.class));
            }));
            screen.chip(row,"Plus tard",false,()->{p.edit().putBoolean("asked",true).apply();parent.removeView(row);});
        }
    }
    static final class Check {
        private final UpdateFiles files=new UpdateFiles();
        private volatile boolean stopped;
        void stop(){stopped=true;files.cancel();}
    }
    static Check check(Context context,boolean manual,Consumer<Boolean> finished) {
        Context c=context.getApplicationContext();
        Check task=new Check();
        CHECKS.execute(()->{
            SharedPreferences p=prefs(c);
            long now=System.currentTimeMillis(),age=now-p.getLong("checked",0),attempt=now-p.getLong("attempt",0);
            boolean due=(age<0||age>=TimeUnit.HOURS.toMillis(6))&&(attempt<0||attempt>=TimeUnit.MINUTES.toMillis(15));
            boolean success=true;
            if(!task.stopped&&(manual||(automatic(c)&&due))) {
                p.edit().putLong("attempt",now).apply();
                try {
                    String raw=task.files.metadata();
                    ReleaseInfo release=ReleaseInfo.parse(raw);
                    if(!task.stopped&&(manual||automatic(c))) {
                        p.edit().putString("release",raw).putLong("checked",now).apply();
                        if(!manual)notifyUser(c,release);
                        if(!release.newer(installed(c)))c.getSystemService(NotificationManager.class).cancel(NOTICE);
                    }
                }catch(Exception e){success=false;}
            }
            boolean ok=success;
            new Handler(Looper.getMainLooper()).post(()->{if(!task.stopped)finished.accept(ok);});
        });
        return task;
    }
    static synchronized void notifyUser(Context c,ReleaseInfo r) {
        SharedPreferences p=prefs(c);
        if(!automatic(c)||!p.getBoolean("alerts",true)||!r.newer(installed(c))||
            r.version.equals(p.getString("notified",""))||!permitted(c))return;
        NotificationManager manager=c.getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(CHANNEL,"Mises à jour",NotificationManager.IMPORTANCE_DEFAULT));
        Intent open=new Intent(c,UpdateScreen.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent action=PendingIntent.getActivity(c,NOTICE,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n=new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_play)
            .setContentTitle("Anime-SYNC "+r.version+" disponible").setContentText(r.notes.split("\n",2)[0])
            .setStyle(new Notification.BigTextStyle().bigText(r.notes)).setContentIntent(action).setAutoCancel(true).build();
        if(Build.VERSION.SDK_INT>=33&&c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return;
        try{manager.notify(NOTICE,n);p.edit().putString("notified",r.version).apply();}catch(SecurityException ignored){}
    }
}
