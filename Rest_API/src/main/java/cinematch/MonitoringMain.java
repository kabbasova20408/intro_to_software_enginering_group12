
package cinematch;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import cinematch.services.TelegramNotificationService;

public class MonitoringMain {

    private static final String BACKEND_URL =
            System.getenv().getOrDefault(
                    "BACKEND_URL",
                    "http://localhost:8080"
            );

    private static final int BACKEND_FAILURE_LIMIT = 3;
    private static final int DATABASE_FAILURE_LIMIT = 2;

    private final TelegramNotificationService telegram;
    private final HttpClient httpClient;
    private final ScheduledExecutorService scheduler;

    private int backendFailures = 0;
    private int databaseFailures = 0;

    private boolean backendAlertSent = false;
    private boolean databaseAlertSent = false;

    public MonitoringMain() {
        telegram = new TelegramNotificationService();

        httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();

        scheduler = Executors.newSingleThreadScheduledExecutor();
    }

    public void start() {
        System.out.println("CineMatch monitoring started.");
        System.out.println("Checking backend every 60 seconds.");

        scheduler.scheduleAtFixedRate(
                this::runHealthChecks,
                0,
                60,
                TimeUnit.SECONDS
        );
    }

    
private void runHealthChecks() {
    System.out.println("Running CineMatch health checks...");

    boolean backendHealthy = checkBackendHealth();

    if (backendHealthy) {
        checkDatabaseHealth();
    } else {
        System.out.println(
                "Skipping database check because backend is unreachable."
        );
    }
}


    private boolean isHealthy(String endpoint) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(BACKEND_URL + endpoint))
                    .timeout(Duration.ofSeconds(10))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            return response.statusCode() >= 200
                    && response.statusCode() < 300;

        } catch (Exception e) {
            System.out.println(
                    "Health check failed for " + endpoint
                            + ": " + e.getMessage()
            );

            return false;
        }
    }

    
private boolean checkBackendHealth() {
    if (isHealthy("/health")) {
        backendFailures = 0;

        if (backendAlertSent) {
            telegram.sendMessage(
                    "[RECOVERY] CineMatch backend is back online."
            );
            backendAlertSent = false;
        }

        return true;

    } else {
        backendFailures++;

        if (backendFailures >= BACKEND_FAILURE_LIMIT
                && !backendAlertSent) {

            telegram.sendMessage(
                    "[ALERT] CineMatch backend is down."
            );

            backendAlertSent = true;
        }

        return false;
    }
}


    private void checkDatabaseHealth() {
        if (isHealthy("/health/db")) {
            databaseFailures = 0;

            if (databaseAlertSent) {
                telegram.sendMessage(
                        "[RECOVERY] CineMatch database connection restored."
                );
                databaseAlertSent = false;
            }

        } else {
            databaseFailures++;

            if (databaseFailures >= DATABASE_FAILURE_LIMIT
                    && !databaseAlertSent) {

                telegram.sendMessage(
                        "[ALERT] CineMatch database connection lost."
                );

                databaseAlertSent = true;
            }
        }
    }

    public static void main(String[] args) {
        MonitoringMain monitoring = new MonitoringMain();

        Runtime.getRuntime().addShutdownHook(
                new Thread(() -> monitoring.scheduler.shutdown())
        );

        monitoring.start();
    }
}
