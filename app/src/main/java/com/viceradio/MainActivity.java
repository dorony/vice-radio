package com.viceradio;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.BitmapFactory;
import android.graphics.drawable.RippleDrawable;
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
    private static final int INK=0xff0f0b1d, PANEL=0xff1c142b, MUTED=0xffc1b4d2, WHITE=0xfffff3e6, PINK=0xffff6da8, MINT=0xff75f2d4;
    private static final int LINE=0xff46304d, GOLD=0xffffb170;
    private static final String SPOTIFY="https://spotify.link/grandtheftauto";
    private static final String FLASH=MusicLinks.playlist("flash-fm");
    private static final String PREVIEWS="https://www.rockstargames.com/VI/music";
    private static final String BUY="https://support.apple.com/en-il/118286";
    private static final ExecutorService IMPORTER=Executors.newSingleThreadExecutor();
    private Stations stations;
    private ListenableFuture<MediaController> future;
    private MediaController controller;
    private TextView now, status, play, onAir, pilot;
    private DialMeter meter;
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
        scroll.setFillViewport(true); scroll.setBackgroundColor(INK); scroll.setClipToPadding(false);
        LinearLayout screen=column();
        screen.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),
                i.getSystemWindowInsetRight(),dp(20)+i.getSystemWindowInsetBottom());
            return i;
        });
        scroll.addView(screen); setContentView(scroll);

        FrameLayout poster=new FrameLayout(this);
        ImageView art=new ImageView(this);
        art.setImageResource(R.drawable.ocean_after_dark); art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        art.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        poster.addView(art,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout brand=column(); brand.setPadding(dp(21),dp(16),dp(14),dp(9));
        poster.addView(brand,new FrameLayout.LayoutParams(-1,-1));
        TextView edition=mono("V C   /   L E O N I D A",11,MINT); brand.addView(edition);
        TextView vice=label("VICE",65,WHITE,true);
        vice.setTypeface(Typeface.create("sans-serif-condensed",Typeface.BOLD_ITALIC));
        vice.setLetterSpacing(-.075f); vice.setIncludeFontPadding(false);
        LinearLayout.LayoutParams vp=new LinearLayout.LayoutParams(-2,-2);vp.topMargin=dp(12);
        brand.addView(vice,vp);
        TextView radio=label("RADIO",48,PINK,true);
        radio.setTypeface(Typeface.create("sans-serif-condensed",Typeface.BOLD_ITALIC));
        radio.setLetterSpacing(-.065f);radio.setIncludeFontPadding(false);
        brand.addView(radio);
        View rule=new View(this);rule.setBackgroundColor(MINT);
        LinearLayout.LayoutParams line=new LinearLayout.LayoutParams(dp(40),dp(2));line.topMargin=dp(8);
        brand.addView(rule,line);
        TextView caption=mono("YOUR AFTER-DARK DIAL",10,WHITE);
        LinearLayout.LayoutParams cap=new LinearLayout.LayoutParams(-2,-2);cap.topMargin=dp(8);brand.addView(caption,cap);
        screen.addView(poster,new LinearLayout.LayoutParams(-1,dp(231)));

        LinearLayout receiver=column(); receiver.setPadding(dp(16),dp(11),dp(16),dp(15));
        receiver.setBackground(stroke(PANEL,LINE,5));
        LinearLayout.LayoutParams rec=new LinearLayout.LayoutParams(-1,-2);rec.setMargins(dp(15),dp(-15),dp(15),dp(4));
        screen.addView(receiver,rec);
        LinearLayout panelBar=new LinearLayout(this); panelBar.setGravity(Gravity.CENTER_VERTICAL);
        onAir=mono("◇  STANDBY",11,PINK);
        pilot=mono("RX / 00",11,MINT);pilot.setGravity(Gravity.END);
        panelBar.addView(onAir,new LinearLayout.LayoutParams(0,-2,1));panelBar.addView(pilot);
        receiver.addView(panelBar);
        now=label("Pick a station",28,WHITE,true);now.setTypeface(Typeface.create("sans-serif-condensed",Typeface.BOLD));
        now.setMaxLines(1); now.setEllipsize(TextUtils.TruncateAt.END);now.setPadding(0,dp(8),0,0);
        receiver.addView(now);
        status=label("Pick a station to go on air.",13,MUTED,false);
        receiver.addView(status);
        meter=new DialMeter(this); LinearLayout.LayoutParams met=new LinearLayout.LayoutParams(-1,dp(60));met.topMargin=dp(7);receiver.addView(meter,met);

        LinearLayout keys=new LinearLayout(this); keys.setGravity(Gravity.CENTER_VERTICAL);
        TextView prev=key("‹  PREV",()->{if(controller!=null) controller.seekToPreviousMediaItem();});
        prev.setContentDescription("Previous station");
        play=key("▶  PLAY",()->{if(controller!=null) { if(controller.getPlayWhenReady()) controller.pause(); else controller.play(); }});
        play.setContentDescription("Play");
        play.setTextColor(0xff210e23);
        play.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x4480005e),
            gradient(new int[]{0xffffb364,0xffff6ca5},7),null));
        TextView next=key("NEXT  ›",()->{if(controller!=null) controller.seekToNextMediaItem();});
        next.setContentDescription("Next station");
        keys.addView(prev,new LinearLayout.LayoutParams(0,dp(49),1));
        LinearLayout.LayoutParams middle=new LinearLayout.LayoutParams(0,dp(49),1.12f);middle.setMargins(dp(7),0,dp(7),0);
        keys.addView(play,middle);
        keys.addView(next,new LinearLayout.LayoutParams(0,dp(49),1));
        receiver.addView(keys);

        LinearLayout content=column();content.setPadding(dp(15),0,dp(15),0);screen.addView(content);
        LinearLayout guide=new LinearLayout(this);guide.setGravity(Gravity.CENTER_VERTICAL);guide.setPadding(dp(12),dp(8),dp(10),dp(8));
        guide.setBackground(stroke(0xff291830,0xff673650,5));
        LinearLayout stack=column();stack.addView(mono("TUNE IN FOR REAL",10,GOLD));
        TextView heading=label("Get the GTA VI music",17,WHITE,true);heading.setPadding(0,dp(3),0,0);stack.addView(heading);
        guide.addView(stack,new LinearLayout.LayoutParams(0,-2,1));
        TextView find=key("SOURCES  ↗",this::musicGuide);
        guide.addView(find,new LinearLayout.LayoutParams(dp(119),dp(48)));
        LinearLayout.LayoutParams strip=new LinearLayout.LayoutParams(-1,-2);strip.topMargin=dp(9);content.addView(guide,strip);
        rows=column(); content.addView(rows);
        drawRows();
    }

    private void musicGuide() {
        LinearLayout body=column(); body.setPadding(dp(19),dp(9),dp(19),dp(17));
        guideSection(body,"01 / PLAY THE REAL SONGS",
            "Open Spotify’s GTA hub and save a station playlist. Play it in Spotify on Android Auto. These are the songs, not the original radio mixes.",
            "OPEN SPOTIFY HUB",SPOTIFY);
        guideSection(body,"02 / HEAR ROCKSTAR’S RADIO",
            "Rockstar’s web sampler includes the original radio sound for select stations. They’re previews, not full broadcasts or files to import.",
            "OPEN OFFICIAL PREVIEWS",PREVIEWS);
        guideSection(body,"03 / BUILD YOUR OWN ROTATION",
            "Download purchased, DRM-free tracks to your computer, copy the files to this phone, then choose Add audio from a station’s menu. Music subscription downloads don’t work as import files.",
            "ITUNES STORE DOWNLOAD GUIDE",BUY);
        TextView alt=key("FLASH FM: FAN PLAYLIST  ↗",()->openUrl(FLASH));
        LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(-1,dp(49));ap.topMargin=dp(10);body.addView(alt,ap);
        ScrollView scroll=new ScrollView(this);scroll.addView(body);
        new AlertDialog.Builder(this).setTitle("Get on the air").setView(scroll).setPositiveButton("Done",null).show();
    }

    private void guideSection(LinearLayout body,String label,String desc,String action,String url){
        TextView tag=mono(label,11,MINT);tag.setPadding(0,dp(10),0,dp(4));body.addView(tag);
        TextView detail=label(desc,14,WHITE,false);detail.setPadding(0,0,0,dp(7));body.addView(detail);
        body.addView(key(action,()->openUrl(url)),new LinearLayout.LayoutParams(-1,dp(49)));
    }
    private void openUrl(String url) {
        try { startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url))); }
        catch (android.content.ActivityNotFoundException e){toast("No app can open this link.");}
    }
    private void drawRows() {
        if(rows==null || isDestroyed()) return;
        rows.removeAllViews();
        section("01 / ON THE DIAL","Available now");
        for(Stations.Station station:stations.playable()) append(station,true);
        if(stations.playable().size()==stations.catalog.size()) return;
        section("02 / LEONIDA FREQUENCIES","GTA VI station catalog");
        TextView tip=label("Use Sources to find station songs or add your audio.",13,MUTED,false);
        tip.setPadding(0,0,0,dp(7));rows.addView(tip);
        for(Stations.Station station:stations.catalog) if(!station.demo() && stations.clips(station).isEmpty()) append(station,false);
    }
    private void section(String code,String name) {
        TextView badge=mono(code,10,MINT);badge.setPadding(0,dp(21),0,dp(2));rows.addView(badge);
        TextView header=label(name,23,WHITE,true);
        header.setTypeface(Typeface.create("sans-serif-condensed",Typeface.BOLD));header.setPadding(0,0,0,dp(5));rows.addView(header);
    }
    private void append(Stations.Station station, boolean playable) {
        LinearLayout line=new LinearLayout(this);line.setGravity(Gravity.CENTER_VERTICAL);
        line.setPadding(dp(9),dp(4),dp(4),dp(4));line.setBackground(stroke(0xff1b1328,LINE,4));
        LinearLayout.LayoutParams card=new LinearLayout.LayoutParams(-1,-2); card.topMargin=dp(4);
        ImageView tile=new ImageView(this);
        byte[] bytes=StationArt.tile(station);
        tile.setImageBitmap(BitmapFactory.decodeByteArray(bytes,0,bytes.length));
        tile.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        line.addView(tile,new LinearLayout.LayoutParams(dp(48),dp(48)));
        LinearLayout info=column(); info.setPadding(dp(10),dp(6),dp(4),dp(6));
        TextView stationName=label(station.name(),16,WHITE,true);stationName.setMaxLines(2);info.addView(stationName);
        boolean imported=!station.demo()&&!stations.localClips(station).isEmpty();
        String source=imported?" · Imported":(playable&&!station.demo()?" · Online":"");
        TextView stationGenre=label(station.genre()+source,12,MUTED,false);
        stationGenre.setMaxLines(1);stationGenre.setEllipsize(TextUtils.TruncateAt.END);info.addView(stationGenre);
        line.addView(info,new LinearLayout.LayoutParams(0,-2,1));
        if(playable) {
            TextView tune=key("TUNE",()->tune(station));
            tune.setTextColor(StationArt.accent(station.id()));tune.setContentDescription("Tune to "+station.name());
            line.addView(tune,new LinearLayout.LayoutParams(dp(54),dp(48)));
        }
        if(!station.demo()) {
            TextView importKey=key("SOURCES",()->stationSources(station));
            importKey.setContentDescription("Sources for "+station.name());
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(79),dp(48)); lp.leftMargin=dp(4); line.addView(importKey,lp);
        }
        rows.addView(line,card);
    }
    private void stationSources(Stations.Station station) {
        String url=MusicLinks.playlist(station.id());
        List<String> options=new ArrayList<>();
        List<Runnable> actions=new ArrayList<>();
        if(url!=null) { options.add("Songs on Spotify · fan playlist"); actions.add(()->openUrl(url)); }
        if(GtaMusic.station(station.id())!=null) {
            options.add("GTA Music · browser player"); actions.add(()->openUrl(GtaMusic.PAGE));
        }
        options.add("Add audio from this phone"); actions.add(()->pickAudio(station));
        if(!stations.localClips(station).isEmpty()) {
            options.add("Remove imported audio"); actions.add(()->removeLocalAudio(station));
        }
        options.add("Rockstar’s station credits"); actions.add(()->openUrl(station.source()));
        new AlertDialog.Builder(this).setTitle(station.name()).setItems(options.toArray(new String[0]),
            (dialog,which)->actions.get(which).run()).setNegativeButton("Cancel",null).show();
    }
    private void removeLocalAudio(Stations.Station station) {
        new AlertDialog.Builder(this).setTitle("Remove imported audio?").setMessage("Your original files won’t be changed.")
            .setNegativeButton("Cancel",null).setPositiveButton("Remove",(d,w)->{
                try { stations.clear(station); refresh(station.id()); } catch(Exception e) { toast(e.getMessage()); }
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
        now.setText(station==null?"Pick a station":station.name());
        int slot=-1; List<Stations.Station> available=stations.playable();
        if(station!=null) for(int i=0;i<available.size();i++) if(station.id().equals(available.get(i).id())) slot=i;
        int tone=station==null?PINK:StationArt.accent(station.id());
        meter.show(slot,available.size(),tone,ready);
        pilot.setText(slot<0?"RX / 00":String.format(Locale.ROOT,"RX / %02d",slot+1));
        onAir.setText(ready?"●  ON AIR":"◇  STANDBY");
        onAir.setTextColor(tone);
        var audio=current==null?null:current.localConfiguration;
        boolean online=audio!=null?GtaMusic.isOnline(audio.uri):
                station!=null&&!station.demo()&&stations.localClips(station).isEmpty()&&GtaMusic.station(station.id())!=null;
        if(controller.getPlayerError()!=null) status.setText(online?"GTA Music is unavailable. Check your connection or try another station.":"Could not play this audio.");
        else if(station==null) status.setText("Pick a station to go on air.");
        else if(ready && controller.getPlaybackState()==Player.STATE_BUFFERING) status.setText("Tuning…");
        else status.setText((ready?"On air":"Paused")+(station.demo()?"  •  Original demo":online?"  •  GTA Music":"  •  Your audio"));
        play.setText(ready?"Ⅱ  PAUSE":"▶  PLAY"); play.setContentDescription(ready?"Pause":"Play");
    }
    private void toast(String text){ Toast.makeText(this,TextUtils.isEmpty(text)?"Could not finish the import.":text,Toast.LENGTH_LONG).show(); }
    private LinearLayout column(){ LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private GradientDrawable gradient(int[] colors,int r){
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,colors);d.setCornerRadius(dp(r));return d;
    }
    private GradientDrawable stroke(int c,int edge,int r){
        GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(r));d.setStroke(dp(1),edge);return d;
    }
    private TextView label(String value,int size,int color,boolean bold) {
        TextView v=new TextView(this);v.setText(value);v.setTextSize(size);v.setTextColor(color);
        if(bold) v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        return v;
    }
    private TextView mono(String value,int size,int color) {
        TextView v=label(value,size,color,true);v.setTypeface(Typeface.create("monospace",Typeface.BOLD));v.setLetterSpacing(.09f);return v;
    }
    private TextView key(String value,Runnable action) {
        android.widget.Button v=new android.widget.Button(this);
        v.setText(value);v.setTextColor(WHITE);v.setTextSize(11);v.setAllCaps(false);
        v.setTypeface(Typeface.create("sans-serif-condensed",Typeface.BOLD));v.setLetterSpacing(.045f);
        v.setMinWidth(0);v.setMinimumWidth(0);v.setPadding(dp(4),0,dp(4),0);
        v.setGravity(Gravity.CENTER);v.setSingleLine(true);
        v.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x4489ffe7),stroke(0xff32213a,0xff684258,6),null));
        v.setOnClickListener(x->action.run());return v;
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
}
