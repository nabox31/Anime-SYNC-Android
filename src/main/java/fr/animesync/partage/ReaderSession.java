package fr.animesync.partage;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.io.IOException;
import java.util.*;
import okhttp3.*;
import fr.animesync.partage.VideoLinks.Link;
import fr.animesync.partage.VoiranimePage.Reader;

/** All transitions happen on the UI thread, except for the one outstanding document read. */
final class ReaderSession {
    private static final long FIRST_FRAME_MS=15000, DECODER_GRACE_MS=12000, SEARCH_MS=45000;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final PlaybackScreen host;
    private final ReaderPlan plan;
    final VoiranimePage menu;
    private final Map<Integer,String> labels=new HashMap<>();
    private final Runnable timeout=this::checkFrame;
    private long deadline;
    private Call pending;
    private Reader current;
    private Link media;
    private boolean closed,rendered,extended;

    ReaderSession(PlaybackScreen host,VoiranimePage menu,Reader selected,String lastGood) {
        this.host=host;
        this.menu=menu;
        plan=new ReaderPlan(menu,selected,lastGood,host.order,SystemClock.elapsedRealtime());
        deadline=SystemClock.elapsedRealtime()+SEARCH_MS;
    }

    boolean automatic(){return plan.automatic;}
    boolean hasNext(){return plan.hasNext();}
    boolean rendered(){return rendered;}
    Reader current(){return current;}
    String label(Reader reader){return labels.get(reader.index);}

    private void resetAttempt() {
        ui.removeCallbacks(timeout);
        if(pending!=null)pending.cancel();
        pending=null;
        if(media!=null)host.stopNative();
        media=null;
        rendered=extended=false;
    }

    void cancel() {
        closed=true;
        ui.removeCallbacks(timeout);
        if(pending!=null)pending.cancel();
        pending=null;
    }

    void skip() {
        if(closed)return;
        if(current!=null)labels.put(current.index,"Ignoré");
        deadline=SystemClock.elapsedRealtime()+SEARCH_MS;
        next();
    }

    void next() {
        if(closed)return;
        resetAttempt();
        current=SystemClock.elapsedRealtime()<deadline?plan.next():null;
        if(current==null) {
            finish();
            return;
        }
        labels.put(current.index,"Recherche…");
        host.readerStatus("Recherche "+plan.number()+"/"+plan.size()+"  ·  "+current.link.host());
        if(current.link.playable()) {
            resolved(Collections.singletonList(current.link));
            return;
        }
        try {
            pending=SourceReader.reader(host.http,current.link.url);
            long remaining=Math.max(1,deadline-SystemClock.elapsedRealtime());
            pending.timeout().timeout(Math.min(8000,remaining),java.util.concurrent.TimeUnit.MILLISECONDS);
            pending.enqueue(new Callback(){
                @Override public void onFailure(Call call,IOException error) {complete(call,Collections.emptyList());}
                @Override public void onResponse(Call call,Response response) {
                    try(Response r=response) {
                        complete(call,SourceReader.media(r,menu.current.episode.number));
                    } catch(IOException | RuntimeException e) {complete(call,Collections.emptyList());}
                }
            });
        } catch(IOException | IllegalArgumentException e) {resolved(Collections.emptyList());}
    }

    private void complete(Call call,List<Link> links) {
        ui.post(()->{
            if(closed || call!=pending)return;
            pending=null;
            resolved(links);
        });
    }

    private void resolved(List<Link> links) {
        plan.offer(links);
        tryMedia(false);
    }

    private void tryMedia(boolean failed) {
        resetAttempt();
        long left=deadline-SystemClock.elapsedRealtime();
        Link candidate=left>0?plan.take():null;
        if(candidate==null) {
            if(failed)host.order.failed(current.link.host(),SystemClock.elapsedRealtime());
            labels.put(current.index,failed?"Échec":"Sans lien direct");
            if(plan.hasNext() && left>0)next();else finish();
            return;
        }
        media=candidate;
        labels.put(current.index,"Ouverture · "+media.kind);
        host.readerStatus("Ouverture "+media.kind+"  ·  "+current.link.host());
        ui.postDelayed(timeout,Math.min(left,FIRST_FRAME_MS));
        host.startNative(candidate);
    }

    // Slow Android decoders may start after the initial network timeout.
    // Wait once if the player already has track, buffer or duration information.
    // I/O errors still fail over immediately and the search budget never grows.
    private void checkFrame() {
        if(closed || rendered || media==null)return;
        long remaining=deadline-SystemClock.elapsedRealtime();
        if(!extended && remaining>0 && host.hasMediaData()) {
            extended=true;
            host.playbackStatus("Démarrage de la vidéo…");
            ui.postDelayed(timeout,Math.min(remaining,DECODER_GRACE_MS));
        } else failed();
    }

    void firstFrame() {
        if(closed || rendered || media==null)return;
        rendered=true;
        host.order.succeeded(current.link.host());
        ui.removeCallbacks(timeout);
        labels.put(current.index,"En lecture · "+media.kind);
        host.readerPlaying(current,media.kind);
    }

    void failed() {
        if(closed || media==null)return;
        if(rendered)deadline=SystemClock.elapsedRealtime()+SEARCH_MS;
        tryMedia(true);
    }

    private void finish() {
        cancel();
        host.noReader(menu,labels);
    }
}
