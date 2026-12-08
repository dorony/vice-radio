package com.viceradio;

import android.app.Activity;
import android.content.ComponentName;
import android.graphics.Typeface;
import android.graphics.BitmapFactory;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.GradientDrawable;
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

public final class MainActivity extends Activity {
    private static final int INK=0xff0f0b1d, PANEL=0xff1c142b, MUTED=0xffc1b4d2, WHITE=0xfffff3e6, PINK=0xffff6da8, MINT=0xff75f2d4;
    private static final int LINE=0xff46304d;
    private Stations stations;
    private ListenableFuture<MediaController> future;
    private MediaController controller;
    private TextView now, status, play, onAir, pilot;
    private DialMeter meter;
    private LinearLayout rows;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        stations=new Stations(this);
        setScreen();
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
        rows=column(); content.addView(rows);
        drawRows();
    }

    private void drawRows() {
        section("ON THE DIAL","GTA VI stations");
        for (Stations.Station station:stations.catalog) append(station);
    }
    private void section(String code,String name) {
        TextView badge=mono(code,10,MINT);badge.setPadding(0,dp(21),0,dp(2));rows.addView(badge);
        TextView header=label(name,23,WHITE,true);
        header.setTypeface(Typeface.create("sans-serif-condensed",Typeface.BOLD));header.setPadding(0,0,0,dp(5));rows.addView(header);
    }
    private void append(Stations.Station station) {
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
        TextView stationGenre=label(station.genre(),12,MUTED,false);
        stationGenre.setMaxLines(1);stationGenre.setEllipsize(TextUtils.TruncateAt.END);info.addView(stationGenre);
        line.addView(info,new LinearLayout.LayoutParams(0,-2,1));
        TextView tune=key("TUNE",()->tune(station));
        tune.setTextColor(StationArt.accent(station.id()));tune.setContentDescription("Tune to "+station.name());
        line.addView(tune,new LinearLayout.LayoutParams(dp(54),dp(48)));
        rows.addView(line,card);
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
        int slot=-1; List<Stations.Station> available=stations.catalog;
        if(station!=null) for(int i=0;i<available.size();i++) if(station.id().equals(available.get(i).id())) slot=i;
        int tone=station==null?PINK:StationArt.accent(station.id());
        meter.show(slot,available.size(),tone,ready);
        pilot.setText(slot<0?"RX / 00":String.format(Locale.ROOT,"RX / %02d",slot+1));
        onAir.setText(ready?"●  ON AIR":"◇  STANDBY");
        onAir.setTextColor(tone);
        if(controller.getPlayerError()!=null) status.setText("Could not play this station. Check your connection or try another.");
        else if(station==null) status.setText("Pick a station to go on air.");
        else if(ready && controller.getPlaybackState()==Player.STATE_BUFFERING) status.setText("Tuning…");
        else status.setText(ready?"On air":"Paused");
        play.setText(ready?"Ⅱ  PAUSE":"▶  PLAY"); play.setContentDescription(ready?"Pause":"Play");
    }
    private void toast(String text){ Toast.makeText(this,text,Toast.LENGTH_LONG).show(); }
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
