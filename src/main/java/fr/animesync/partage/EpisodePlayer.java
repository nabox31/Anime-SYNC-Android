package fr.animesync.partage;

import android.content.SharedPreferences;
import android.net.Uri;
import android.view.View;
import androidx.media3.common.*;
import androidx.media3.datasource.*;
import androidx.media3.datasource.okhttp.OkHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy;
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.PlayerView;


/** Positions are shared by alternative encodings of one episode. No URLs are persisted. */
@androidx.annotation.OptIn(markerClass=androidx.media3.common.util.UnstableApi.class)
final class EpisodePlayer {
    private final PlaybackScreen host;
    private final SharedPreferences positions;
    final PlayerView view;
    private ExoPlayer current;
    private final DiscordActivity activity=new DiscordActivity();
    final WatchPresence presence=new WatchPresence();
    private String key="";
    private long position;
    private boolean ready,ended,rendered;
    private final ViewedTime viewed=new ViewedTime();
    private VoiranimePage.Route page;
    private final Runnable checkpoint=new Runnable() {
        @Override public void run() {
            if(current!=null && current.isPlaying()) {
                remember();
                view.postDelayed(this,10000);
            }
        }
    };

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
        viewed.reset();
        this.key=key;
        position=key.isEmpty()?0:positions.getLong(key,0);
    }

    String time() {
        return position<1000?"":PlayHistory.time(position);
    }

    // Repeating the same expired or forbidden request cannot refresh an episode link.
    private static final DefaultLoadErrorHandlingPolicy RETRY=new DefaultLoadErrorHandlingPolicy() {
        @Override public long getRetryDelayMsFor(LoadErrorInfo error) {
            if(error.exception instanceof HttpDataSource.InvalidResponseCodeException) {
                int status=((HttpDataSource.InvalidResponseCodeException)error.exception).responseCode;
                if(status>=400 && status<500 && status!=408)return C.TIME_UNSET;
            }
            return super.getRetryDelayMsFor(error);
        }
    };

    boolean hasMediaData() {
        return current!=null && !rendered && (current.getCurrentTracks().isTypeSelected(C.TRACK_TYPE_VIDEO)
            || current.getBufferedPosition()>current.getCurrentPosition() || current.getDuration()>0);
    }

    void configureQuality() {
        if(current==null)return;
        int height=host.settings.getInt("videoHeight",0);
        current.setTrackSelectionParameters(current.getTrackSelectionParameters().buildUpon()
            .setPreferredAudioLanguage("vf".equals(host.settings.getString(VoirScreen.LANGUAGE,"vostfr"))?"fr":"ja")
            .setPreferredTextLanguage("fr")
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT,"vf".equals(host.settings.getString(VoirScreen.LANGUAGE,"vostfr")))
            .setMaxVideoSize(Integer.MAX_VALUE,height>0?height:Integer.MAX_VALUE).build());
    }

    void skip(int seconds) {
        if(current==null || !current.isCurrentMediaItemSeekable()) {
            host.toast("Cette vidéo ne permet pas encore le déplacement.");
            return;
        }
        long target=current.getCurrentPosition()+seconds*1000L;
        long duration=current.getDuration();
        current.seekTo(Math.max(0,duration>0?Math.min(duration-500,target):target));
    }

    void play(Uri uri,String kind,VoiranimePage.Route source) {
        stop();
        boolean local="content".equals(uri.getScheme());
        if(!local && VideoLinks.safe(uri.toString()).isEmpty())return;
        DataSource.Factory factory=local?()->new ContentDataSource(host):
            new OkHttpDataSource.Factory(host.http).setUserAgent(SourceReader.AGENT);
        ExoPlayer player=new ExoPlayer.Builder(host,new DefaultRenderersFactory(host).setEnableDecoderFallback(true))
            .setMediaSourceFactory(new DefaultMediaSourceFactory(factory).setLoadErrorHandlingPolicy(RETRY))
            .setAudioAttributes(AudioAttributes.DEFAULT,true)
            .setHandleAudioBecomingNoisy(true).build();
        current=player;
        page=source;
        rendered=false;
        configureQuality();
        view.setVisibility(View.VISIBLE);
        view.setPlayer(player);
        ready=false;
        ended=false;
        player.addListener(new Player.Listener(){
            @Override public void onRenderedFirstFrame() {
                if(current==player){
                    rendered=true;
                    if(player.isPlaying())viewed.start(player.getCurrentPosition());
                    host.firstFrame();
                }
            }
            @Override public void onPositionDiscontinuity(Player.PositionInfo before,Player.PositionInfo after,int reason) {
                if(current!=player)return;
                viewed.stop(before.positionMs);
                if(player.isPlaying() && rendered)viewed.start(after.positionMs);
            }
            @Override public void onIsPlayingChanged(boolean playing) {
                if(current!=player)return;
                if(playing) {
                    host.playingAgain();
                    if(rendered)viewed.start(player.getCurrentPosition());
                } else viewed.stop(player.getCurrentPosition());
                if(playing && !host.settings.getBoolean("privatePlayback",false))activity.play(host,host.presenceTitle(),host.presenceEpisode());
                else if(!player.getPlayWhenReady() || player.getPlaybackState()!=Player.STATE_BUFFERING)activity.stop();
                if(playing && host.settings.getBoolean("discordPresence",false) && !host.settings.getBoolean("privatePlayback",false))
                    presence.start(host.presenceTitle(),host.presenceEpisode());
                else presence.stop();
                view.setKeepScreenOn(playing);
                view.removeCallbacks(checkpoint);
                if(playing)view.postDelayed(checkpoint,10000);
                else remember();
            }
            @Override public void onPlayWhenReadyChanged(boolean playWhenReady,int reason) {
                if(current==player && !playWhenReady)activity.stop();
            }
            @Override public void onPlaybackStateChanged(int state) {
                if(current!=player)return;
                if(state==Player.STATE_ENDED || state==Player.STATE_IDLE)activity.stop();
                if(state==Player.STATE_READY) {
                    ready=true;
                    ended=false;
                    host.playerReady(kind);
                } else if(state==Player.STATE_ENDED) {
                    ended=true;
                    viewed.stop(player.getCurrentPosition());
                    boolean complete=rendered && !player.isCurrentMediaItemLive() && viewed.complete(player.getDuration());
                    viewed.reset();
                    if(rendered || source==null)clear();
                    host.full(false);
                    host.playbackEnded(complete);
                }
            }
            @Override public void onPlayerError(PlaybackException error) {
                if(current!=player)return;
                remember();
                host.full(false);
                host.playbackError();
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
        if(!key.isEmpty()) {
            positions.edit().remove(key).apply();
            PlayHistory.forget(host,key);
        }
    }

    void restart() {
        clear();
        if(current!=null)current.seekTo(0);
    }

    private void remember() {
        if(current==null || !ready || !rendered || ended || current.isCurrentMediaItemLive())return;
        long latest=Math.max(0,current.getCurrentPosition());
        if(position==latest)return;
        position=latest;
        if(!key.isEmpty()) {
            positions.edit().putLong(key,position).apply();
            if(page!=null)host.saveProgress(page,position,current.getDuration());
        }
    }

    void pause() {
        if(current!=null)current.pause();
        remember();
    }

    void stop() {
        activity.stop();
        presence.stop();
        if(current==null)return;
        remember();
        ExoPlayer player=current;
        viewed.stop(player.getCurrentPosition());
        current=null;
        page=null;
        view.removeCallbacks(checkpoint);
        view.setPlayer(null);
        player.release();
        view.setKeepScreenOn(false);
        view.setVisibility(View.GONE);
    }
}
