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
    static final String ROOT="vice:root", READY="vice:ready", DEMOS="vice:demos";
    static final SessionCommand REFRESH = new SessionCommand("com.viceradio.PROGRAMS_UPDATED", Bundle.EMPTY);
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
                        .setArtworkData(StationArt.tile(s), MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_RADIO_STATION).setIsBrowsable(false).setIsPlayable(true).build()).build();
    }
    private MediaItem folder(String id,String name) {
        return new MediaItem.Builder().setMediaId(id).setMediaMetadata(new MediaMetadata.Builder()
                .setTitle(name).setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_RADIO_STATIONS)
                .setIsBrowsable(true).setIsPlayable(false).build()).build();
    }
    private Program program(Stations.Station s) {
        List<Stations.Clip> clips=stations.clips(s);
        if(clips.isEmpty()) return null;
        List<MediaItem> items=new ArrayList<>();
        long[] lengths=new long[clips.size()];
        for(int i=0;i<clips.size();i++) {
            Stations.Clip clip=clips.get(i);
            lengths[i]=clip.duration();
            MediaMetadata m=stationItem(s).mediaMetadata.buildUpon().setArtist(clip.label())
                    .setDisplayTitle(s.name()).setGenre(s.genre()).build();
            items.add(new MediaItem.Builder().setMediaId(s.id()).setUri(clip.uri()).setMediaMetadata(m).build());
        }
        long now=System.currentTimeMillis();
        var cue=clips.size()==1 && GtaMusic.isOnline(clips.get(0).uri())
                ? GtaMusic.cue(now,lengths[0]) : BroadcastClock.at(s.id(),now,lengths);
        return new Program(s,items,cue);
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
            if(p==null) p=program(stations.playable().stream().findFirst().orElse(null));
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
        List<Stations.Station> s=stations.playable();
        int index=-1;
        for(int i=0;i<s.size();i++) if(s.get(i).id().equals(current)) index=i;
        int target=BroadcastClock.step(s.size(),index,delta);
        if(target>=0) tune(program(s.get(target)),true);
    }

    private final class RadioPlayer extends ForwardingSimpleBasePlayer {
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
            return s.buildUpon().setAvailableCommands(c).build();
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

    private final class Callbacks implements MediaLibrarySession.Callback {
        @Override public MediaSession.ConnectionResult onConnect(MediaSession session,MediaSession.ControllerInfo info) {
            if(info.getUid()==getApplicationInfo().uid) {
                return new MediaSession.ConnectionResult.AcceptedResultBuilder(session).setAvailableSessionCommands(
                    MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS.buildUpon().add(REFRESH).build()).build();
            }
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
            if(p==null) return Futures.immediateFailedFuture(new IllegalArgumentException("This station needs a recording."));
            picked(p);
            return Futures.immediateFuture(new MediaSession.MediaItemsWithStartPosition(p.items,p.cue.segment(),p.cue.offsetMs()));
        }
        @Override public ListenableFuture<LibraryResult<MediaItem>> onGetLibraryRoot(
                MediaLibrarySession session,MediaSession.ControllerInfo info,MediaLibraryService.LibraryParams params) {
            return Futures.immediateFuture(LibraryResult.ofItem(folder(ROOT,"Vice Radio"),params));
        }
        @Override public ListenableFuture<LibraryResult<MediaItem>> onGetItem(MediaLibrarySession session,
                MediaSession.ControllerInfo info,String id) {
            MediaItem item=ROOT.equals(id)?folder(ROOT,"Vice Radio"):READY.equals(id)?folder(READY,"GTA VI stations"):
                    DEMOS.equals(id)?folder(DEMOS,"Original demo stations"):null;
            if(item==null) {
                Stations.Station s=stations.get(id);
                if(s!=null && !stations.clips(s).isEmpty()) item=stationItem(s);
            }
            return Futures.immediateFuture(item==null?LibraryResult.ofError(SessionError.ERROR_BAD_VALUE):LibraryResult.ofItem(item,null));
        }
        @Override public ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> onGetChildren(MediaLibrarySession session,
                MediaSession.ControllerInfo info,String parent,int page,int size,LibraryParams params) {
            List<MediaItem> list=new ArrayList<>();
            if(ROOT.equals(parent)) {
                List<Stations.Station> ready=stations.playable();
                if(ready.stream().anyMatch(s -> !s.demo())) list.add(folder(READY,"GTA VI stations"));
                list.add(folder(DEMOS,"Original demo stations"));
            } else if(READY.equals(parent)||DEMOS.equals(parent)) {
                for(Stations.Station s:stations.playable()) if(s.demo()==DEMOS.equals(parent)) list.add(stationItem(s));
            } else return Futures.immediateFuture(LibraryResult.ofError(SessionError.ERROR_BAD_VALUE));
            int from=(int)Math.min(list.size(),(long)page*size);
            int to=(int)Math.min(list.size(),(long)from+size);
            return Futures.immediateFuture(LibraryResult.ofItemList(list.subList(from,to),params));
        }
        @Override public ListenableFuture<SessionResult> onCustomCommand(MediaSession session,
                MediaSession.ControllerInfo info,SessionCommand command,Bundle args) {
            if(!REFRESH.equals(command) || info.getUid()!=getApplicationInfo().uid)
                return Futures.immediateFuture(new SessionResult(SessionError.ERROR_PERMISSION_DENIED));
            String updated=args.getString("station");
            if(current!=null && current.equals(updated)) {
                boolean playing=exo.getPlayWhenReady();
                Program p=program(stations.get(current));
                if(p==null) { current=null; exo.pause(); exo.clearMediaItems(); }
                else tune(p,playing);
            }
            library.notifyChildrenChanged(ROOT,2,null);
            int count=(int)stations.playable().stream().filter(s -> !s.demo()).count();
            library.notifyChildrenChanged(READY,count,null);
            return Futures.immediateFuture(new SessionResult(SessionResult.RESULT_SUCCESS));
        }
    }
}
