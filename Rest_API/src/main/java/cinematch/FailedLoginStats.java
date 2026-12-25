
package cinematch;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

public class FailedLoginStats {

    private static final int THRESHOLD = 10;
    private static final long WINDOW_MS = 5 * 60 * 1000;

    private static final Map<String, ArrayDeque<Long>> attempts =
            new HashMap<>();

    private static String hashEmail(String email) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    email.trim().toLowerCase()
                            .getBytes(StandardCharsets.UTF_8)
            );

            return java.util.HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public static synchronized void record(String email) {
        cleanOldAttempts();

        String key = hashEmail(email);

        attempts.computeIfAbsent(key, k -> new ArrayDeque<>())
                .addLast(System.currentTimeMillis());
    }

    private static void cleanOldAttempts() {
        long cutoff = System.currentTimeMillis() - WINDOW_MS;

        Iterator<Map.Entry<String, ArrayDeque<Long>>> iterator =
                attempts.entrySet().iterator();

        while (iterator.hasNext()) {
            ArrayDeque<Long> timestamps = iterator.next().getValue();

            while (!timestamps.isEmpty()
                    && timestamps.peekFirst() < cutoff) {
                timestamps.removeFirst();
            }

            if (timestamps.isEmpty()) {
                iterator.remove();
            }
        }
    }

    public static synchronized int getAccountsOverThreshold() {
        cleanOldAttempts();

        return (int) attempts.values().stream()
                .filter(timestamps -> timestamps.size() >= THRESHOLD)
                .count();
    }

    public static synchronized int getTotalFailedAttempts() {
        cleanOldAttempts();

        return attempts.values().stream()
                .mapToInt(ArrayDeque::size)
                .sum();
    }
}
