// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.List;

public final class ScreenSettings extends Page {
    private Button chatgpt,claude,login,get,model;
    private EditText secret,voiceKey;
    private TextView info,note,sent,state,sound,voiceNote,voiceInfo;
    private LinearLayout models,voice;
    private Button voiceUse,voiceGet;
    private boolean busy,entering;
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("screen",MODE_PRIVATE);}
    private Button half(LinearLayout track,String name,boolean toClaude){
        Button b=Glass.button(this,name,v->choose(toClaude));b.setMinHeight(dp(48));b.setMinimumHeight(dp(48));b.setPadding(dp(8),dp(10),dp(8),dp(10));
        track.addView(b,new LinearLayout.LayoutParams(0,-2,1));return b;
    }
    private static void mark(Button b,boolean on){
        GradientDrawable g=new GradientDrawable();g.setCornerRadius(Glass.dp(b.getContext(),24));g.setColor(on?0xfff3f5f8:0);
        b.setBackground(Glass.ripple(g));b.setTextColor(on?Glass.INK:Glass.SOFT);b.setSelected(on);
    }
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        page("Account");
        label("Space Dive plans each task with your own account.",16,Glass.SOFT,10);
        LinearLayout track=new LinearLayout(this);track.setPadding(dp(4),dp(4),dp(4),dp(4));track.setBackground(new Glass.Pane(track,28,22));add(track,24);
        chatgpt=half(track,"ChatGPT",false);claude=half(track,"Claude",true);
        LinearLayout card=group(null);card.setPadding(dp(18),dp(18),dp(18),dp(18));
        this.state=Glass.text(this,"",17,Glass.TEXT,true);this.state.setCompoundDrawablePadding(dp(9));Glass.add(card,this.state,0);
        note=Glass.text(this,"",14.5f,Glass.SOFT,false);Glass.add(card,note,10);
        secret=Glass.field(this,"Claude API key",android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        secret.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE|android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);Glass.add(card,secret,16);
        info=Glass.text(this,"",14.5f,Glass.TEXT,false);info.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);Glass.add(card,info,12);
        login=Glass.primary(this,"",v->login());Glass.add(card,login,16);
        get=Glass.plain(this,"Get a Claude API key",v->{
            try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://platform.claude.com")));}
            catch(RuntimeException e){say("Open platform.claude.com in your browser.");}});Glass.add(card,get,6);
        models=group("Model");
        model=Glass.row(models,"",new Icon(this,"model"),new Icon(this,"more").tint(Glass.FAINT),v->loadModels());
        voice=group("Voice");voice.setPadding(dp(18),dp(18),dp(18),dp(18));
        voiceNote=Glass.text(this,"",14.5f,Glass.SOFT,false);Glass.add(voice,voiceNote,0);
        voiceKey=Glass.field(this,"OpenAI API key",android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        voiceKey.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE|android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);Glass.add(voice,voiceKey,16);
        voiceInfo=Glass.text(this,"",14.5f,Glass.TEXT,false);voiceInfo.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);Glass.add(voice,voiceInfo,12);
        voiceUse=Glass.button(this,"",v->voice());Glass.add(voice,voiceUse,16);
        voiceGet=Glass.plain(this,"Get an OpenAI API key",v->{
            try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://platform.openai.com/api-keys")));}
            catch(RuntimeException e){tell("Open platform.openai.com in your browser.");}});Glass.add(voice,voiceGet,6);
        LinearLayout list=group("Your privacy");
        String[] icons={"mic","phone","send","hidden","lessons","shield","bank"};int n=0;
        for(String line:new String[]{
            "Listening. Starts when you tap Start or hold the power button, if you set that up. Ends when you tap stop, lock your phone, or make no request for 30 minutes. It pauses while media plays or during a call. The microphone button in the pill mutes it.",
            "Sound.",
            "Sent.",
            "Never sent. Passwords, screenshots, notifications, your home screen and your list of apps. Codes and long numbers are masked when recognised.",
            "Improvement file. Notes about mistakes stay on this phone, without what was said, typed or shown. Lessons that match a task are sent with it. Nobody else gets the file unless you share it.",
            "Always your decision. Space Dive asks for your tap before it sends, posts, pays, books or deletes. It can miss an unusual button, so watch the screen. You enter passwords, codes and card numbers yourself.",
            "Off limits. Space Dive can open the banking, payment and password apps it knows, but doesn’t read or use them."}){
            if(n>0)Glass.divider(list,53);
            LinearLayout item=new LinearLayout(this);item.setPadding(dp(16),dp(15),dp(18),dp(16));
            ImageView icon=new ImageView(this);icon.setImageDrawable(new Icon(this,icons[n++]));item.addView(icon,new LinearLayout.LayoutParams(dp(23),dp(23)));
            TextView t=Glass.text(this,"",14.5f,Glass.SOFT,false);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMarginStart(dp(14));p.topMargin=dp(2);item.addView(t,p);
            Glass.add(list,item,0);
            if(line.equals("Sent."))sent=t;else if(line.equals("Sound."))sound=t;else privacy(t,line);
        }
        String version="";try{version=getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(android.content.pm.PackageManager.NameNotFoundException ignored){}
        label("Space Dive "+version,13,Glass.FAINT,24).setGravity(android.view.Gravity.CENTER);
    }
    /** The first sentence is the heading. */
    private static void privacy(TextView t,String line){
        int end=line.indexOf('.');String head=line.substring(0,end),rest=line.substring(end+1).trim();
        android.text.SpannableString x=new android.text.SpannableString(head+"\n"+rest);
        x.setSpan(new android.text.style.ForegroundColorSpan(Glass.TEXT),0,end,0);x.setSpan(new android.text.style.TypefaceSpan("sans-serif-medium"),0,end,0);t.setText(x);
    }
    private void tell(String words){voiceInfo.setText(words);voiceInfo.setVisibility(words.isEmpty()?View.GONE:View.VISIBLE);}
    /** The first tap shows where the key goes. The next one checks and keeps it. */
    private void voice(){
        if(busy)return;
        if(Voice.saved(this)){halt();Voice.disconnect(this);tell("Removed. Your phone turns speech into text again.");render();return;}
        if(!entering){entering=true;tell("");render();voiceKey.requestFocus();return;}
        String key=voiceKey.getText().toString().trim();
        if(key.isEmpty()){tell("Paste your API key first.");return;}
        busy=true;tell("Checking your key…");Context app=getApplicationContext();
        new Thread(()->{
            String said;
            try{Voice.connect(app,key);said="OpenAI’s voice model is on.";}
            catch(HaloPlanner.Trouble e){said=e.getMessage();}
            catch(Exception e){said="Couldn’t check the key. Check your connection and try again.";}
            String result=said;
            runOnUiThread(()->{busy=false;if(isDestroyed())return;if(Voice.saved(this)){halt();entering=false;voiceKey.setText("");}tell(result);render();});
        },"Halo-voice-key").start();
    }
    private void say(String words){info.setText(words);info.setVisibility(words.isEmpty()?View.GONE:View.VISIBLE);}
    /** A task already running stops, so nothing goes to an account the person just switched away from. */
    private void halt(){if(ChatLinkService.available())ChatLinkService.instance().screen.cancel();}
    private void choose(boolean toClaude){
        if(busy||toClaude==Planner.claude(this))return;
        halt();secret.setText("");voiceKey.setText("");entering=false;say("");tell("");Planner.choose(this,toClaude);render();
    }
    private void login(){
        if(busy)return;
        if(Planner.ready(this)){
            halt();prefs(this).edit().remove(Planner.model(this)).apply();
            if(Planner.claude(this))Claude.disconnect(this);else PlanAuth.disconnect(this);
            say("Disconnected.");render();return;
        }
        if(!Planner.claude(this)){
            say("Finish signing in using your browser.");
            PlanAuth.start(this,s->{if(!isDestroyed()){say(s);render();}});return;
        }
        String key=secret.getText().toString().trim();
        if(key.isEmpty()){say("Paste your API key first.");return;}
        busy=true;say("Checking your key…");Context app=getApplicationContext();
        new Thread(()->{
            String said;
            try{Claude.connect(app,key);said="Claude is connected.";}
            catch(HaloPlanner.Trouble e){said=e.getMessage();}
            catch(Exception e){said="Couldn’t check the key. Check your connection and try again.";}
            String result=said;
            runOnUiThread(()->{busy=false;if(isDestroyed())return;if(Claude.connected(this))secret.setText("");say(result);render();});
        },"Halo-key").start();
    }
    private void loadModels(){
        if(busy)return;
        String where=Planner.model(this);busy=true;
        model.setText(Glass.two("Model","Loading…",Glass.SOFT));
        new Thread(()->{
            List<Models.Item> found=null;String trouble=null;
            try{found=HaloPlanner.models(this);}
            catch(HaloPlanner.Trouble e){trouble=e.getMessage();}
            catch(Exception e){trouble="Couldn’t load models. Check your connection and try again.";}
            List<Models.Item> m=found;String why=trouble;
            runOnUiThread(()->{
                busy=false;if(isDestroyed()||isFinishing())return;
                render();say(why==null?"":why);
                if(m!=null&&where.equals(Planner.model(this)))pick(where,m);
            });
        },"Halo-models").start();
    }
    private void pick(String where,List<Models.Item> all){
        Sheet s=new Sheet(this,"Choose a model",Planner.claude(this)?"These come from your Claude account. Anthropic charges your key for what you use.":"These come with your ChatGPT plan.");
        choices(s.body,all,prefs(this).getString(where,""),id->{
            s.close();SharedPreferences.Editor e=prefs(this).edit();if(id.isEmpty())e.remove(where);else e.putString(where,id);e.apply();render();});
        s.show();
    }
    /** The recommended one first, then the current ones. Older ones open on a tap. */
    void choices(LinearLayout body,List<Models.Item> all,String chosen,java.util.function.Consumer<String> then){
        boolean c=Planner.claude(this);String standard=c?Claude.STANDARD:"";
        LinearLayout now=Glass.stack(this),old=Glass.stack(this);
        for(LinearLayout l:new LinearLayout[]{now,old}){GradientDrawable g=new GradientDrawable();g.setCornerRadius(dp(22));g.setColor(0x14ffffff);l.setBackground(g);l.setClipToOutline(true);}
        choice(now,c?Models.pretty(standard):"Automatic",c?"Recommended":"Recommended for your plan",chosen.isEmpty()||chosen.equals(standard),()->then.accept(""));
        boolean open=false;
        for(Models.Item i:all)if(!i.id.equals(standard)){choice(i.older?old:now,i.name,i.note,i.id.equals(chosen),()->then.accept(i.id));open|=i.older&&i.id.equals(chosen);}
        Glass.add(body,now,18);
        if(old.getChildCount()==0)return;
        Button more=Glass.plain(this,"Show older models",null);
        more.setOnClickListener(v->{more.setVisibility(View.GONE);old.setVisibility(View.VISIBLE);});
        Glass.add(body,more,8);Glass.add(body,old,12);
        more.setVisibility(open?View.GONE:View.VISIBLE);old.setVisibility(open?View.VISIBLE:View.GONE);
    }
    private void choice(LinearLayout rows,String name,String below,boolean on,Runnable act){
        if(rows.getChildCount()>0)Glass.divider(rows,18);
        Button b=Glass.row(rows,below.isEmpty()?name:Glass.two(name,below,Glass.SOFT),null,new Icon(this,on?"chosen":"empty"),v->act.run());
        b.setPadding(dp(18),dp(12),dp(16),dp(12));b.setSelected(on);if(on)b.setTypeface(Glass.MEDIUM);
    }
    private void render(){
        boolean c=Planner.claude(this),ready=Planner.ready(this);
        mark(chatgpt,!c);mark(claude,c);
        state.setText(ready?Planner.name(this)+" is connected":c?"Connect your Claude API key":"Connect your ChatGPT account");
        GradientDrawable dot=new GradientDrawable();dot.setShape(GradientDrawable.OVAL);dot.setColor(ready?Glass.GO:Glass.WAIT);dot.setBounds(0,0,dp(9),dp(9));state.setCompoundDrawablesRelative(dot,null,null,null);
        note.setText(c?"Claude works with an API key from your own Claude Console. Anthropic doesn’t allow a Claude plan sign-in in other apps. Max, Ultra and Team plans include monthly API credit, which you claim on claude.ai in Settings, Billing. Otherwise Anthropic charges the key for what you use. The key is encrypted and stays on this phone."
            :"Space Dive uses your ChatGPT plan. Your sign-in is encrypted and stays on this phone.");
        secret.setVisibility(c&&!ready?View.VISIBLE:View.GONE);get.setVisibility(c&&!ready?View.VISIBLE:View.GONE);
        // Keep a key that is being entered out of screenshots and the recent apps list.
        if(c&&!ready||!c&&entering)getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        login.setText(ready?c?"Remove Claude API key":"Disconnect ChatGPT":c?"Connect Claude":"Connect ChatGPT");dress(ready);
        String id=prefs(this).getString(Planner.model(this),"");
        model.setText(Glass.two(id.isEmpty()?c?Models.pretty(Claude.STANDARD):"Automatic":Models.pretty(id),id.isEmpty()||id.equals(Claude.STANDARD)?"Recommended":"Tap to change",Glass.SOFT));
        models.setVisibility(ready?View.VISIBLE:View.GONE);body.getChildAt(body.indexOfChild(models)-1).setVisibility(models.getVisibility());
        info.setVisibility(info.length()==0?View.GONE:View.VISIBLE);
        boolean kept=Voice.saved(this),better=Voice.on(this);
        voice.setVisibility(c?View.GONE:View.VISIBLE);body.getChildAt(body.indexOfChild(voice)-1).setVisibility(voice.getVisibility());
        voiceNote.setText(better?"OpenAI’s voice model writes down your requests. Your phone still listens first, and only the sound of a request is sent."
            :"Your phone turns speech into text by itself. OpenAI’s voice model is usually better with names. A ChatGPT plan doesn’t include it for other apps, so it needs an OpenAI API key, which OpenAI charges about half a US cent a minute.");
        voiceKey.setVisibility(entering&&!kept?View.VISIBLE:View.GONE);voiceGet.setVisibility(voiceKey.getVisibility());
        voiceUse.setText(kept?"Stop using it":entering?"Check and use key":"Use OpenAI’s voice model");
        voiceInfo.setVisibility(voiceInfo.length()==0?View.GONE:View.VISIBLE);
        privacy(sound,better?"Sound of your requests. Sent to OpenAI, which turns it into text. It can include people nearby. Your phone keeps up to 30 seconds in memory and never saves it."
            :"On your phone. Speech is turned into text here. Audio is never saved or sent.");
        privacy(sent,"Sent to "+Planner.company(this)+". What was said, which can include people nearby, and the words on your screen while a task runs, including form fields.");
    }
    /** Connecting is the thing to do. Disconnecting is not. */
    private void dress(boolean ready){
        Button look=ready?Glass.button(this,"",null):Glass.primary(this,"",null);
        if(ready)login.setBackground(Glass.ripple(new Glass.Pane(login,27,30)));else login.setBackground(look.getBackground());
        login.setTextColor(look.getCurrentTextColor());
    }
    @Override protected void onResume(){super.onResume();render();}
}
