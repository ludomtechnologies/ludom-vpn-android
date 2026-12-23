package com.ludom.vpn;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import org.json.JSONObject;

final class SessionStore {
    private static final String ALIAS="ludom.session.v1";
    private final SharedPreferences prefs;
    SessionStore(Context context){
        prefs=context.getSharedPreferences(ALIAS,Context.MODE_PRIVATE);
    }
    boolean present(){return prefs.contains("session");}
    void clear(){prefs.edit().clear().commit();}

    private SecretKey key(boolean create)throws Exception{
        KeyStore store=KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        SecretKey existing=(SecretKey)store.getKey(ALIAS,null);
        if(existing!=null)return existing;
        if(!create)throw new IOException();
        var generator=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return generator.generateKey();
    }
    void save(String user,String token)throws Exception{
        var data=new JSONObject().put("user",user).put("token",token);
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,key(true));
        byte[] bytes=cipher.doFinal(data.toString().getBytes(StandardCharsets.UTF_8));
        if(!prefs.edit().putString("iv",Base64.encodeToString(cipher.getIV(),Base64.NO_WRAP))
            .putString("session",Base64.encodeToString(bytes,Base64.NO_WRAP)).commit())throw new IOException();
    }
    JSONObject read()throws Exception{
        byte[] iv=Base64.decode(prefs.getString("iv",""),Base64.NO_WRAP);
        byte[] data=Base64.decode(prefs.getString("session",""),Base64.NO_WRAP);
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,iv));
        return new JSONObject(new String(cipher.doFinal(data),StandardCharsets.UTF_8));
    }
}
