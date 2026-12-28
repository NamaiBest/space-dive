// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;
import android.app.AlertDialog;
import android.content.*;
import android.graphics.Typeface;
import android.os.*;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** Shows the improvement file, and shares exactly what is shown when the person asks for it. */
public final class LessonsActivity extends Page {
    private String shown="";
    @Override protected void onCreate(Bundle state){super.onCreate(state);}
    @Override protected void onResume(){super.onResume();render();}
    private void render(){
        page("Improvement file");
        label("When a task goes wrong, Space Dive notes which step failed and, if it can, what works instead. It uses these lessons the next time it is in that app.",15,SOFT,10);
        Switch learn=new Switch(this);learn.setText("Learn from mistakes");learn.setTextColor(WHITE);learn.setTextSize(16);
        learn.setMinHeight(dp(52));learn.setChecked(LessonBook.on(this));learn.setOnCheckedChangeListener((v,on)->LessonBook.turn(this,on));add(learn,14);
        Lessons book=LessonBook.get(this);
        label("Lessons",18,WHITE,24);
        int n=0;
        for(Lessons.Lesson l:book.all())if(!l.version.equals(Lessons.BUILT)){
            n++;TextView t=label(l.app+": "+l.text+(l.live()?"":" (no longer used)"),15,SOFT,12);
            t.setMinHeight(dp(48));t.setGravity(android.view.Gravity.CENTER_VERTICAL);
            t.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Remove this lesson?").setMessage(l.text)
                .setNegativeButton("Cancel",null).setPositiveButton("Remove",(d,w)->{book.remove(l);LessonBook.save(this);render();}).show());
        }
        label(n==0?"None yet.":"Tap a lesson to remove it.",14,0xff8b96b5,n==0?8:6);
        label("What will be shared",18,WHITE,24);
        label("The file never includes audio, what you said or typed, or what was on your screen. It does show which apps were involved and your phone model. Lessons are written by AI, so check them for names first.",15,SOFT,8);
        shown=LessonBook.page(this);
        TextView text=label(shown.trim(),13,SOFT,14);text.setTypeface(Typeface.MONOSPACE);text.setTextIsSelectable(true);
        text.setPadding(dp(14),dp(14),dp(14),dp(14));text.setBackgroundColor(0x33000000);
        if(book.empty())return;
        button("Share file",v->share());
        button("Clear file",v->new AlertDialog.Builder(this).setTitle("Clear the improvement file?").setMessage("Its notes and lessons will be deleted from this phone.")
            .setNegativeButton("Cancel",null).setPositiveButton("Clear",(d,w)->{LessonBook.clear(this);render();}).show());
    }
    private void share(){
        try(FileOutputStream o=new FileOutputStream(LessonBook.shared(this))){o.write(shown.getBytes(StandardCharsets.UTF_8));}
        catch(IOException full){PhoneExecutor.toast(this,"The file couldn’t be prepared.");return;}
        Intent send=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM,LessonProvider.FILE)
            .putExtra(Intent.EXTRA_SUBJECT,"Space Dive improvement file").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        send.setClipData(ClipData.newRawUri("",LessonProvider.FILE));
        startActivity(Intent.createChooser(send,"Share improvement file"));
    }
}
