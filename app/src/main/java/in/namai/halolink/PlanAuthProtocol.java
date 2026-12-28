// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.util.Base64;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.math.BigInteger;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.RSAPublicKeySpec;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;

/** The locally hosted client authorization profile. All endpoints are issuer-bound. */
final class PlanAuthProtocol {
    static final String ISSUER="https://auth.openai.com";
    static final String RESOURCE="https://api.openai.com/v1";
    static final String AUTHORIZE=ISSUER+"/api/accounts/authorize";
    static final String TOKEN=ISSUER+"/api/accounts/oauth/token";
    static final String JWKS=ISSUER+"/.well-known/jwks.json";
    static final String REGISTER="dynamic_agent_client";
    static final String SCOPE="openid profile email offline_access resource.invoke chatgpt.tokens.use.direct";
    static final int B64=Base64.URL_SAFE|Base64.NO_PADDING|Base64.NO_WRAP;

    static final class Problem extends IOException {
        final boolean expired;
        Problem(String message){this(message,false);}
        Problem(String message,boolean expired){super(message);this.expired=expired;}
    }
    static void require(boolean ok) throws Problem {
        if(!ok) throw new Problem("ChatGPT verification failed. Start sign-in again.");
    }
    static String required(JSONObject obj,String key) throws Problem {
        Object value=obj.opt(key);
        require(value instanceof String && !((String)value).trim().isEmpty());
        return (String)value;
    }
    static byte[] bytes(String value){return value.getBytes(StandardCharsets.UTF_8);}
    static String form(String... parts)throws IOException {
        StringBuilder out=new StringBuilder();
        for(int i=0;i<parts.length;i+=2) {
            if(out.length()!=0)out.append('&');
            out.append(URLEncoder.encode(parts[i],"UTF-8")).append('=')
               .append(URLEncoder.encode(parts[i+1],"UTF-8"));
        }
        return out.toString();
    }
    static String random(){
        byte[] b=new byte[32];new SecureRandom().nextBytes(b);
        return Base64.encodeToString(b,B64);
    }
    static boolean same(String expected,String returned) {
        return expected!=null && returned!=null && MessageDigest.isEqual(bytes(expected),bytes(returned));
    }
    static boolean plan(String scopes) {
        List<String> s=Arrays.asList(scopes.split(" +"));
        return s.contains("resource.invoke") && s.contains("chatgpt.tokens.use.direct");
    }

    static JSONObject request(String address,String body,boolean revoking) throws Exception {
        URL url=new URL(address);
        require("https".equals(url.getProtocol()) && "auth.openai.com".equals(url.getHost())
                && url.getUserInfo()==null && (url.getPort()==-1 || url.getPort()==443)
                && url.getRef()==null);
        HttpsURLConnection conn=(HttpsURLConnection)url.openConnection();
        try {
            conn.setInstanceFollowRedirects(false);conn.setUseCaches(false);
            conn.setConnectTimeout(10000);conn.setReadTimeout(13000);
            conn.setRequestProperty("Accept","application/json");
            conn.setRequestProperty("Cache-Control","no-store");
            if(body!=null) {
                byte[] data=bytes(body);
                conn.setRequestMethod("POST");conn.setDoOutput(true);
                conn.setFixedLengthStreamingMode(data.length);
                conn.setRequestProperty("Content-Type","application/x-www-form-urlencoded");
                try(OutputStream stream=conn.getOutputStream()){stream.write(data);}
            }
            int status=conn.getResponseCode();
            if(status==200 && revoking)return new JSONObject();
            String text="";
            try(InputStream input=status==200 ? conn.getInputStream():conn.getErrorStream()){
                if(input!=null) {
                    ByteArrayOutputStream out=new ByteArrayOutputStream();
                    byte[] buf=new byte[4096];
                    for(int n;(n=input.read(buf))!=-1;){
                        require(out.size()+n<=1048576);
                        out.write(buf,0,n);
                    }
                    text=new String(out.toByteArray(),StandardCharsets.UTF_8);
                }
            }
            if(status==200)return new JSONObject(text);
            String code="";
            try {
                JSONObject err=new JSONObject(text);
                JSONObject inner=err.optJSONObject("error");
                code=inner==null?err.optString("error"):inner.optString("code");
            } catch(Exception ignore){}
            if(Arrays.asList("invalid_grant","invalid_refresh_token","token_expired",
                    "refresh_token_expired","refresh_token_invalidated","refresh_token_reused").contains(code))
                throw new Problem("The ChatGPT session expired. Please sign in again.",true);
            if(status==403)throw new Problem("ChatGPT plan access is unavailable for this account or app.");
            throw new Problem("ChatGPT authorization failed (HTTP "+status+").");
        }finally{conn.disconnect();}
    }

