package com.viceradio;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import com.google.common.util.concurrent.ListenableFuture;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

public final class MainActivity extends Activity {
    private static final int IMPORT = 21;
    private static final int INK=0xff131222, PANEL=0xff222038, MUTED=0xffb8b2cf, WHITE=0xfff9f5ff, PINK=0xffff82c6, MINT=0xff76ebd7;
    private static final ExecutorService IMPORTER=Executors.newSingleThreadExecutor();
    private Stations stations;
    private ListenableFuture<MediaController> future;
    private MediaController controller;
    private TextView now, status, play;
    private LinearLayout rows;
    private String pending;
    private boolean importing;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        stations=new Stations(this);
        if(saved!=null) pending=saved.getString("station");
        setScreen();
    }
    @Override protected void onSaveInstanceState(Bundle state) {
        state.putString("station",pending);
        super.onSaveInstanceState(state);
    }
    @Override protected void onStart() {
        super.onStart();
        if(future!=null) return;
        future=new MediaController.Builder(this,new SessionToken(this,new ComponentName(this,RadioService.class))).buildAsync();
        ListenableFuture<MediaController> mine=future;
        mine.addListener(()->{
            if(future!=mine || isDestroyed()) return;
            try {
                controller=mine.get();
                controller.addListener(new Player.Listener() {
                    @Override public void onEvents(Player player, Player.Events ignored) { renderPlayer(); }
                });
                renderPlayer();
            } catch(Exception e) { status.setText("Could not connect to the radio player"); }
        },this::runOnUiThread);
    }
    @Override protected void onResume() { super.onResume(); drawRows(); }
    @Override protected void onDestroy() {
        if(future!=null) MediaController.releaseFuture(future);
        future=null;
        controller=null;
        super.onDestroy();
    }

    private void setScreen() {
        ScrollView scroll=new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(INK);
        LinearLayout screen=column();
        screen.setPadding(dp(22),dp(20),dp(22),dp(25));
        screen.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(dp(22)+i.getSystemWindowInsetLeft(),dp(20)+i.getSystemWindowInsetTop(),
                dp(22)+i.getSystemWindowInsetRight(),dp(25)+i.getSystemWindowInsetBottom());
            return i;
        });
        scroll.addView(screen);
        setContentView(scroll);
        screen.addView(label("VICE CITY  /  PRIVATE RADIO",11,MINT,true));
        screen.addView(label("Vice Radio",39,WHITE,true));
        TextView description=label("Tune into a broadcast already in progress.",15,MUTED,false);
        description.setPadding(0,dp(2),0,dp(18));
        screen.addView(description);
        LinearLayout player=column(); player.setBackground(bg(PANEL,22)); player.setPadding(dp(16),dp(13),dp(16),dp(14));
        player.addView(label("●  THE DIAL",11,PINK,true));
        now=label("Ready to tune",23,WHITE,true);
        now.setPadding(0,dp(6),0,0);
        player.addView(now);
        status=label("Choose a station or start a demo.",13,MUTED,false);
        status.setPadding(0,dp(3),0,dp(8));
        player.addView(status);
        LinearLayout keys=new LinearLayout(this);
        TextView prev=key("Previous",()->{if(controller!=null) controller.seekToPreviousMediaItem();});
        play=key("Play",()->{if(controller!=null) { if(controller.getPlayWhenReady()) controller.pause(); else controller.play(); }});
        TextView next=key("Next",()->{if(controller!=null) controller.seekToNextMediaItem();});
        for(TextView key:Arrays.asList(prev,play,next)) {
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(48),1);
            p.setMargins(dp(2),dp(2),dp(2),0);
            keys.addView(key,p);
        }
        player.addView(keys); screen.addView(player);

        TextView rule=label("Original demos play now. For a Rockstar station, add a recording or audio files you’re allowed to use. Audio stays on this phone.",14,MUTED,false);
        rule.setPadding(0,dp(16),0,dp(12)); screen.addView(rule);
        TextView source=key("Rockstar: radio previews and credits",()->startActivity(
              new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.rockstargames.com/VI/music"))));
        screen.addView(source,new LinearLayout.LayoutParams(-1,dp(48)));
        TextView album=key("Soundtrack on YouTube Music",()->startActivity(
              new Intent(Intent.ACTION_VIEW,Uri.parse("https://music.youtube.com/playlist?list=OLAK5uy_klZ0n7ymcxm6EuD5SYT67xg85Qvzjvfdk"))));
        LinearLayout.LayoutParams albumParams=new LinearLayout.LayoutParams(-1,dp(48));
        albumParams.topMargin=dp(6); screen.addView(album,albumParams);
        rows=column(); screen.addView(rows);
        drawRows();
    }
    private void drawRows() {
        if(rows==null || isDestroyed()) return;
        rows.removeAllViews();
        section("PLAYABLE NOW");
        for(Stations.Station station:stations.playable()) append(station,true);
        section("GTA VI CATALOG");
        for(Stations.Station station:stations.catalog) if(!station.demo() && stations.clips(station).isEmpty()) append(station,false);
    }
    private void section(String name) {
        TextView header=label(name,12,MINT,true);
        header.setPadding(0,dp(19),0,dp(4)); rows.addView(header);
    }
    private void append(Stations.Station station, boolean playable) {
        LinearLayout line=new LinearLayout(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setPadding(dp(13),dp(5),dp(5),dp(5)); line.setBackground(bg(PANEL,14));
        LinearLayout.LayoutParams card=new LinearLayout.LayoutParams(-1,-2); card.topMargin=dp(6);
        LinearLayout info=column(); info.setPadding(0,dp(6),dp(6),dp(6));
        info.addView(label(station.name(),16,WHITE,true));
        info.addView(label(station.genre()+(playable && !station.demo()?" • Your audio":""),12,MUTED,false));
        line.addView(info,new LinearLayout.LayoutParams(0,-2,1));
        if(playable) {
            TextView tune=key("Tune",()->tune(station));
            tune.setContentDescription("Tune to "+station.name());
            line.addView(tune,new LinearLayout.LayoutParams(dp(60),dp(48)));
        }
        if(!station.demo()) {
            TextView importKey=key(playable?"Manage":"Add audio",()->{if(playable) manage(station); else pickAudio(station);});
            importKey.setContentDescription((playable?"Manage ":"Add audio to ")+station.name());
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(88),dp(48)); lp.leftMargin=dp(4); line.addView(importKey,lp);
        }
        rows.addView(line,card);
    }
    private void manage(Stations.Station station) {
        String[] options={"Replace program","Remove program"};
        new AlertDialog.Builder(this).setTitle(station.name()).setItems(options,(dialog,which)->{
            if(which==0) pickAudio(station);
            else new AlertDialog.Builder(this).setTitle("Remove imported audio?").setMessage("Your original files won’t be changed.")
                .setNegativeButton("Cancel",null).setPositiveButton("Remove",(d,w)->{
                    try { stations.clear(station); refresh(station.id()); } catch(Exception e) { toast(e.getMessage()); }
                }).show();
        }).show();
    }
    private void pickAudio(Stations.Station station) {
        if(importing) { toast("Another program is importing."); return; }
        pending=station.id();
        Intent file=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*");
        file.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);
        startActivityForResult(file,IMPORT);
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request!=IMPORT) return;
        Stations.Station station=stations.get(pending); pending=null;
        if(result!=RESULT_OK || data==null || station==null) return;
        List<Uri> files=new ArrayList<>();
        ClipData group=data.getClipData();
        if(group!=null) for(int i=0;i<group.getItemCount();i++) files.add(group.getItemAt(i).getUri());
        else if(data.getData()!=null) files.add(data.getData());
        if(files.isEmpty()) return;
        importing=true;
        toast("Importing audio…");
        IMPORTER.execute(()->{
            String error=null; try { stations.replace(station,files); } catch(Exception e) { error=e.getMessage(); }
            final String problem=error;
            runOnUiThread(()->{
                importing=false;
                if(isDestroyed()) return;
                if(problem==null) { refresh(station.id()); toast("Program ready: "+station.name()); }
                else toast(problem);
            });
        });
    }
    private void refresh(String id) {
        drawRows();
        if(controller!=null) {
            Bundle b=new Bundle(); b.putString("station",id);
            controller.sendCustomCommand(RadioService.REFRESH,b);
        }
    }
    private void tune(Stations.Station station) {
        if(controller==null) { toast("Player is still connecting."); return; }
        controller.setMediaItem(new MediaItem.Builder().setMediaId(station.id()).build());
        controller.prepare();
        controller.play();
    }
    private void renderPlayer() {
        if(controller==null) return;
        MediaItem current=controller.getCurrentMediaItem();
        Stations.Station station=current==null?null:stations.get(current.mediaId);
        boolean ready=controller.getPlayWhenReady();
        now.setText(station==null?"Ready to tune":station.name());
        if(controller.getPlayerError()!=null) status.setText("Could not play this audio. Try replacing the file.");
        else if(station==null) status.setText("Choose a station or start a demo.");
        else if(ready && controller.getPlaybackState()==Player.STATE_BUFFERING) status.setText("Tuning…");
        else status.setText((ready?"On air":"Paused")+(station.demo()?"  •  Original demo":"  •  Your audio"));
        play.setText(ready?"Pause":"Play");
    }
    private void toast(String text){ Toast.makeText(this,TextUtils.isEmpty(text)?"Could not finish the import.":text,Toast.LENGTH_LONG).show(); }
    private LinearLayout column(){ LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private GradientDrawable bg(int c,int r){ GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(r));return d; }
    private TextView label(String value,int size,int color,boolean bold) {
        TextView v=new TextView(this);v.setText(value);v.setTextSize(size);v.setTextColor(color);
        if(bold) v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        return v;
    }
    private TextView key(String value,Runnable action) {
        android.widget.Button v=new android.widget.Button(this);
        v.setText(value);v.setTextColor(WHITE);v.setTextSize(13);v.setAllCaps(false);
        v.setMinWidth(0);v.setMinimumWidth(0);v.setPadding(dp(4),0,dp(4),0);
        v.setGravity(Gravity.CENTER);v.setBackground(new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x4489ffe7),bg(0xff393153,12),null));
        v.setOnClickListener(x->action.run());return v;
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
}
