
package cinematch;

import java.util.ArrayDeque;
import java.util.Deque;

public class BackendMonitoringStats {

    private static final long WINDOW_MS = 5 * 60 * 1000;

    private static class RequestEvent {
        long timestamp;
        long durationMs;
        int statusCode;

        RequestEvent(long timestamp, long durationMs, int statusCode) {
            this.timestamp = timestamp;
            this.durationMs = durationMs;
            this.statusCode = statusCode;
        }
    }

    private static final Deque<RequestEvent> events = new ArrayDeque<>();

    public static synchronized void record(int statusCode, long durationMs) {
        events.addLast(new RequestEvent(
                System.currentTimeMillis(),
                durationMs,
                statusCode
        ));

        cleanOldEvents();
    }

    private static void cleanOldEvents() {
        long cutoff = System.currentTimeMillis() - WINDOW_MS;

        while (!events.isEmpty() && events.peekFirst().timestamp < cutoff) {
            events.removeFirst();
        }
    }

    public static synchronized int getErrors5xxLast5m() {
        cleanOldEvents();

        return (int) events.stream()
                .filter(e -> e.statusCode >= 500)
                .count();
    }

    public static synchronized double getAverageLatencyLast5m() {
        cleanOldEvents();

        if (events.isEmpty()) {
            return 0;
        }

        return events.stream()
                .mapToLong(e -> e.durationMs)
                .average()
                .orElse(0);
    }
}
