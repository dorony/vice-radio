package com.viceradio;

import android.graphics.*;
import java.io.ByteArrayOutputStream;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

final class StationArt {
    private static final Map<String,byte[]> CACHE=new ConcurrentHashMap<>();
    static int accent(String id) {
        int[] shades={0xffff768d,0xff70e9cc,0xffffad63,0xffd4a1ff,0xff63dbfa,0xffff77bc};
        return shades[Math.floorMod(id.hashCode(),shades.length)];
    }
    static String call(String id) {
        switch(id) {
            case "demo-neon-drive":return "ND";
            case "demo-after-hours":return "AH";
            case "demo-coastline":return "CL";
            case "flash-fm":return "FLASH";
            case "v-rock":return "VROCK";
            case "the-chamber-106-6":return "106.6";
            case "emotion-98-3":return "98.3";
            case "wktt":return "WKTT";
            case "the-wipe":return "WIPE";
            case "afrobank-fm":return "AB";
            case "honey-fm":return "HONEY";
            default:
                StringBuilder b=new StringBuilder();
                for(String s:id.split("-")) if(!s.isEmpty() && !s.equals("the")) b.append(Character.toUpperCase(s.charAt(0)));
                return b.toString();
        }
    }
    static byte[] tile(Stations.Station s){ return CACHE.computeIfAbsent(s.id(),id->draw(s)); }
    private static byte[] draw(Stations.Station s) {
        final int n=180, color=accent(s.id());
        Bitmap b=Bitmap.createBitmap(n,n,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b); Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        c.drawColor(0xff15102a);
        p.setShader(new LinearGradient(24,0,n,n,new int[]{0xff100b22,0xff35203d,0xff130f26},null,Shader.TileMode.CLAMP));
        c.drawRect(0,0,n,n,p);p.setShader(null);
        p.setColor(color);p.setAlpha(53);p.setStrokeWidth(1);
        for(int i=-150;i<210;i+=11)c.drawLine(i,180,i+210,0,p);
        p.setColor(color);p.setAlpha(150);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.5f);
        c.drawRect(7,7,173,173,p);p.setStyle(Paint.Style.FILL);p.setAlpha(255);
        p.setTypeface(Typeface.create("sans-serif-condensed",Typeface.BOLD_ITALIC));p.setTextSize(54);p.setTextAlign(Paint.Align.CENTER);
        String call=call(s.id());while(p.measureText(call)>155)p.setTextSize(p.getTextSize()-1);
        c.drawText(call,90,104,p);
        p.setTypeface(Typeface.MONOSPACE);p.setTextSize(9);
        c.drawText(s.demo()?"ORIGINAL DEMO":"V I C E   R A D I O",90,145,p);
        p.setAlpha(105);c.drawRect(34,151,146,153,p);
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        b.compress(Bitmap.CompressFormat.JPEG,83,out); b.recycle();
        return out.toByteArray();
    }
}
