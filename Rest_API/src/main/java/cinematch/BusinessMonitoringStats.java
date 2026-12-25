
package cinematch;

import java.util.ArrayDeque;
import java.util.Iterator;

public class BusinessMonitoringStats {

    private static final long WINDOW_MS = 24 * 60 * 60 * 1000;

    private static final ArrayDeque<Long> recommendationRequests =
            new ArrayDeque<>();

    public static synchronized void recordRecommendationRequest() {
        cleanOldRequests();

        recommendationRequests.addLast(System.currentTimeMillis());
    }

    private static void cleanOldRequests() {
        long cutoff = System.currentTimeMillis() - WINDOW_MS;

        while (!recommendationRequests.isEmpty()
                && recommendationRequests.peekFirst() < cutoff) {
            recommendationRequests.removeFirst();
        }
    }

    public static synchronized int getRecommendationRequestsLast24h() {
        cleanOldRequests();

        return recommendationRequests.size();
    }
}
