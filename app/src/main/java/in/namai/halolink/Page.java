// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;
import android.app.Activity;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;

/** The look shared by the pages behind the home screen. */
abstract class Page extends Activity {
    LinearLayout body;
    static final int MINT=0xff91f2df,WHITE=0xfff4f7ff,SOFT=0xffc7d2ea;
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    void add(View v,int top){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(top);body.addView(v,p);
    }
    TextView label(String text,int size,int color,int gap){
        TextView l=new TextView(this);l.setText(text);l.setTextSize(size);l.setTextColor(color);
        l.setLineSpacing(dp(3),1f);if(size>=18)l.setTypeface(Typeface.create("sans-serif-medium",0));
        add(l,gap);return l;
    }
    Button button(String text,View.OnClickListener f){
        Button b=new Button(this);b.setAllCaps(false);b.setText(text);b.setTextColor(WHITE);b.setTextSize(16);
        b.setMinHeight(dp(52));b.setPadding(dp(14),dp(10),dp(14),dp(10));b.setFilterTouchesWhenObscured(true);
        GradientDrawable d=new GradientDrawable();d.setCornerRadius(dp(18));d.setColor(0xff202b43);d.setStroke(dp(1),0x444f9ceb);
        b.setBackgroundTintList(null);b.setBackground(d);Motion.press(b);b.setOnClickListener(f);add(b,12);return b;
    }
    void page(String title){
        if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
        ScrollView scroll=new ScrollView(this);
        scroll.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff1b1b36,0xff0b1021,0xff0e1d30}));
        body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);scroll.addView(body,new ScrollView.LayoutParams(-1,-2));
        scroll.setOnApplyWindowInsetsListener((v,i)->{
            Insets ins=Build.VERSION.SDK_INT>=30?i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime()):i.getSystemWindowInsets();
            int pad=Math.max(dp(22),(v.getWidth()-dp(500))/2);
            body.setPadding(pad+ins.left,ins.top+dp(20),pad+ins.right,ins.bottom+dp(28));return i;});
        TextView back=label("‹   Back",16,MINT,0);back.setMinHeight(dp(48));back.setGravity(Gravity.CENTER_VERTICAL);back.setOnClickListener(v->finish());
        label(title,28,WHITE,18);
        // The first insets arrive before the page has a width to limit.
        scroll.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(r-l!=or-ol)v.post(v::requestApplyInsets);});
        setContentView(scroll);
    }
}
