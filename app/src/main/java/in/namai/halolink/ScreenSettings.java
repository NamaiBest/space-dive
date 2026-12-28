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
    private EditText secret;
    private TextView info,note,sent;
    private boolean busy;
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("screen",MODE_PRIVATE);}
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        page("Account and privacy");
        label("Space Dive plans each task with your own account. Choose which one to use.",15,SOFT,10);
        chatgpt=button("",v->choose(false));
        claude=button("",v->choose(true));
        note=label("",14,SOFT,18);
        secret=new EditText(this);secret.setHint("Claude API key");secret.setTextColor(WHITE);secret.setHintTextColor(0xff8b96b5);secret.setTextSize(16);
        secret.setSingleLine(true);secret.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        secret.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE|android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        secret.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);secret.setSaveEnabled(false);
        GradientDrawable d=new GradientDrawable();d.setCornerRadius(dp(18));d.setColor(0xff10182b);d.setStroke(dp(1),0x664f9ceb);
        secret.setBackground(d);secret.setMinHeight(dp(52));secret.setPadding(dp(16),dp(10),dp(16),dp(10));add(secret,12);
        login=button("",v->login());
        get=button("Get a Claude API key",v->{
            try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://platform.claude.com")));}
            catch(RuntimeException e){info.setText("Open platform.claude.com in your browser.");}});
        model=button("",v->loadModels());
        info=label("",14,MINT,12);
        label("Your privacy",18,WHITE,30);
        for(String line:new String[]{
            "Listening. Starts when you tap Start. Ends when you tap stop, lock your phone, or make no request for 30 minutes. It pauses while media plays or during a call. The microphone button in the pill mutes it.",
            "On your phone. Speech is turned into text here. Audio is never recorded or sent.",
            "Sent.",
            "Never sent. Passwords, screenshots, notifications, your home screen and your list of apps. Codes and long numbers are masked when recognised.",
            "Improvement file. Notes about mistakes stay on this phone, without what was said, typed or shown. Lessons that match a task are sent with it. Nobody else gets the file unless you share it.",
            "Always your decision. Space Dive asks for your tap before it sends, posts, pays, books or deletes. It can miss an unusual button, so watch the screen. You enter passwords, codes and card numbers yourself.",
            "Off limits. Space Dive can open the banking, payment and password apps it knows, but doesn’t read or use them."}){
            TextView t=label("",15,SOFT,14);if(line.equals("Sent."))sent=t;else privacy(t,line);
        }
        String version="";try{version=getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(android.content.pm.PackageManager.NameNotFoundException ignored){}
        label("Space Dive "+version,13,0xff8b96b5,30);
    }
    /** The first sentence is the heading. */
    private static void privacy(TextView t,String line){
        android.text.SpannableString x=new android.text.SpannableString(line);int end=line.indexOf('.')+1;
        x.setSpan(new android.text.style.ForegroundColorSpan(WHITE),0,end,0);x.setSpan(new android.text.style.TypefaceSpan("sans-serif-medium"),0,end,0);t.setText(x);
    }
    /** A task already running stops, so nothing goes to an account the person just switched away from. */
    private void halt(){if(ChatLinkService.available())ChatLinkService.instance().screen.cancel();}
    private void choose(boolean toClaude){
        if(busy||toClaude==Planner.claude(this))return;
        halt();secret.setText("");info.setText("");Planner.choose(this,toClaude);render();
    }
    private void login(){
        if(busy)return;
        if(Planner.ready(this)){
            halt();prefs(this).edit().remove(Planner.model(this)).apply();
            if(Planner.claude(this))Claude.disconnect(this);else PlanAuth.disconnect(this);
            info.setText("Disconnected.");render();return;
        }
        if(!Planner.claude(this)){
            info.setText("Finish signing in using your browser.");
            PlanAuth.start(this,s->{if(!isDestroyed()){info.setText(s);render();}});return;
        }
        String key=secret.getText().toString().trim();
        if(key.isEmpty()){info.setText("Paste your API key first.");return;}
        busy=true;info.setText("Checking your key…");Context app=getApplicationContext();
        new Thread(()->{
            String said;
            try{Claude.connect(app,key);said="Claude is connected.";}
            catch(HaloPlanner.Trouble e){said=e.getMessage();}
            catch(Exception e){said="Couldn’t check the key. Check your connection and try again.";}
            String result=said;
            runOnUiThread(()->{busy=false;if(isDestroyed())return;if(Claude.connected(this))secret.setText("");info.setText(result);render();});
        },"Halo-key").start();
    }
    private void loadModels(){
        String where=Planner.model(this);
        info.setText("Loading available models…");
        new Thread(()->{try{
            List<String> m=HaloPlanner.models(this);runOnUiThread(()->{
                if(isDestroyed()||isFinishing()||!where.equals(Planner.model(this)))return;
                info.setText("");
                new AlertDialog.Builder(this).setTitle("Model").setItems(m.toArray(new String[0]),(d,w)->{
                    prefs(this).edit().putString(where,m.get(w)).apply();render();
                }).show();
            });
        }catch(Exception e){runOnUiThread(()->{if(!isDestroyed())info.setText(e instanceof HaloPlanner.Trouble?e.getMessage():"Couldn’t load models. Check your connection and try again.");});}}).start();
    }
    private void render(){
        boolean c=Planner.claude(this),ready=Planner.ready(this);
        chatgpt.setText(c?"ChatGPT":"✓  ChatGPT");chatgpt.setSelected(!c);
        claude.setText(c?"✓  Claude":"Claude");claude.setSelected(c);
        note.setText(c?"Claude works with an API key from your own Claude Console. Anthropic doesn’t allow a Claude plan sign-in in other apps. Max, Ultra and Team plans include monthly API credit, which you claim on claude.ai in Settings, Billing. Otherwise Anthropic charges the key for what you use. The key is encrypted and stays on this phone."
            :"Space Dive uses your ChatGPT plan. Your sign-in is encrypted and stays on this phone.");
        secret.setVisibility(c&&!ready?View.VISIBLE:View.GONE);get.setVisibility(c&&!ready?View.VISIBLE:View.GONE);
        // Keep a key that is being entered out of screenshots and the recent apps list.
        if(c&&!ready)getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        login.setText(ready?c?"Remove Claude API key":"Disconnect ChatGPT":c?"Connect Claude":"Connect ChatGPT");
        model.setText("Model: "+prefs(this).getString(Planner.model(this),c?Claude.STANDARD:"Automatic"));model.setVisibility(ready?View.VISIBLE:View.GONE);
        privacy(sent,"Sent to "+Planner.company(this)+". What was said, which can include people nearby, and the words on your screen while a task runs, including form fields.");
    }
    @Override protected void onResume(){super.onResume();render();}
}
