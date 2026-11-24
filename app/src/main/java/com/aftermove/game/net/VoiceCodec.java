package com.aftermove.game.net;

/** Voice frames: 8 kHz mono, 20 ms = 160 samples, mu-law, 1 byte per sample. Pure Java. */
public final class VoiceCodec {
    private VoiceCodec() {}
    public static final int RATE = 8000, FRAME = 160;
    private static final int BIAS = 0x84, CLIP = 32635;

    public static byte encodeSample(short pcm) {
        int s = pcm, sign = (s >> 8) & 0x80;
        if (sign != 0) s = -s;
        if (s > CLIP) s = CLIP;
        s += BIAS;
        int exp = 7;
        for (int mask = 0x4000; (s & mask) == 0 && exp > 0; exp--, mask >>= 1) { }
        int mant = (s >> (exp + 3)) & 0x0F;
        return (byte) ~(sign | (exp << 4) | mant);
    }

    public static short decodeSample(byte u) {
        int b = ~u & 0xFF, sign = b & 0x80, exp = (b >> 4) & 7, mant = b & 0x0F;
        int s = ((mant << 3) + BIAS) << exp;
        s -= BIAS;
        return (short) (sign != 0 ? -s : s);
    }

    public static byte[] encode(short[] pcm) {
        byte[] out = new byte[pcm.length];
        for (int i = 0; i < pcm.length; i++) out[i] = encodeSample(pcm[i]);
        return out;
    }

    public static short[] decode(byte[] frame) {
        short[] out = new short[frame.length];
        for (int i = 0; i < frame.length; i++) out[i] = decodeSample(frame[i]);
        return out;
    }
}
