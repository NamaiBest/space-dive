// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;

/** Home: start, status and settings. It can be closed while Space Dive is on. */
public final class MainActivity extends Activity {
    private static final int WHITE=0xfff6f7ff, SOFT=0xffbbc4dc, MUTED=0xffa4aecb;
    private static final int LILAC=0xffc2baff, MINT=0xff84efdc, AMBER=0xffffd397;
    private static final int MATCH=ViewGroup.LayoutParams.MATCH_PARENT, FIT=ViewGroup.LayoutParams.WRAP_CONTENT;
    private static final Typeface MEDIUM=Typeface.create("sans-serif-medium",Typeface.NORMAL);
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Runnable refresh=new Runnable(){
        @Override public void run(){render();main.postDelayed(this,700);}
    };
    private LinearLayout page,hero,result,ideas;
    private TextView badge,state,detail,last;
    private Button enable,pause,account,lessons;
    private View pauseLine;
    private Orb orb;
    private int oldMode=-1;

    private int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private LinearLayout group(int orientation){
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(orientation);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
    private void add(LinearLayout parent,View v,int gap){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(MATCH,FIT);
        p.topMargin=dp(gap);
        parent.addView(v,p);
    }
    private GradientDrawable panel(int radius,int edge,int... colors){
        GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,colors);
        g.setCornerRadius(dp(radius));
        if(edge!=0)g.setStroke(dp(1),edge);
        return g;
    }
    private TextView text(String message,int size,int color,boolean medium){
        TextView t=new TextView(this);
        t.setText(message);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        t.setIncludeFontPadding(false);
        t.setLineSpacing(dp(3),1);
        if(medium)t.setTypeface(MEDIUM);
        return t;
    }
    private LinearLayout section(String title){
        TextView label=text(title,14,MUTED,true);
        label.setPadding(dp(4),0,0,0);
        add(page,label,30);
        LinearLayout rows=group(LinearLayout.VERTICAL);
        rows.setBackground(panel(20,0x18becaff,0x801e2742,0x801a2440));
        rows.setClipToOutline(true);
        rows.setTag(label);
        add(page,rows,10);
        return rows;
    }
    private View divider(LinearLayout rows,int left){
        View d=new View(this);
        d.setBackgroundColor(0x22c6ceef);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(MATCH,Math.max(1,dp(1)/2));
        p.leftMargin=dp(left);
        p.rightMargin=dp(18);
        rows.addView(d,p);
        return d;
    }
    private Button button(String message,View.OnClickListener click){
        Button b=new Button(this);
        b.setFilterTouchesWhenObscured(true);
        b.setText(message);
        b.setTextSize(16);
        b.setTextColor(WHITE);
        b.setTypeface(MEDIUM);
        b.setAllCaps(false);
        b.setLetterSpacing(0);
        b.setIncludeFontPadding(false);
        b.setMinimumWidth(0);
        b.setMinWidth(0);
        Motion.press(b);
        b.setBackgroundTintList(null);
        b.setOnClickListener(click);
        b.setMinHeight(dp(54));
        b.setMinimumHeight(dp(54));
        return b;
    }
    private void style(Button b,boolean primary){
        GradientDrawable g=primary?panel(17,0,0xffc3bbff,0xffa6d5ff,0xff87ede7)
                :panel(17,0x47c1ceff,0x352f426b,0x352f426b);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x40ffffff),g,null));
        b.setGravity(Gravity.CENTER);
        b.setTextColor(primary?0xff0e1831:WHITE);
        b.setPadding(dp(10),dp(12),dp(10),dp(12));
    }
    private Button row(LinearLayout rows,String title,String glyph,View.OnClickListener click){
        Button b=button(title,click);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x26c3caff),null,
                new android.graphics.drawable.ColorDrawable(Color.WHITE)));
        b.setCompoundDrawables(new Glyph(glyph),null,new Glyph("next"),null);
        b.setCompoundDrawablePadding(dp(12));
        // A row as wide as the page only ripples. Shrinking it would move the whole list.
        b.setStateListAnimator(null);
        b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        b.setPadding(dp(17),dp(13),dp(13),dp(13));
        add(rows,b,0);
        return b;
    }

    @Override protected void onCreate(Bundle saved){
        super.onCreate(saved);
        SkydiveActivity.installShortcut(this);
        if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
        else getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                |View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        ScrollView scroll=new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xff28254e,0xff10162b,0xff0b1222,0xff102539}));
        page=group(LinearLayout.VERTICAL);
        page.setGravity(Gravity.TOP|Gravity.START);
        scroll.addView(page,new ScrollView.LayoutParams(MATCH,FIT));
        scroll.setOnApplyWindowInsetsListener((v,ins)->{
            Insets bars=Build.VERSION.SDK_INT>=30?
                    ins.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()):ins.getSystemWindowInsets();
            int w=v.getWidth()-bars.left-bars.right;
            int side=Math.max(dp(w<dp(360)?16:22),(w-dp(500))/2);
            page.setPadding(bars.left+side,bars.top+dp(20),bars.right+side,bars.bottom+dp(24));
            return ins;
        });
        scroll.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(r-l!=or-ol)v.requestApplyInsets();});

        LinearLayout top=group(LinearLayout.HORIZONTAL);
        HaloMark mark=new HaloMark(this);
        top.addView(mark,new LinearLayout.LayoutParams(dp(28),dp(28)));
        TextView brand=text("Space Dive",19,WHITE,true);
        brand.setPadding(dp(10),0,0,0);
        top.addView(brand,new LinearLayout.LayoutParams(0,FIT,1));
        badge=text("",13,MINT,true);
        badge.setPadding(dp(12),dp(7),dp(12),dp(7));
        badge.setCompoundDrawablePadding(dp(7));
        badge.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        top.addView(badge);
        add(page,top,0);

        state=text("",30,WHITE,true);
        state.setLetterSpacing(-.02f);
        add(page,state,34);
        detail=text("",16,SOFT,false);
        add(page,detail,10);

        hero=group(LinearLayout.VERTICAL);
        hero.setGravity(Gravity.CENTER_HORIZONTAL);
        orb=new Orb();
        hero.addView(orb,new LinearLayout.LayoutParams(dp(172),dp(172)));
        TextView start=text("Start",17,WHITE,true);
        start.setGravity(Gravity.CENTER);start.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        hero.addView(start,new LinearLayout.LayoutParams(FIT,FIT));
        add(page,hero,22);
        enable=button("",v->configure());
        style(enable,true);
        add(page,enable,24);

        result=section("Last result");
        last=text("",15,SOFT,false);
        last.setPadding(dp(18),dp(16),dp(18),dp(16));
        last.setTextIsSelectable(true);
        add(result,last,0);

        ideas=section("Try saying");
        String[] say={"Open LinkedIn and look for design jobs","Set an alarm for 7 tomorrow morning","Reply to Asha that I’m on my way","Turn on the torch"};
        for(int i=0;i<say.length;i++){
            if(i>0)divider(ideas,18);
            TextView t=text("“"+say[i]+"”",15,SOFT,false);
            t.setPadding(dp(18),dp(14),dp(18),dp(14));
            add(ideas,t,0);
        }

        LinearLayout more=section("Settings");
        account=row(more,"ChatGPT or Claude","screen",v->startActivity(new Intent(this,ScreenSettings.class)));
        divider(more,52);
        lessons=row(more,"Improvement file","draft",v->startActivity(new Intent(this,LessonsActivity.class)));
        divider(more,52);
        row(more,"App permissions","shield",v->{
            try {startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}
            catch(RuntimeException e){PhoneExecutor.toast(this,"Open Settings, Apps, Space Dive, Permissions.");}
        });
        divider(more,52);
        row(more,"Accessibility access","access",v->showSettings());
        pauseLine=divider(more,52);
        pause=row(more,"Pause Space Dive","pause",v->configure());
        setContentView(scroll);
        render();
    }

    private void configure(){
        if(!ChatLinkService.available())SkydiveActivity.launch(this);
        else{ChatLinkService.pauseLink(ChatLinkService.enabled());render();}
    }
    private void showSettings(){
        try{startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));}
        catch(RuntimeException e){PhoneExecutor.toast(this,"Open Settings, Accessibility, Installed apps.");}
    }

    private void status(String title,int color){
        badge.setText(title);badge.setTextColor(color);
        badge.setBackground(panel(22,(color&0xffffff)|0x33000000,(color&0xffffff)|0x14000000,(color&0xffffff)|0x0e000000));
        GradientDrawable dot=new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);dot.setColor(color);dot.setBounds(0,0,dp(7),dp(7));
        badge.setCompoundDrawables(dot,null,null,null);
    }
    /** A row title with its current value underneath. */
    private CharSequence valued(String title,String value){
        android.text.SpannableString t=new android.text.SpannableString(title+"\n"+value);
        t.setSpan(new android.text.style.RelativeSizeSpan(.85f),title.length()+1,t.length(),0);
        t.setSpan(new android.text.style.ForegroundColorSpan(MUTED),title.length()+1,t.length(),0);
        t.setSpan(new android.text.style.TypefaceSpan("sans-serif"),title.length()+1,t.length(),0);
        return t;
    }
    private void render(){
        boolean bound=ChatLinkService.available(),on=ChatLinkService.enabled();
        int mode=!bound?1:!on?2:3;
        if(mode!=oldMode){
            oldMode=mode;
            if(mode==1){
                status("Not set up",LILAC);state.setText("Welcome to Space Dive");
                detail.setText("Use your phone by voice. Setup takes about a minute.");
                enable.setText("Set up");
            }else if(mode==2){
                status("Paused",AMBER);state.setText("Space Dive is paused");
                detail.setText("It won’t listen or use your phone until you resume.");
                enable.setText("Resume");
            }else{
                status("On",MINT);state.setText("Your phone, by voice");
                detail.setText("Ask for anything you’d do by hand.");
            }
            hero.setVisibility(mode==3?View.VISIBLE:View.GONE);
            enable.setVisibility(mode==3?View.GONE:View.VISIBLE);
            pause.setVisibility(mode==3?View.VISIBLE:View.GONE);
            pauseLine.setVisibility(pause.getVisibility());
        }
        String heard=ScreenEngine.recent();heard=heard==null?"":heard;
        if(!heard.contentEquals(last.getText()))last.setText(heard);
        ((View)result.getTag()).setVisibility(heard.isEmpty()?View.GONE:View.VISIBLE);
        result.setVisibility(heard.isEmpty()?View.GONE:View.VISIBLE);
    }
    @Override protected void onResume(){
        super.onResume();refresh.run();
        account.setText(valued("ChatGPT or Claude",Planner.name(this)+(Planner.ready(this)?" connected":" not connected")));
        int n=LessonBook.get(this).learned();
        lessons.setText(valued("Improvement file",!LessonBook.on(this)?"Off":n==0?"Learns from mistakes":n==1?"1 lesson":n+" lessons"));
    }
    @Override protected void onPause(){
        main.removeCallbacks(refresh);super.onPause();
    }

    /** The one main control: a phone in a ring of light. */
    private final class Orb extends View {
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Matrix turn=new Matrix();
        private final SweepGradient ring=new SweepGradient(0,0,new int[]{0xffc3bbff,0xff87ede7,0xff7db4ff,0xffefa8ff,0xffc3bbff},null);
        private final RadialGradient bloom=new RadialGradient(0,0,86,new int[]{0x00000000,0x00a6d5ff,0x4aa6d5ff,0x00a6d5ff},new float[]{0,.62f,.76f,1},Shader.TileMode.CLAMP);
        private final LinearGradient face=new LinearGradient(-40,-60,40,60,0xff2b3560,0xff151d38,Shader.TileMode.CLAMP);
        Orb(){
            super(MainActivity.this);
            setContentDescription("Start");setClickable(true);setFocusable(true);Motion.press(this);
            setOnClickListener(v->{performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);SkydiveActivity.launch(MainActivity.this);});
        }
        @Override public void onInitializeAccessibilityNodeInfo(android.view.accessibility.AccessibilityNodeInfo i){super.onInitializeAccessibilityNodeInfo(i);i.setClassName("android.widget.Button");}
        @Override protected void drawableStateChanged(){super.drawableStateChanged();invalidate();}
        @Override protected void onDraw(Canvas c){
            boolean move=android.animation.ValueAnimator.areAnimatorsEnabled()&&hasWindowFocus();
            float s=getWidth()/172f;long t=move?SystemClock.uptimeMillis():0;
            c.translate(getWidth()/2f,getHeight()/2f);c.scale(s,s);
            p.setStyle(Paint.Style.FILL);p.setShader(bloom);p.setAlpha(215);c.drawCircle(0,0,86,p);
            p.setAlpha(255);p.setShader(face);c.drawCircle(0,0,60,p);
            turn.setRotate(t%14000L*(360f/14000));ring.setLocalMatrix(turn);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(isFocused()?5:3);p.setShader(ring);c.drawCircle(0,0,60,p);
            p.setShader(null);p.setColor(WHITE);p.setStrokeWidth(3);p.setStrokeCap(Paint.Cap.ROUND);
            c.drawRoundRect(-18,-31,18,31,8,8,p);
            float[] h={4,9,13,9,4};for(int i=0;i<5;i++){float x=(i-2)*5.2f;c.drawLine(x,-h[i]*.72f,x,h[i]*.72f,p);}
            if(move)postInvalidateDelayed(33);
        }
        @Override public void onWindowFocusChanged(boolean f){super.onWindowFocusChanged(f);invalidate();}
    }

    private final class Glyph extends Drawable {
        private final String name;
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path=new Path();
        Glyph(String name){
            this.name=name;setBounds(0,0,dp(23),dp(23));
            p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
            p.setColor(name.equals("next")?MUTED:LILAC);p.setStrokeWidth(1.65f);
        }
        @Override public void draw(Canvas c){
            c.save();c.translate(getBounds().left,getBounds().top);c.scale(getBounds().width()/24f,getBounds().height()/24f);
            path.reset();
            switch(name){
                case "pause":
                    c.drawCircle(12,12,9.5f,p);c.drawLine(9.7f,8.7f,9.7f,15.3f,p);c.drawLine(14.3f,8.7f,14.3f,15.3f,p);break;
                case "skydive":
                    for(int i=0;i<5;i++){
                        float h=new float[]{3,7,10,6,3}[i];c.drawLine(3+4.5f*i,12-h,3+4.5f*i,12+h,p);
                    }
                    break;
                case "screen":
                    c.drawRoundRect(5,2.5f,19,21.5f,3,3,p);
                    c.drawLine(10,18.5f,14,18.5f,p);
                    c.drawLine(9,9.5f,15,9.5f,p);c.drawLine(12,6.5f,12,12.5f,p);break;
                case "message":
                    path.moveTo(7,19);path.lineTo(3,21);path.lineTo(4.3f,16);
                    path.cubicTo(-1,5,14,-2,20,7);path.cubicTo(25,15,16,24,7,19);path.close();
                    c.drawLine(8,10,16,10,p);c.drawLine(8,14,13,14,p);break;
                case "test":
                    path.moveTo(2.5f,10);path.lineTo(21,3);path.lineTo(14.5f,21);path.lineTo(10,14);
                    path.close();c.drawLine(10,14,20,4,p);break;
                case "draft":
                    c.drawRoundRect(5,2.5f,19,21.5f,2,2,p);
                    c.drawLine(8.5f,8,15.5f,8,p);c.drawLine(8.5f,12,15.5f,12,p);c.drawLine(8.5f,16,13,16,p);break;
                case "shield":
                    path.moveTo(12,2);path.lineTo(20,5.5f);path.lineTo(20,10);
                    path.quadTo(20,18,12,22);path.quadTo(4,18,4,10);path.lineTo(4,5.5f);path.close();
                    path.moveTo(8.5f,11.5f);path.lineTo(11,14);path.lineTo(15.5f,9.5f);break;
                case "access":
                    c.drawCircle(12,4.5f,2,p);c.drawLine(4,8.5f,20,8.5f,p);c.drawLine(12,9,12,14,p);
                    path.moveTo(7.5f,21);path.lineTo(12,14);path.lineTo(16.5f,21);break;
                case "next":
                    path.moveTo(10,7);path.lineTo(15,12);path.lineTo(10,17);break;
            }
            c.drawPath(path,p);c.restore();
        }
        @Override public void setAlpha(int a){p.setAlpha(a);invalidateSelf();}
        @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);invalidateSelf();}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
}
