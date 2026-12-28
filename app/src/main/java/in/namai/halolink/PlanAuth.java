// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.security.keystore.*;
import android.util.Base64;
import java.io.*;
import java.net.*;
import java.security.*;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import org.json.JSONObject;
import static in.namai.halolink.PlanAuthProtocol.*;

/** Independent, explicit authorization in the phone browser. No ChatGPT session or cookies read. */
final class PlanAuth {
    private static final String KEY="Halo.plan.v1";
    private static final AtomicBoolean busy=new AtomicBoolean();
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences(KEY,Context.MODE_PRIVATE);}
    private static SecretKey key()throws Exception{
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(ks.containsAlias(KEY))return (SecretKey)ks.getKey(KEY,null);
        KeyGenerator generator=KeyGenerator.getInstance("AES","AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(KEY,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256).build());
        return generator.generateKey();
    }
    static boolean connected(Context c){return prefs(c).contains("grant");}
    /** Encrypted with a key that stays inside this phone's Android Keystore. */
    static synchronized String seal(String secret)throws Exception{
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,key());
        return Base64.encodeToString(cipher.getIV(),B64)+"."+Base64.encodeToString(cipher.doFinal(bytes(secret)),B64);
    }
    static synchronized String unseal(String sealed)throws Exception{
        String[] pair=sealed.split("\\.",-1);require(pair.length==2);
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(pair[0],B64)));
        return new String(cipher.doFinal(Base64.decode(pair[1],B64)),"UTF-8");
    }
    private static synchronized void save(Context c,JSONObject grant)throws Exception{
        require(prefs(c).edit().putString("grant",seal(grant.toString())).putString("client",required(grant,"client_id")).commit());
    }
    private static JSONObject load(String sealed)throws Exception{return new JSONObject(unseal(sealed));}
    static void disconnect(Context c){
        SharedPreferences p=prefs(c);
        String sealed=p.getString("grant",null);
        p.edit().remove("grant").apply();
        if(sealed!=null)new Thread(()->{try{revoke(load(sealed));}catch(Exception ignored){}},"Halo-revoke").start();
    }
    static synchronized String token(Context c)throws Exception{
        SharedPreferences p=prefs(c);String sealed=p.getString("grant","");require(!sealed.isEmpty());
        JSONObject grant;
        try{grant=load(sealed);}catch(Exception e){p.edit().remove("grant").apply();throw e;}
        if(grant.getLong("expires")<=System.currentTimeMillis()+60000){
            String client=required(grant,"client_id");
            try{
                JSONObject response=request(TOKEN,form("grant_type","refresh_token","client_id",client,
                    "refresh_token",required(grant,"refresh_token"),"resource",RESOURCE),false);
                grant=credentials(response,client,null,grant);
                require(sealed.equals(p.getString("grant","")));save(c,grant);
            }catch(Problem e){if(e.expired)p.edit().remove("grant").apply();throw e;}
        }
        require(connected(c));return required(grant,"access_token");
    }
    static void start(Activity a,Consumer<String> report){
        if(!busy.compareAndSet(false,true)){report.accept("Finish sign-in in the browser first.");return;}
        new Thread(()->{
            String status="Connected. Pick a model if you like.";
            try{login(a);}
            catch(Problem e){status=e.getMessage();}
            catch(SocketTimeoutException timeout){status="Sign-in timed out. Try again.";}
            catch(Exception failure){status="Could not connect. Check your network and sign in again.";}
            finally{busy.set(false);}
            String message=status;a.runOnUiThread(()->report.accept(message));
        },"Halo-authorization").start();
    }
    private static void login(Activity a)throws Exception{
        Context c=a.getApplicationContext();SharedPreferences p=prefs(c);
        String host=p.getString("host","urn:uuid:"+UUID.randomUUID());
        require(p.edit().putString("host",host).commit());
        String client=p.getString("client",REGISTER);
        String state=random(),nonce=random(),verifier=random();
        String challenge=Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(bytes(verifier)),B64);
        String code,redirect;
        try(ServerSocket listener=new ServerSocket(0,2,InetAddress.getByName("127.0.0.1"))){
            redirect="http://127.0.0.1:"+listener.getLocalPort()+"/auth/callback";
            String url=AUTHORIZE+"?"+form("response_type","code","client_id",client,"redirect_uri",redirect,
                "code_challenge_method","S256","code_challenge",challenge,"scope",SCOPE,"resource",RESOURCE,
                "nonce",nonce,"state",state,"ext_agent_host_id",host)+(REGISTER.equals(client)?"&agent_name_hint=Space%20Dive":"");
            a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE));
            listener.setSoTimeout(150000);
            try(Socket s=listener.accept()){
                s.setSoTimeout(5000);
                require(s.getInetAddress().isLoopbackAddress());
                InputStream in=new BufferedInputStream(s.getInputStream());
                String line=line(in);
                require(line.startsWith("GET /auth/callback?")&&line.endsWith(" HTTP/1.1"));
                boolean validHost=false;
                for(int i=0;i<60;i++){
                    String h=line(in);
                    if(h.isEmpty())break;
                    if(h.regionMatches(true,0,"Host:",0,5)){
                        require(!validHost&&h.substring(5).trim().equals("127.0.0.1:"+listener.getLocalPort()));validHost=true;
                    }
                }
                require(validHost);
                Uri u=Uri.parse("http://127.0.0.1:"+listener.getLocalPort()+line.substring(4,line.length()-9));
                for(String k:new String[]{"state","code","client_id","error","iss"})require(u.getQueryParameters(k).size()<=1);
                require(same(state,u.getQueryParameter("state")));
                if(u.getQueryParameter("iss")!=null)require(ISSUER.equals(u.getQueryParameter("iss")));
                byte[] result=bytes("Sign-in received. Close this tab and return to Space Dive.");
                OutputStream out=s.getOutputStream();
                out.write(bytes("HTTP/1.1 200 OK\r\nCache-Control: no-store\r\nContent-Type: text/plain\r\nReferrer-Policy: no-referrer\r\nConnection: close\r\nContent-Length: "+result.length+"\r\n\r\n"));
                out.write(result);out.flush();
                if(u.getQueryParameter("error")!=null)throw new Problem("ChatGPT access was not granted.");
                String returned=u.getQueryParameter("client_id");
                if(REGISTER.equals(client))client=returned;
                else if(returned!=null)require(client.equals(returned));
                code=u.getQueryParameter("code");
                require(client!=null&&!client.isEmpty()&&!REGISTER.equals(client)&&code!=null&&!code.isEmpty());
            }
        }
        JSONObject response=request(TOKEN,form("grant_type","authorization_code","client_id",client,
            "code",code,"code_verifier",verifier,"redirect_uri",redirect,"resource",RESOURCE),false);
        save(c,credentials(response,client,nonce,null));
    }
    private static String line(InputStream stream)throws Exception{
        StringBuilder s=new StringBuilder();
        while(s.length()<12288){
            int b=stream.read();require(b!=-1);
            if(b=='\n')return s.toString();
            if(b!='\r')s.append((char)b);
        }
        throw new IOException();
    }
}
