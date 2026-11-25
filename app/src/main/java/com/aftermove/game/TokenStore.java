package com.aftermove.game;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Keeps the session token encrypted with a non-exportable Android Keystore AES-GCM key. If the key is gone the token is treated as missing (the player signs in again). */
final class TokenStore {
    private TokenStore() {}
    private static final String ALIAS = "waimzel_session_key", PREFS = "waimzel_tokens";
    private static SecretKey key() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore"); ks.load(null);
        if (ks.containsAlias(ALIAS)) return (SecretKey) ks.getKey(ALIAS, null);
        KeyGenerator g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());
        return g.generateKey();
    }
    static boolean put(Context c, String token) {
        try {
            Cipher ci = Cipher.getInstance("AES/GCM/NoPadding"); ci.init(Cipher.ENCRYPT_MODE, key());
            byte[] ct = ci.doFinal(token.getBytes("UTF-8"));
            c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("t", Base64.encodeToString(ci.getIV(), Base64.NO_WRAP) + ":" + Base64.encodeToString(ct, Base64.NO_WRAP)).commit();
            return true;
        } catch (Exception e) { return false; }
    }
    static String get(Context c) {
        try {
            String v = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("t", ""); if (v.isEmpty()) return "";
            String[] p = v.split(":"); Cipher ci = Cipher.getInstance("AES/GCM/NoPadding");
            ci.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, Base64.decode(p[0], Base64.NO_WRAP)));
            return new String(ci.doFinal(Base64.decode(p[1], Base64.NO_WRAP)), "UTF-8");
        } catch (Exception e) { return ""; }
    }
    static void clear(Context c) { c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().commit(); }
}
