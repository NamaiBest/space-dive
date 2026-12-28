// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;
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
        label("When a task goes wrong, Space Dive notes which step failed and, if it can, what works instead. It uses these lessons the next time it is in that app.",15,Glass.SOFT,10);
        Switch learn=new Switch(this);learn.setText("Learn from mistakes");learn.setTextColor(Glass.TEXT);learn.setTextSize(16);
        learn.setMinHeight(dp(62));learn.setPadding(dp(18),dp(6),dp(16),dp(6));learn.setChecked(LessonBook.on(this));learn.setOnCheckedChangeListener((v,on)->LessonBook.turn(this,on));Glass.add(group(null),learn,0);
        Lessons book=LessonBook.get(this);
        LinearLayout list=group("Lessons");
        int n=0;
        for(Lessons.Lesson l:book.all())if(!l.version.equals(Lessons.BUILT)){
            if(n++>0)Glass.divider(list,18);
            Button b=Glass.row(list,Glass.two(l.app+(l.live()?"":" (no longer used)"),l.text,Glass.SOFT),null,null,v->new Sheet(this,"Remove this lesson?",l.text).then("Remove",()->{book.remove(l);LessonBook.save(this);render();}).show());
            b.setPadding(dp(18),dp(13),dp(18),dp(13));
        }
        if(n==0){TextView t=Glass.text(this,"None yet.",15,Glass.SOFT,false);t.setPadding(dp(18),dp(18),dp(18),dp(18));Glass.add(list,t,0);}
        else label("Tap a lesson to remove it.",13,Glass.FAINT,10).setPadding(dp(6),0,0,0);
        LinearLayout file=group("What will be shared");file.setPadding(dp(18),dp(16),dp(18),dp(18));
        Glass.add(file,Glass.text(this,"The file never includes audio, what you said or typed, or what was on your screen. It does show which apps were involved and your phone model. Lessons are written by AI, so check them for names first.",14.5f,Glass.SOFT,false),0);
        shown=LessonBook.page(this);
        TextView text=Glass.text(this,shown.trim(),12.5f,Glass.SOFT,false);text.setTypeface(Typeface.MONOSPACE);text.setTextIsSelectable(true);
        android.graphics.drawable.GradientDrawable g=new android.graphics.drawable.GradientDrawable();g.setCornerRadius(dp(16));g.setColor(0x59000000);
        text.setPadding(dp(14),dp(14),dp(14),dp(14));text.setBackground(g);Glass.add(file,text,14);
        if(book.empty())return;
        add(Glass.primary(this,"Share file",v->share()),22);
        button("Clear file",v->new Sheet(this,"Clear the improvement file?","Its notes and lessons will be deleted from this phone.").then("Clear",()->{LessonBook.clear(this);render();}).show());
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
