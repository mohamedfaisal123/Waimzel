package com.aftermove.game;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.KeyGenerator;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

/**
 * Tamper seal for the local balance. The phone signs the balance it stores with a non-exportable Android Keystore key; editing the file by hand
 * (or restoring an old copy of it) breaks the seal, and the balance then reads as zero until the server restores the real one.
 * Honest limit: this stops casual editing on a rooted phone, not a determined attacker with the app's own key; the server balance is the truth.
 * Where the Keystore is missing (tests), a random key kept in the app's own file is used instead, which is weaker.
 */
final class Seal {
    private Seal() {}
    private static final String ALIAS = "waimzel_seal_key", FB = "waimzel_seal_fb";
    private static SecretKey key(Context c) throws Exception {
        try {
            KeyStore ks = KeyStore.getInstance("AndroidKeyStore"); ks.load(null);
            if (ks.containsAlias(ALIAS)) return (SecretKey) ks.getKey(ALIAS, null);
            KeyGenerator g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, "AndroidKeyStore");
            g.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN).build());
            return g.generateKey();
        } catch (Exception e) {
            android.content.SharedPreferences f = c.getApplicationContext().getSharedPreferences(FB, Context.MODE_PRIVATE);
            String k = f.getString("k", "");
            if (k.isEmpty()) { byte[] b = new byte[32]; new java.security.SecureRandom().nextBytes(b); k = Base64.encodeToString(b, Base64.NO_WRAP); f.edit().putString("k", k).commit(); }
            return new SecretKeySpec(Base64.decode(k, Base64.NO_WRAP), "HmacSHA256");
        }
    }
    static String mac(Context c, String data) {
        try { Mac m = Mac.getInstance("HmacSHA256"); m.init(key(c)); return Base64.encodeToString(m.doFinal(data.getBytes(StandardCharsets.UTF_8)), Base64.NO_WRAP); }
        catch (Exception e) { return ""; }
    }
}
