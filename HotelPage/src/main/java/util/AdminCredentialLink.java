package util;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import model.AdminAccount;

/** Links stay valid for 15 minutes or until the account record changes. */
public final class AdminCredentialLink {
    private static final int LIFETIME_SECONDS = 15 * 60;
    private static final Pattern TOKEN = Pattern.compile("[1-9][0-9]{0,9}\\.[0-9]{1,12}\\.[A-Za-z0-9_-]{43}");
    private static final SecretKeySpec KEY = key();

    private AdminCredentialLink() { }

    public static String issue(AdminAccount account) {
        String claim = account.id + "." + (Instant.now().getEpochSecond() + LIFETIME_SECONDS);
        return claim + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(sign(claim, account.version));
    }

    public static int accountId(String token) {
        if (token == null || token.length() > 68 || !TOKEN.matcher(token).matches()) {
            return 0;
        }
        try {
            return Integer.parseInt(token.substring(0, token.indexOf('.')));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    public static boolean valid(String token, AdminAccount account) {
        if (account == null || accountId(token) != account.id || !AdminAccount.ROLES.contains(account.role)) {
            return false;
        }
        int separator = token.lastIndexOf('.');
        long expires = Long.parseLong(token.substring(token.indexOf('.') + 1, separator));
        String claim = token.substring(0, separator);
        return Instant.now().getEpochSecond() < expires && MessageDigest.isEqual(
                sign(claim, account.version), Base64.getUrlDecoder().decode(token.substring(separator + 1)));
    }

    private static SecretKeySpec key() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    private static byte[] sign(String claim, String version) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(KEY);
            return mac.doFinal((claim + ":" + version).getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Could not sign credential setup link", ex);
        }
    }
}
