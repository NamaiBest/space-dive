// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.Manifest;
import android.app.Activity;
import android.app.KeyguardManager;
import android.content.ClipData;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.Size;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Preview and hand-off only. The person always presses Send in WhatsApp. */
public final class PhotoActivity extends Activity {
    private static final int ACCESS=81, PICK_IMAGE=82, PICK_NUMBER=83, SETTINGS=84;
    private static final String IMAGE=Build.VERSION.SDK_INT>=33 ?
            Manifest.permission.READ_MEDIA_IMAGES : Manifest.permission.READ_EXTERNAL_STORAGE;
    private static final int WHITE=0xfff7f8ff, MUTED=0xffc5cce5, MINT=0xff91ecdf;
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private String name;
    private Uri image;
    private LinearLayout page;
    private ScrollView scroll;
    private int generation;
    private boolean busy, pendingPermission;
    private int dp(int v){return Math.round(getResources().getDisplayMetrics().density*v);}
    private boolean granted(String p){return checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED;}
    private boolean unlocked(){return !getSystemService(KeyguardManager.class).isKeyguardLocked();}
    private boolean active(){return !isFinishing()&&!isDestroyed();}
    private void add(View view,int margin,int height){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,height);
        p.topMargin=dp(margin);page.addView(view,p);
    }
    private TextView label(String text,int size,int color,int gap){
        TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(color);
        t.setLineSpacing(dp(2),1);t.setGravity(Gravity.START);
        if(size>=20)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        add(t,gap,-2);return t;
    }
    private void button(String text,boolean primary,View.OnClickListener click){
        Button b=new Button(this);b.setText(text);b.setTextSize(16);b.setAllCaps(false);
        b.setTextColor(primary?0xff0b1831:WHITE);b.setPadding(dp(14),dp(11),dp(14),dp(11));
        b.setMinHeight(dp(52));b.setGravity(Gravity.CENTER);Motion.press(b);b.setFilterTouchesWhenObscured(true);
        GradientDrawable shape=new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
            primary?new int[]{0xffc8c2ff,0xff95e9e1}:new int[]{0xff222e4b,0xff1a2941});
        shape.setCornerRadius(dp(17));shape.setStroke(dp(1),0x459cbde8);b.setBackgroundTintList(null);
        b.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(0x27ffffff),shape,null));
        b.setOnClickListener(v->{if(active()&&!busy&&hasWindowFocus()&&unlocked())click.onClick(v);});
        add(b,10,-2);
    }
    private void header(String title,String hint){
        page.removeAllViews();scroll.scrollTo(0,0);
        label("WhatsApp",14,MINT,0);
        label(title,26,WHITE,10);label(hint,15,MUTED,7);
    }
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        name=getIntent().getStringExtra("name");
        PhoneAction a=PhoneAction.parse("HALO PHOTO "+name);
        if(name==null || a==null || !"PHOTO".equals(a.kind) || !a.value.equals(name) || !unlocked()){finish();return;}
        if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
        scroll=new ScrollView(this);scroll.setFillViewport(true);
        scroll.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xff26264e,0xff0b1225,0xff102337}));
        page=new LinearLayout(this);page.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(page,new ScrollView.LayoutParams(-1,-2));
        scroll.setOnApplyWindowInsetsListener((v,i)->{
            Insets x=Build.VERSION.SDK_INT>=30?i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()):i.getSystemWindowInsets();
            int side=Math.max(dp(22),(v.getWidth()-dp(460))/2);
            page.setPadding(side+x.left,x.top+dp(26),side+x.right,x.bottom+dp(22));return i;
        });
        scroll.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(r-l!=or-ol)v.post(v::requestApplyInsets);});
        setContentView(scroll);
        if(state!=null){
            String saved=state.getString("image");
            if(saved!=null)image=Uri.parse(saved);
            pendingPermission=state.getBoolean("asking");
        }
        header("Photo for "+name,"Allow photos and contacts to find your latest photo and the right person. You can also choose them yourself.");
        if(pendingPermission)return;
        ArrayList<String> ask=new ArrayList<>();
        if(!granted(IMAGE)){
            ask.add(IMAGE);
            if(Build.VERSION.SDK_INT>=34)ask.add(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED);
        }
        if(!granted(Manifest.permission.READ_CONTACTS))ask.add(Manifest.permission.READ_CONTACTS);
        if(!ask.isEmpty() && state==null && !getSharedPreferences("photo",MODE_PRIVATE).getBoolean("asked",false)){
            pendingPermission=true;
            getSharedPreferences("photo",MODE_PRIVATE).edit().putBoolean("asked",true).apply();
            requestPermissions(ask.toArray(new String[0]),ACCESS);
        }else load();
    }
    @Override public void onRequestPermissionsResult(int code,String[] perms,int[] results){
        super.onRequestPermissionsResult(code,perms,results);
        if(code==ACCESS && active()){pendingPermission=false;load();}
    }
    @Override protected void onSaveInstanceState(Bundle o){
        super.onSaveInstanceState(o);
        if(image!=null)o.putString("image",image.toString());
        o.putBoolean("asking",pendingPermission);
    }
    @Override protected void onDestroy(){generation++;io.shutdownNow();super.onDestroy();}
    private void load(){
        if(!active()||!unlocked()){finish();return;}
        final int ticket=++generation;
        final Uri selected=image;
        final boolean full=granted(IMAGE);
        busy=true;
        header("Photo for "+name,"Finding your latest photo and matching contacts…");
        io.execute(()->{
            Uri u=selected;
            Bitmap thumb=null;
            try{
                if(u==null && full)u=LatestImage.find(this);
                if(u!=null && "content".equals(u.getScheme())){
                    String type=getContentResolver().getType(u);
                    if(type!=null && type.startsWith("image/"))
                        thumb=getContentResolver().loadThumbnail(u,new Size(720,720),null);
                }
            }catch(Exception inaccessible){thumb=null;}
            final Uri ready=thumb==null?null:u;
            final Bitmap preview=thumb;
            final List<PhotoContacts.Match> people=PhotoContacts.find(this,name);
            runOnUiThread(()->{
                if(!active()||ticket!=generation)return;
                busy=false;image=ready;
                if(image==null){
                    header("Choose a photo",full?"No readable Gallery image was found. Choose the image to share.":
                        "To find the newest image, allow access to all photos. You can also choose one yourself.");
                    button("Choose a photo",true,v->pickImage());settings();cancel();return;
                }
                header(people.size()>1?"Which "+name+"?":"Photo for "+name,
                    people.size()>1?"Choose the right number to open this image in WhatsApp.":"Review the image and recipient. Send from WhatsApp when ready.");
                ImageView photo=new ImageView(this);photo.setImageBitmap(preview);
                photo.setScaleType(ImageView.ScaleType.FIT_CENTER);
                photo.setContentDescription("Selected photo preview");
                GradientDrawable bg=new GradientDrawable();bg.setCornerRadius(dp(18));bg.setColor(0xff090f21);
                photo.setBackground(bg);photo.setClipToOutline(true);add(photo,14,dp(164));
                label("WHATSAPP RECIPIENT",12,MINT,18).setLetterSpacing(.11f);
                for(PhotoContacts.Match p:people){
                    String end=p.digits.substring(p.digits.length()-4);
                    button(p.name+"  ·  "+end,people.size()==1,v->share(p));
                }
                if(people.isEmpty()){
                    label("No unique contact is available. Pick a number from Contacts or choose a recipient in WhatsApp.",15,MUTED,9);
                    button("Choose in WhatsApp",true,v->share(null));
                }
                button("Pick a contact",false,v->pickContact());
                button("Change photo",false,v->pickImage());
                if(!full || !granted(Manifest.permission.READ_CONTACTS))settings();
                cancel();
            });
        });
    }
    private void settings(){button("Manage permissions",false,v->{
        try{startActivityForResult(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())),SETTINGS);}
        catch(RuntimeException e){PhoneExecutor.toast(this,"Open Settings, Apps, Space Dive, Permissions.");}
    });}
    private void cancel(){button("Cancel",false,v->finish());}
    private void pickImage(){
        try{
            Intent i=Build.VERSION.SDK_INT>=33 ? new Intent(MediaStore.ACTION_PICK_IMAGES) :
                    new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(i.setType("image/*"),PICK_IMAGE);
        }catch(RuntimeException unavailable){PhoneExecutor.toast(this,"No photo picker is available.");}
    }
    private void pickContact(){
        try{startActivityForResult(new Intent(Intent.ACTION_PICK,Phone.CONTENT_URI),PICK_NUMBER);}
        catch(RuntimeException unavailable){PhoneExecutor.toast(this,"No contacts picker is available.");}
    }
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(!active())return;
        if(code==SETTINGS){load();return;}
        if(result!=RESULT_OK || data==null || data.getData()==null)return;
        Uri u=data.getData();
        if(!"content".equals(u.getScheme()))return;
        if(code==PICK_IMAGE){image=u;load();return;}
        if(code!=PICK_NUMBER || image==null)return;
        try(Cursor c=getContentResolver().query(u,new String[]{Phone.DISPLAY_NAME,Phone.NUMBER,Phone.NORMALIZED_NUMBER},null,null,null)){
            if(c!=null && c.moveToFirst()){
                String digits=PhotoContacts.number(c.getString(1),c.getString(2),PhotoContacts.country(this));
                if(digits!=null){
                    PhotoContacts.Match p=new PhotoContacts.Match(c.getString(0),digits);
                    header("Review recipient","Check the number for the photo you selected.");
                    button(p.name+"  ·  "+digits.substring(digits.length()-4),true,v->share(p));
                    button("Back to photo",false,v->load());cancel();return;
                }
            }
        }catch(RuntimeException unavailable){}
        PhoneExecutor.toast(this,"Choose a contact with a complete international phone number.");
    }
    private void share(PhotoContacts.Match recipient){
        if(image==null || !unlocked() || busy || !hasWindowFocus())return;
        busy=true;
        try{
            String mime=getContentResolver().getType(image);
            if(mime==null || !mime.startsWith("image/"))throw new IllegalStateException();
            Intent i=new Intent(Intent.ACTION_SEND).setPackage("com.whatsapp").setType(mime)
                .putExtra(Intent.EXTRA_STREAM,image).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            i.setClipData(ClipData.newUri(getContentResolver(),"Photo",image));
            // Some WhatsApp releases ignore the recipient hint and show their picker.
            if(recipient!=null)i.putExtra("jid",recipient.digits+"@s.whatsapp.net");
            startActivity(i);finish();
        }catch(RuntimeException e){
            busy=false;PhoneExecutor.toast(this,"Could not open this photo in WhatsApp. Check the app and photo access.");
        }
    }
}