    static void revoke(JSONObject saved)throws Exception {
        JSONObject d=request(ISSUER+"/.well-known/openid-configuration",null,false);
        require(ISSUER.equals(required(d,"issuer")));
        request(required(d,"revocation_endpoint"),form("token",required(saved,"refresh_token"),
            "token_type_hint","refresh_token","client_id",required(saved,"client_id")),true);
    }

    private static byte[] decode(String text) throws Exception {
        require(text.matches("[A-Za-z0-9_-]+"));
        return Base64.decode(text,B64);
    }
    private static JSONObject json(String part)throws Exception {
        return new JSONObject(new String(decode(part),StandardCharsets.UTF_8));
    }
    private static boolean contains(Object values,String target) {
        if(values instanceof JSONArray) {
            JSONArray array=(JSONArray)values;
            for(int i=0;i<array.length();i++)if(target.equals(array.opt(i)))return true;
            return false;
        }
        return target.equals(values);
    }
    private static PublicKey key(String kid)throws Exception {
        JSONArray keys=request(JWKS,null,false).getJSONArray("keys");
        JSONObject selected=null;
        for(int i=0;i<keys.length();i++){
            JSONObject k=keys.getJSONObject(i);
            if(!kid.equals(k.opt("kid")))continue;
            require(selected==null && "RSA".equals(k.opt("kty"))
                && (!k.has("alg")||"RS256".equals(k.opt("alg")))
                && (!k.has("use")||"sig".equals(k.opt("use")))
                && (!k.has("key_ops")||contains(k.opt("key_ops"),"verify")));
            selected=k;
        }
        require(selected!=null);
        BigInteger n=new BigInteger(1,decode(required(selected,"n")));
        BigInteger e=new BigInteger(1,decode(required(selected,"e")));
        require(n.bitLength()>=2048 && n.bitLength()<=8192 && e.bitLength()<=32);
        return KeyFactory.getInstance("RSA").generatePublic(new RSAPublicKeySpec(n,e));
    }
    private static JSONObject identity(String id,String client,String nonce,String subject)throws Exception {
        require(id.length()<=65536);
        String[] parts=id.split("\\.",-1);require(parts.length==3);
        JSONObject header=json(parts[0]);
        require("RS256".equals(header.opt("alg")) && !header.has("crit") && !header.has("b64"));
        Signature sig=Signature.getInstance("SHA256withRSA");
        sig.initVerify(key(required(header,"kid")));
        sig.update(bytes(parts[0]+"."+parts[1]));
        require(sig.verify(decode(parts[2])));
        JSONObject p=json(parts[1]);
        require(ISSUER.equals(p.opt("iss")) && contains(p.opt("aud"),client));
        JSONArray aud=p.optJSONArray("aud");
        if(p.has("azp") || (aud!=null&&aud.length()>1))require(client.equals(p.opt("azp")));
        long now=System.currentTimeMillis()/1000;
        require(p.opt("exp") instanceof Number && p.opt("iat") instanceof Number &&
            p.getLong("exp")>now-5 && p.getLong("iat")>0 && p.getLong("iat")<=now+5 &&
            p.getLong("exp")>p.getLong("iat") &&
            (!p.has("nbf") || (p.opt("nbf") instanceof Number && p.getLong("nbf")<=now+5)));
        if(nonce!=null)require(same(nonce,required(p,"nonce")));
        String sub=required(p,"sub");
        require(subject==null||subject.equals(sub));
        return p;
    }
    /** A new grant is independent of the existing one until it has passed all checks. */
    static JSONObject credentials(JSONObject response,String client,String nonce,JSONObject prior)throws Exception {
        String sub=prior==null?null:required(prior,"sub");
        boolean refresh=nonce==null;
        require(!refresh || prior!=null);
        String id=response.optString("id_token","");
        JSONObject claim=null;
        if(!refresh || !id.isEmpty()){
            claim=identity(required(response,"id_token"),client,nonce,sub);
            sub=required(claim,"sub");
        }else id=required(prior,"id_token");
        String scope=refresh && !response.has("scope")?required(prior,"scope"):required(response,"scope");
        if(!plan(scope)||!Arrays.asList(scope.split(" +")).contains("offline_access"))
            throw new Problem("Plan usage was not granted. Allow ChatGPT plan access to use screen planning.",refresh);
        require("Bearer".equalsIgnoreCase(required(response,"token_type")));
        long expiry=response.getLong("expires_in");
        require(expiry>0 && expiry<=86400);
        String access=required(response,"access_token");
        require(!access.contains("\r") && !access.contains("\n"));
        String email=claim!=null?claim.optString("email",""):prior.optString("email","");
        return new JSONObject().put("sub",sub).put("client_id",client).put("scope",scope)
            .put("email",email).put("id_token",id).put("access_token",access)
            .put("refresh_token",required(response,"refresh_token"))
            .put("expires",System.currentTimeMillis()+expiry*1000);
    }
}
