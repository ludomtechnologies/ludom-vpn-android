package com.ludom.vpn;

import android.content.Context;
import com.wireguard.crypto.Key;
import com.wireguard.crypto.KeyPair;
import com.wireguard.config.Config;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

final class Account {
    String token, user;
    private final SessionStore store;
    Account(Context context){store=new SessionStore(context);}
    boolean saved(){return store.present();}
    void restore()throws Failure{
        try{
            JSONObject data=store.read();
            user=data.getString("user");
            token=data.getString("token");
        }catch(Exception e){
            store.clear();
            throw new Failure("Please sign in again.");
        }
    }
    final Map<String,JSONObject> servers=new LinkedHashMap<>();
    static class Failure extends IOException { Failure(String text){super(text);} }

    String request(String path,JSONObject data) throws Exception {
        var c=(HttpsURLConnection)new URL("https://vpn.ludomtech.com/api/v1/"+path).openConnection();
        try{
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(12000);c.setReadTimeout(45000);c.setUseCaches(false);
            if(token!=null)c.setRequestProperty("Authorization","Bearer "+token);
            if(data!=null){
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type","application/json");
                try(var out=c.getOutputStream()){out.write(data.toString().getBytes(StandardCharsets.UTF_8));}
            }
            int code=c.getResponseCode();
            if(code==401){
                store.clear();token=null;servers.clear();
                throw new Failure(path.equals("login")?"Sign-in failed. Check your credentials.":"Access inactive or expired. Sign in again.");
            }
            if(code==403)throw new Failure("Device limit or access restriction. Contact your admin.");
            if(code==429)throw new Failure("Too many attempts. Try again later.");
            if(code!=200)throw new Failure("Server unavailable. Refresh and try again.");
            try(var stream=c.getInputStream()){return new String(stream.readAllBytes(),StandardCharsets.UTF_8);}
        }finally{c.disconnect();}
    }
    void load(String username,String password) throws Exception {
        if(token==null){
            user=username;
            token=new JSONObject(request("login",new JSONObject().put("username",user).put("password",password)
                .put("remember_device",true))).getString("access_token");
            try{store.save(user,token);}
            catch(Exception e){logout();throw new Failure("Could not save your session. Please sign in again.");}
        }
        var list=new JSONArray(request("servers",null));
        var next=new LinkedHashMap<String,JSONObject>();
        for(int i=0;i<list.length();i++){
            var s=list.getJSONObject(i);
            String country=s.optString("country","");
            String name=(country.isEmpty()?"":country+" - ")+s.getString("name");
            while(next.containsKey(name))name+=" ["+s.getString("id")+"]";
            next.put(name,s);
        }
        servers.clear();servers.putAll(next);
    }
    void logout(){
        store.clear();
        try{if(token!=null)request("logout",new JSONObject());}
        catch(Exception ignored){}
        finally{token=null;servers.clear();}
    }
    String host(String name)throws Exception{
        return new URI("udp://"+servers.get(name).getString("endpoint")).getHost();
    }
    Config enroll(Context context,String name)throws Exception{
        var prefs=context.getSharedPreferences("wireguard-device",Context.MODE_PRIVATE);
        String stored=prefs.getString(user,null);
        var pair=stored==null?new KeyPair():new KeyPair(Key.fromBase64(stored));
        String secret=pair.getPrivateKey().toBase64();
        if(stored==null&&!prefs.edit().putString(user,secret).commit())throw new IOException();
        String id=servers.get(name).getString("id");
        if(!id.matches("[a-zA-Z0-9_-]+"))throw new IOException();
        var body=new JSONObject().put("label","Android").put("public_key",pair.getPublicKey().toBase64());
        var peer=new JSONObject(request("servers/"+id+"/enroll",body));
        var dns=peer.getJSONArray("dns");
        String text="[Interface]\nPrivateKey = "+secret+"\nAddress = "+peer.getString("address")+
            (dns.length()>0?"\nDNS = "+values(dns):"")+
            "\n[Peer]\nPublicKey = "+peer.getString("server_public_key")+
            "\nEndpoint = "+peer.getString("endpoint")+"\nAllowedIPs = "+values(peer.getJSONArray("allowed_ips"))+
            "\nPersistentKeepalive = 25\n";
        return Config.parse(new BufferedReader(new StringReader(text)));
    }
    static String values(JSONArray array)throws Exception{
        var list=new ArrayList<String>();
        for(int i=0;i<array.length();i++)list.add(array.getString(i));
        return String.join(", ",list);
    }
}
