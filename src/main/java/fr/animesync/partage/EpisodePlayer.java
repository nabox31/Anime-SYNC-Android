package fr.animesync.partage;

import android.content.SharedPreferences;
import android.net.Uri;
import android.view.View;
import androidx.media3.common.*;
import androidx.media3.datasource.*;
import androidx.media3.datasource.okhttp.OkHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.PlayerView;
import java.util.Locale;

/** Positions are shared by alternative encodings of one episode. No URLs are persisted. */
final class EpisodePlayer {
    private final PlaybackScreen host;
    private final SharedPreferences positions;
    final PlayerView view;
    private ExoPlayer current;
    private String key="";
    private long position;
    private boolean ready,ended;

    EpisodePlayer(PlaybackScreen host) {
        this.host=host;
        positions=host.getSharedPreferences("playback",0);
        view=new PlayerView(host);
        view.setVisibility(View.GONE);
        view.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING);
        view.setFullscreenButtonClickListener(host::full);
        view.setShowNextButton(false);
        view.setShowPreviousButton(false);
    }

    void select(String key) {
        stop();
        this.key=key;
        position=key.isEmpty()?0:positions.getLong(key,0);
    }

    String time() {
        return position<1000?"":String.format(Locale.FRANCE,"%d:%02d",position/60000,position/1000%60);
    }

    void play(Uri uri,String kind) {
        stop();
        boolean local="content".equals(uri.getScheme());
        if(!local && VideoLinks.safe(uri.toString()).isEmpty())return;
        DataSource.Factory factory=local?()->new ContentDataSource(host):
            new OkHttpDataSource.Factory(SourceReader.HTTP).setUserAgent("Anime-SYNC-Atelier/2.2 (Android)");
        ExoPlayer player=new ExoPlayer.Builder(host,new DefaultRenderersFactory(host).setEnableDecoderFallback(true))
            .setMediaSourceFactory(new DefaultMediaSourceFactory(factory))
            .setAudioAttributes(AudioAttributes.DEFAULT,true)
            .setHandleAudioBecomingNoisy(true).build();
        current=player;
        view.setVisibility(View.VISIBLE);
        view.setPlayer(player);
        ready=false;
        ended=false;
        player.addListener(new Player.Listener(){
            @Override public void onIsPlayingChanged(boolean playing) {
                if(current!=player)return;
                view.setKeepScreenOn(playing);
                if(!playing)remember();
            }
            @Override public void onPlaybackStateChanged(int state) {
                if(current!=player)return;
                if(state==Player.STATE_READY) {
                    ready=true;
                    ended=false;
                    host.playbackStatus("Lecture · "+kind);
                } else if(state==Player.STATE_ENDED) {
                    ended=true;
                    clear();
                    host.full(false);
                    host.playbackStatus("Fin de la vidéo. Tu peux valider l’épisode.");
                }
            }
            @Override public void onPlayerError(PlaybackException error) {
                if(current!=player)return;
                remember();
                host.full(false);
                host.playbackStatus("Lecture impossible. Essaie une autre source ou ouvre le site.");
            }
        });
        MediaItem.Builder item=new MediaItem.Builder().setUri(uri);
        if("HLS".equals(kind))item.setMimeType(MimeTypes.APPLICATION_M3U8);
        if("DASH".equals(kind))item.setMimeType(MimeTypes.APPLICATION_MPD);
        player.setMediaItem(item.build(),position);
        player.prepare();
        player.play();
    }

    void clear() {
        position=0;
        if(!key.isEmpty())positions.edit().remove(key).apply();
    }

    void restart() {
        clear();
        if(current!=null)current.seekTo(0);
    }

    private void remember() {
        if(current==null || !ready || ended || current.isCurrentMediaItemLive())return;
        position=Math.max(0,current.getCurrentPosition());
        if(!key.isEmpty())positions.edit().putLong(key,position).apply();
    }

    void pause() {
        if(current!=null)current.pause();
        remember();
    }

    void stop() {
        if(current==null)return;
        remember();
        ExoPlayer player=current;
        current=null;
        view.setPlayer(null);
        player.release();
        view.setKeepScreenOn(false);
        view.setVisibility(View.GONE);
    }
}
