// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;

/**
 * Plans with Claude, using an API key the person creates in their own Claude Console and types into Space Dive.
 * Anthropic does not let other apps use a claude.ai sign-in, so a key is the only way and session tokens are refused.
 * The key is encrypted with Android Keystore, sent only to api.anthropic.com, and never shown or logged.
 */
final class Claude {
    private Claude(){}
    static final String STANDARD="claude-opus-5-6",VERSION="2026-10-21";
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("Halo.claude.v1",Context.MODE_PRIVATE);}
    static boolean connected(Context c){return prefs(c).contains("key");}
    static void disconnect(Context c){prefs(c).edit().remove("key").apply();}
    /** An ordinary API key. Admin keys can change an organization, and sign-in tokens belong to Anthropic's own apps. */
    static boolean valid(String key){return key.matches("sk-ant-api[A-Za-z0-9_-]{20,300}");}
    /** Checks the key with Anthropic before keeping it. Not on the main thread. */
    static void connect(Context c,String key)throws Exception{
        if(!valid(key))throw new HaloPlanner.Trouble("That isn’t a Claude API key. It starts with sk-ant-api.",false);
        list(key);
        if(!prefs(c).edit().putString("key",PlanAuth.seal(key)).commit())throw new IOException();
    }
    private static String key(Context c)throws Exception{
        String sealed=prefs(c).getString("key","");
        if(sealed.isEmpty())throw new HaloPlanner.Trouble("Add your Claude API key in Space Dive settings.",false);
        try{return PlanAuth.unseal(sealed);}
        catch(Exception lost){disconnect(c);throw new HaloPlanner.Trouble("Add your Claude API key again in Space Dive settings.",false);}
    }
    private static HttpsURLConnection connect(String path,String key)throws IOException{
        HttpsURLConnection h=(HttpsURLConnection)new URL("https://api.anthropic.com/v1/"+path).openConnection();
        h.setInstanceFollowRedirects(false);h.setConnectTimeout(10000);h.setReadTimeout(45000);h.setUseCaches(false);
        h.setRequestProperty("x-api-key",key);h.setRequestProperty("anthropic-version",VERSION);return h;
    }
    /** Model IDs this key can use, newest first. */
    static List<Models.Item> models(Context c)throws Exception{return Models.claude(list(key(c)));}
    private static List<Models.Item> list(String key)throws Exception{
        HttpsURLConnection h=connect("models?limit=100",key);
        try{
            int code=h.getResponseCode();
            if(code!=200)throw failure(code,HaloPlanner.read(h.getErrorStream(),20000));
            JSONArray all=new JSONObject(HaloPlanner.read(h.getInputStream(),3000000)).getJSONArray("data");List<Models.Item> models=new ArrayList<>();
            for(int i=0;i<all.length();i++){String id=all.getJSONObject(i).optString("id");if(Models.valid(id))models.add(new Models.Item(id,all.getJSONObject(i).optString("display_name"),Models.note(id)));}
            if(models.isEmpty())throw new IOException();return models;
        }finally{h.disconnect();}
    }
    /** Models that refused the optional settings below. They get the plain request. */
    private static final Set<String> plain=Collections.synchronizedSet(new HashSet<>());

    static String ask(Context c,String model,String rules,String input)throws Exception{
        String key=key(c);if(model.isEmpty())model=STANDARD;
        if(!plain.contains(model))try{return send(key,body(model,rules,input,true),model);}
        catch(Refused e){plain.add(model);}
        return send(key,body(model,rules,input,false),model);
    }
    static JSONObject body(String model,String rules,String input,boolean tuned)throws JSONException{
        JSONObject b=new JSONObject().put("model",model).put("max_tokens",16000).put("stream",true)
            // The rules are the same every time, so Anthropic can reuse them. That is faster and cheaper.
            .put("system",new JSONArray().put(new JSONObject().put("type","text").put("text",rules).put("cache_control",new JSONObject().put("type","ephemeral"))))
            .put("messages",new JSONArray().put(new JSONObject().put("role","user").put("content",input)));
        if(tuned){
            // Small steps need little thought.
            b.put("output_config",new JSONObject().put("effort","low"));
            if(fallback(model))b.put("fallbacks","default");
        }
        return b;
    }
    /** These models can hand a request their safety check declines to another Claude model. */
    static boolean fallback(String model){return model.matches("claude-(?:fable-5-[12]|opus-5(?:-[56])?|sonnet-5-[56])");}
    private static final class Refused extends IOException {}

    private static String send(String key,JSONObject body,String model)throws Exception{
        if(Thread.currentThread().isInterrupted())throw new InterruptedException();
        HttpsURLConnection h=connect("messages",key);
        try{
            h.setDoOutput(true);h.setRequestMethod("POST");
            h.setRequestProperty("Content-Type","application/json");h.setRequestProperty("Accept","text/event-stream");
            if(body.has("fallbacks"))h.setRequestProperty("anthropic-beta","server-side-fallback-2026-07-01");
            byte[] bytes=body.toString().getBytes(StandardCharsets.UTF_8);h.setFixedLengthStreamingMode(bytes.length);
            try(OutputStream out=h.getOutputStream()){out.write(bytes);}
            int code=h.getResponseCode();
            if(code!=200){
                String text=HaloPlanner.read(h.getErrorStream(),20000);
                if(code==400&&body.has("output_config")&&!broke(text))throw new Refused();
                throw failure(code,text);
            }
            return stream(h.getInputStream());
        }finally{h.disconnect();}
    }
    static String stream(InputStream from)throws Exception{
        StringBuilder result=new StringBuilder();String reason="";
        try(BufferedReader in=new BufferedReader(new InputStreamReader(from,StandardCharsets.UTF_8))){
            String line;int total=0;
            while((line=in.readLine())!=null){
                if(Thread.currentThread().isInterrupted())throw new InterruptedException();
                if((total+=line.length())>3000000||result.length()>20000)throw new HaloPlanner.Trouble("Claude’s answer was too long.",true);
                if(!line.startsWith("data:"))continue;
                JSONObject event=new JSONObject(line.substring(5).trim());
                switch(event.optString("type")){
                    case "content_block_delta":{
                        JSONObject d=event.getJSONObject("delta");
                        if("text_delta".equals(d.optString("type")))result.append(d.getString("text"));
                        break;
                    }
                    case "message_delta":reason=event.getJSONObject("delta").optString("stop_reason",reason);break;
                    case "error":throw failure(500,line);
                    case "message_stop":
                        if(reason.equals("refusal"))throw new HaloPlanner.Trouble("Claude declined this request.",false);
                        if(!reason.equals("end_turn"))throw new HaloPlanner.Trouble("Claude’s answer was cut short.",true);
                        return result.toString();
                    default:
                }
            }
        }
        throw new HaloPlanner.Trouble("The connection to Claude dropped.",true);
    }
    private static boolean broke(String text){return text.toLowerCase(Locale.ROOT).contains("credit balance");}
    static HaloPlanner.Trouble failure(int code,String text){
        if(code==402||broke(text))return new HaloPlanner.Trouble("Your Claude account has no API credit left. Add credit in the Claude Console.",false);
        if(code==401)return new HaloPlanner.Trouble("Claude didn’t accept your API key. Check it in Space Dive settings.",false);
        if(code==403)return new HaloPlanner.Trouble("Your Claude API key isn’t allowed to do this.",false);
        if(code==404)return new HaloPlanner.Trouble("This model isn’t available. Choose another in Space Dive settings.",false);
        if(code==429)return new HaloPlanner.Trouble("You’ve reached your Claude usage limit. Try again later.",false);
        return new HaloPlanner.Trouble("Claude didn’t respond (code "+code+").",code>=500);
    }
}
