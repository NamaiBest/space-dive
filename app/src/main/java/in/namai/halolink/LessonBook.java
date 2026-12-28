// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** Keeps the improvement file in the app's private storage. Nothing here can send it anywhere. */
final class LessonBook {
    private LessonBook(){}
    private static Lessons book;
    static boolean on(Context c){return c.getSharedPreferences("lessons",Context.MODE_PRIVATE).getBoolean("learn",true);}
    static void turn(Context c,boolean on){c.getSharedPreferences("lessons",Context.MODE_PRIVATE).edit().putBoolean("learn",on).apply();}
    private static File file(Context c){return new File(c.getFilesDir(),"lessons.tsv");}
    private static String text(InputStream in)throws IOException{
        ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] part=new byte[8192];int n;
        try(InputStream i=in){while((n=i.read(part))>0&&b.size()<500000)b.write(part,0,n);}
        return new String(b.toByteArray(),StandardCharsets.UTF_8);
    }
    static Lessons get(Context c){
        if(book==null){
            String saved="",built="";
            try{built=text(c.getResources().openRawResource(R.raw.lessons));}catch(IOException|RuntimeException none){/* work without them */}
            try{if(file(c).exists())saved=text(new FileInputStream(file(c)));}catch(IOException none){/* start again */}
            book=Lessons.load(saved,built);
        }
        return book;
    }
    static void save(Context c){
        if(book==null)return;
        File next=new File(c.getFilesDir(),"lessons.new");
        try{
            try(FileOutputStream o=new FileOutputStream(next)){o.write(book.save().getBytes(StandardCharsets.UTF_8));}
            if(!next.renameTo(file(c)))next.delete();
        }catch(IOException full){next.delete();}
    }
    static void clear(Context c){book=null;file(c).delete();shared(c).delete();}
    static String version(Context c,String pkg){
        try{String v=c.getPackageManager().getPackageInfo(pkg,0).versionName;return v==null?"":v;}
        catch(PackageManager.NameNotFoundException gone){return "";}
    }
    static String page(Context c){
        return get(c).page("Space Dive "+version(c,c.getPackageName())+", "+Build.MANUFACTURER+" "+Build.MODEL+", Android "+Build.VERSION.RELEASE);
    }
    /** The copy that the share sheet hands over: exactly the text the person was shown. */
    static File shared(Context c){return new File(c.getCacheDir(),"space-dive-rsi.md");}
}
