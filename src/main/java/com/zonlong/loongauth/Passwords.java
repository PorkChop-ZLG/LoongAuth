package com.zonlong.loongauth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import org.bouncycastle.crypto.generators.Argon2BytesGenerator;
import org.bouncycastle.crypto.params.Argon2Parameters;

final class Passwords {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String FORMAT = "$argon2id$v=19$m=19456,t=2,p=1$";
    private static final Base64.Encoder ENCODE = Base64.getEncoder().withoutPadding();

    static String token() {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(random(18));
    }

    private static byte[] random(int length) {
        byte[] bytes = new byte[length];
        RANDOM.nextBytes(bytes);
        return bytes;
    }

    static String hash(String password) {
        byte[] salt = random(16);
        return FORMAT + ENCODE.encodeToString(salt) + "$" + ENCODE.encodeToString(derive(password, salt));
    }

    // Only accept the bounded parameters that this version writes.
    static boolean matches(String password, String encoded) {
        if (!encoded.startsWith(FORMAT)) throw new IllegalStateException("Unknown credential format");
        String[] parts = encoded.substring(FORMAT.length()).split("\\$", -1);
        if (parts.length != 2 || parts[0].length() != 22 || parts[1].length() != 43)
            throw new IllegalStateException("Invalid credential record");
        byte[] salt = Base64.getDecoder().decode(parts[0]);
        return MessageDigest.isEqual(derive(password, salt), Base64.getDecoder().decode(parts[1]));
    }

    private static byte[] derive(String password, byte[] salt) {
        var argon = new Argon2BytesGenerator();
        argon.init(new Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
                .withVersion(Argon2Parameters.ARGON2_VERSION_13).withMemoryAsKB(19456)
                .withIterations(2).withParallelism(1).withSalt(salt).build());
        byte[] input = password.getBytes(StandardCharsets.UTF_8);
        byte[] output = new byte[32];
        try {
            argon.generateBytes(input, output);
            return output;
        } finally {
            Arrays.fill(input, (byte) 0);
        }
    }
}
