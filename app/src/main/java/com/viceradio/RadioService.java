package com.viceradio;

import android.app.PendingIntent;
import android.content.Intent;
import android.os.Bundle;
import androidx.annotation.OptIn;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.ForwardingSimpleBasePlayer;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.session.*;
import com.google.common.collect.ImmutableList;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import java.util.*;

@OptIn(markerClass=UnstableApi.class)
public final class RadioService extends MediaLibraryService {
    static final String ROOT="vice:root:station-art", STATIONS="vice:stations:grid";
    private static final String LEGACY_ROOT="vice:root", LEGACY_STATIONS="vice:ready";
    private static final String LEGACY_DEMOS="vice:demos";
    private ExoPlayer exo;
    private Stations stations;
    private MediaLibrarySession library;
    private String current;
    private long pausedAt;
    private record Program(Stations.Station station, List<MediaItem> items, BroadcastClock.Cue cue) {}

    @Override public void onCreate() {
        super.onCreate();
        stations = new Stations(this);
        exo = new ExoPlayer.Builder(this).build();
        exo.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),true);
        exo.setHandleAudioBecomingNoisy(true);
        exo.setRepeatMode(Player.REPEAT_MODE_ALL);
        exo.addListener(new Player.Listener() {
            @Override public void onPlayWhenReadyChanged(boolean value,int reason) {
                if (!value) pausedAt=System.currentTimeMillis();
            }
        });
        RadioPlayer radio = new RadioPlayer(exo);
        PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        library=new MediaLibrarySession.Builder(this,radio,new Callbacks()).setSessionActivity(open).build();
    }

    @Override public MediaLibrarySession onGetSession(MediaSession.ControllerInfo info) { return library; }
    @Override public void onDestroy() {
        if(library!=null) library.release();
        if(exo!=null) exo.release();
        super.onDestroy();
    }

    private MediaItem stationItem(Stations.Station s) {
        return new MediaItem.Builder().setMediaId(s.id()).setMediaMetadata(
                new MediaMetadata.Builder().setTitle(s.name()).setArtist(s.genre())
                        .setArtworkUri(StationArt.uri(this,s.id()))
                        .setMediaType(MediaMetadata.MEDIA_TYPE_RADIO_STATION).setIsBrowsable(false).setIsPlayable(true).build()).build();
    }
    private MediaItem folder(String id,String name) {
        Bundle style=new Bundle();
        style.putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM);
        return new MediaItem.Builder().setMediaId(id).setMediaMetadata(new MediaMetadata.Builder()
                .setTitle(name).setExtras(style).setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_RADIO_STATIONS)
                .setIsBrowsable(true).setIsPlayable(false).build()).build();
    }
    private Program program(Stations.Station s) {
        if (s==null) return null;
        var broadcast=GtaMusic.station(s.id());
        MediaMetadata metadata=stationItem(s).mediaMetadata.buildUpon()
                .setDisplayTitle(s.name()).setGenre(s.genre()).build();
        MediaItem item=new MediaItem.Builder().setMediaId(s.id()).setUri(broadcast.uri()).setMediaMetadata(metadata).build();
        return new Program(s,Collections.singletonList(item),GtaMusic.cue(System.currentTimeMillis(),broadcast.durationMs()));
    }
    private void picked(Program p) {
        current=p.station.id();
        stations.saveStation(current);
        pausedAt=0;
    }
    private void tune(Program p, boolean playing) {
        if(p==null) return;
        picked(p);
        exo.setMediaItems(p.items,p.cue.segment(),p.cue.offsetMs());
        exo.prepare();
        exo.setPlayWhenReady(playing);
    }
    private void resumeLive() {
        if(current==null || exo.getMediaItemCount()==0) {
            Program p=program(stations.get(stations.savedStation()));
            if(p==null) p=program(stations.catalog.stream().findFirst().orElse(null));
            tune(p,true);
        } else {
            if(pausedAt>0 && System.currentTimeMillis()-pausedAt>350) {
                Program p=program(stations.get(current));
                if(p!=null) exo.seekTo(p.cue.segment(),p.cue.offsetMs());
            }
            pausedAt=0;
            if(exo.getPlaybackState()==Player.STATE_IDLE) exo.prepare();
            exo.play();
        }
    }
    private void stepStation(int delta) {
        List<Stations.Station> s=stations.catalog;
        int index=-1;
        for(int i=0;i<s.size();i++) if(s.get(i).id().equals(current)) index=i;
        int target=BroadcastClock.step(s.size(),index,delta);
        if(target>=0) tune(program(s.get(target)),true);
    }

    private final class RadioPlayer extends ForwardingSimpleBasePlayer {
        private final MediaItem.LiveConfiguration liveDial =
                new MediaItem.LiveConfiguration.Builder().setTargetOffsetMs(0).build();

        RadioPlayer(Player player) { super(player); }
        @Override protected State getState() {
            State s=super.getState();
            Player.Commands c=new Player.Commands.Builder().addAll(s.availableCommands)
                .removeAll(Player.COMMAND_SEEK_FORWARD,Player.COMMAND_SEEK_BACK,Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_DEFAULT_POSITION,Player.COMMAND_SEEK_TO_MEDIA_ITEM,
                    Player.COMMAND_SET_REPEAT_MODE,Player.COMMAND_SET_SHUFFLE_MODE)
                .addAll(Player.COMMAND_SEEK_TO_NEXT,Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_PREVIOUS,Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                .build();
            State.Builder radio=s.buildUpon().setAvailableCommands(c);
            if (!s.timeline.isEmpty()) {
                // The recording length and wall-clock seek are internal to ExoPlayer.
                // Car controllers see a live, non-seekable station, not a long file.
                List<MediaItemData> liveItems=new ArrayList<>();
                for (MediaItemData item:s.getPlaylist()) {
                    liveItems.add(item.buildUpon()
                            .setLiveConfiguration(liveDial)
                            .setIsSeekable(false)
                            .setIsDynamic(true)
                            .setDefaultPositionUs(0)
                            .setDurationUs(C.TIME_UNSET)
                            .setPositionInFirstPeriodUs(0)
                            .setPeriods(Collections.emptyList())
                            .build());
                }
                radio.setPlaylist(liveItems)
                        .setContentPositionMs(PositionSupplier.ZERO)
                        .setContentBufferedPositionMs(PositionSupplier.ZERO)
                        .setTotalBufferedDurationMs(PositionSupplier.ZERO);
                if (s.hasPositionDiscontinuity)
                    radio.setPositionDiscontinuity(s.positionDiscontinuityReason,0);
            }
            return radio.build();
        }
        @Override protected ListenableFuture<?> handleSeek(int index,long position,int command) {
            if(command==Player.COMMAND_SEEK_TO_NEXT || command==Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM) stepStation(1);
            else if(command==Player.COMMAND_SEEK_TO_PREVIOUS || command==Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM) stepStation(-1);
            else return super.handleSeek(index,position,command);
            return Futures.immediateVoidFuture();
        }
        @Override protected ListenableFuture<?> handleSetPlayWhenReady(boolean play) {
            if(play && !exo.getPlayWhenReady()) resumeLive();
            else if(!play) { pausedAt=System.currentTimeMillis(); exo.pause(); }
            return Futures.immediateVoidFuture();
        }
    }

    List<MediaItem> browseItems(String parent) {
        if (ROOT.equals(parent) || LEGACY_ROOT.equals(parent))
            return Collections.singletonList(folder(STATIONS,"Stations"));
        if (LEGACY_DEMOS.equals(parent)) return Collections.emptyList();
        if (STATIONS.equals(parent) || LEGACY_STATIONS.equals(parent)) {
            List<MediaItem> list=new ArrayList<>();
            for (Stations.Station station:stations.catalog) list.add(stationItem(station));
            return list;
        }
        return null;
    }

    private final class Callbacks implements MediaLibrarySession.Callback {
        @Override public MediaSession.ConnectionResult onConnect(MediaSession session,MediaSession.ControllerInfo info) {
            if(info.getUid()==getApplicationInfo().uid)
                return new MediaSession.ConnectionResult.AcceptedResultBuilder(session).build();
            String p=info.getPackageName();
            // Android Auto may be a legacy browser, and Media3 provides its verified controller identity.
            if(info.isTrusted() || "com.google.android.projection.gearhead".equals(p) || "com.android.systemui".equals(p)) {
                if(!info.isTrusted()) {
                    String[] apps=getPackageManager().getPackagesForUid(info.getUid());
                    if(apps==null || !Arrays.asList(apps).contains(p)) return MediaSession.ConnectionResult.reject();
                }
                return new MediaSession.ConnectionResult.AcceptedResultBuilder(session).build();
            }
            return MediaSession.ConnectionResult.reject();
        }
        @Override public ListenableFuture<MediaSession.MediaItemsWithStartPosition> onSetMediaItems(MediaSession session,
                MediaSession.ControllerInfo info,List<MediaItem> items,int start,long pos) {
            String id=items.isEmpty()?null:items.get(start>=0 && start<items.size()?start:0).mediaId;
            if(id==null) return Futures.immediateFuture(new MediaSession.MediaItemsWithStartPosition(Collections.emptyList(),0,0));
            Program p=program(stations.get(id));
            if(p==null) return Futures.immediateFailedFuture(new IllegalArgumentException("Unknown station."));
            picked(p);
            return Futures.immediateFuture(new MediaSession.MediaItemsWithStartPosition(p.items,p.cue.segment(),p.cue.offsetMs()));
        }
        @Override public ListenableFuture<LibraryResult<MediaItem>> onGetLibraryRoot(
                MediaLibrarySession session,MediaSession.ControllerInfo info,MediaLibraryService.LibraryParams params) {
            return Futures.immediateFuture(LibraryResult.ofItem(folder(ROOT,"Vice Radio"),params));
        }
        @Override public ListenableFuture<LibraryResult<MediaItem>> onGetItem(MediaLibrarySession session,
                MediaSession.ControllerInfo info,String id) {
            MediaItem item=ROOT.equals(id)||LEGACY_ROOT.equals(id)?folder(id,"Vice Radio"):
                    STATIONS.equals(id)||LEGACY_STATIONS.equals(id)?folder(id,"Stations"):null;
            if(item==null) {
                Stations.Station s=stations.get(id);
                if(s!=null) item=stationItem(s);
            }
            return Futures.immediateFuture(item==null?LibraryResult.ofError(SessionError.ERROR_BAD_VALUE):LibraryResult.ofItem(item,null));
        }
        @Override public ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> onGetChildren(MediaLibrarySession session,
                MediaSession.ControllerInfo info,String parent,int page,int size,LibraryParams params) {
            List<MediaItem> list=browseItems(parent);
            if (list==null) return Futures.immediateFuture(LibraryResult.ofError(SessionError.ERROR_BAD_VALUE));
            int from=(int)Math.min(list.size(),(long)page*size);
            int to=(int)Math.min(list.size(),(long)from+size);
            return Futures.immediateFuture(LibraryResult.ofItemList(list.subList(from,to),params));
        }
    }
}
