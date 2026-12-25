package cinematch;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import cinematch.services.TelegramNotificationService;

public class MonitoringMain {

    private static final String BACKEND_URL = env("BACKEND_URL", "http://localhost:8080");
    private static final String AI_URL = env("AI_SERVICE_URL", "http://127.0.0.1:8000");
    
    private static final int CHECK_INTERVAL_SECONDS = Integer.parseInt(env("CHECK_INTERVAL_SECONDS", "60"));

    private static final int BACKEND_FAILURE_LIMIT = 3;
    private static final int DATABASE_FAILURE_LIMIT = 2;
    private static final int AI_FAILURE_LIMIT = 3;
    private static final int MAX_SERVER_ERRORS_5M = 10;
    private static final double MAX_RECOMMEND_MS_5M = 3000;
    private static final int MAX_BACKEND_ERRORS_5M = 10;
    private static final double MAX_BACKEND_LATENCY_MS_5M = 3000;
    private static final double MAX_GEMINI_FAILURE_RATE_10M = 0.10;
    private static final int MAX_FAILED_LOGINS = 10;
    private static final int MIN_RECOMMENDATION_REQUESTS_24H = 5;


    private final TelegramNotificationService telegram;
    private final HttpClient httpClient;
    private final ObjectMapper mapper = new ObjectMapper();
    private final ScheduledExecutorService scheduler;

    
    private final Map<String, Integer> failures = new HashMap<>();
    private final Map<String, Boolean> active = new HashMap<>();

    public MonitoringMain() {
        telegram = new TelegramNotificationService();

        httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();

        scheduler = Executors.newSingleThreadScheduledExecutor();
    }

    public void start() {
        System.out.println("CineMatch monitoring started.");
        System.out.println("Backend: " + BACKEND_URL + " | AI service: " + AI_URL);
        System.out.println("Checking every " + CHECK_INTERVAL_SECONDS + " seconds.");

        scheduler.scheduleAtFixedRate(
                this::runChecks,
                0,
                CHECK_INTERVAL_SECONDS,
                TimeUnit.SECONDS
        );
    }

    private void runChecks() {
        try {
            System.out.println("Running CineMatch checks...");

            boolean backendUp = checkHealth("backend", BACKEND_URL + "/health", BACKEND_FAILURE_LIMIT);
            if (backendUp) {
                checkHealth("database", BACKEND_URL + "/health/db", DATABASE_FAILURE_LIMIT);

                checkBackendStats();
            } else {
                System.out.println("Skipping database check because backend is unreachable.");
            }

            boolean aiUp = checkHealth("ai_service", AI_URL + "/health", AI_FAILURE_LIMIT);
            if (aiUp) {
                checkAiStats();
            }
        } catch (Exception e) {
            System.out.println("Check run failed: " + e.getMessage());
        }
    }

   
    private boolean checkHealth(String name, String url, int limit) {
        boolean ok = isHealthy(url);
        int count = 0;
        if (ok) {
            failures.put(name, 0);
        } else {
            count = failures.merge(name, 1, Integer::sum);
        }

        evaluate(name + "_health", !ok && count >= limit,
                "[ALERT] " + name + "_health failed " + count + " checks in a row (threshold: " + limit + ")",
                "[RECOVERY] " + name + "_health is back to normal");
        return ok;
    }

    private boolean isHealthy(String url) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            return response.statusCode() >= 200 && response.statusCode() < 300;

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (Exception e) {
            System.out.println("Health check failed for " + url + ": " + e.getMessage());
            return false;
        }
    }

    private void checkBackendStats() {
        JsonNode response = getJson(BACKEND_URL + "/monitoring/stats");

        if (response == null) {
            return;
        }

        // Respond.ok() puts the actual statistics inside "data".
        JsonNode stats = response.path("data");

        int errors = stats.path("errors_5xx_last_5m").asInt(0);

        evaluate(
                "backend_errors_5xx",
                errors > MAX_BACKEND_ERRORS_5M,
                "[ALERT] Backend HTTP 5xx errors = " + errors
                        + " in the last 5 minutes (threshold: "
                        + MAX_BACKEND_ERRORS_5M + ")",
                "[RECOVERY] Backend HTTP 5xx errors = " + errors
                        + ", back under " + MAX_BACKEND_ERRORS_5M
        );

        double latency = stats.path("backend_latency_ms_avg_5m").asDouble(0);

        evaluate(
                "backend_latency",
                latency > MAX_BACKEND_LATENCY_MS_5M,
                String.format(
                        Locale.ROOT,
                        "[WARNING] Backend average response time = %.0f ms "
                                + "(threshold: %.0f ms)",
                        latency,
                        MAX_BACKEND_LATENCY_MS_5M
                ),
                String.format(
                        Locale.ROOT,
                        "[RECOVERY] Backend average response time = %.0f ms, "
                                + "back under %.0f ms",
                        latency,
                        MAX_BACKEND_LATENCY_MS_5M
                )
        );

        int failedAccounts = stats
                .path("accounts_over_failed_login_threshold")
                .asInt(0);

        evaluate(
                "failed_logins",
                failedAccounts > 0,
                "[ALERT] Failed login attempts: " + failedAccounts
                        + " account(s) reached 10 failed attempts "
                        + "within 5 minutes (threshold: "
                        + MAX_FAILED_LOGINS + " per account)",
                "[RECOVERY] No accounts currently exceed the failed-login threshold."
        );

        int recommendationRequests = stats
            .path("recommendation_requests_last_24h")
            .asInt(0);
        
        evaluate(
            "recommendation_usage",
            recommendationRequests < MIN_RECOMMENDATION_REQUESTS_24H,
            "[WARNING] Low recommendation usage: "
                    + recommendationRequests
                    + " successful requests in the last 24 hours "
                    + "(threshold: "
                    + MIN_RECOMMENDATION_REQUESTS_24H + ")",
            "[RECOVERY] Recommendation usage is back to "
                    + recommendationRequests
                    + " requests in the last 24 hours."
        );
    }

    
    private void checkAiStats() {
        JsonNode stats = getJson(AI_URL + "/stats");
        if (stats == null) {
            return;
        }

        int errors = stats.path("errors_5xx_last_5m").asInt(0);
        evaluate("ai_errors_5xx", errors > MAX_SERVER_ERRORS_5M,
                "[ALERT] errors_5xx_last_5m = " + errors + " (threshold: " + MAX_SERVER_ERRORS_5M + ")",
                "[RECOVERY] errors_5xx_last_5m = " + errors + ", back under " + MAX_SERVER_ERRORS_5M);

        Double latency = number(stats.path("recommend_latency_ms_avg_5m"));
        double latencyMs = latency == null ? 0 : latency;
        evaluate("ai_latency", latencyMs > MAX_RECOMMEND_MS_5M,
                String.format(Locale.ROOT,
                        "[WARNING] recommend_latency_ms_avg_5m = %.0f ms (threshold: %.0f ms)",
                        latencyMs, MAX_RECOMMEND_MS_5M),
                String.format(Locale.ROOT,
                        "[RECOVERY] recommend_latency_ms_avg_5m = %.0f ms, back under %.0f ms",
                        latencyMs, MAX_RECOMMEND_MS_5M));

        JsonNode gemini = stats.path("gemini");
        Double rate = number(gemini.path("failure_rate_10m"));
        double ratePct = rate == null ? 0 : rate * 100;
        String lastError = gemini.path("last_error").asText("none");
        evaluate("ai_gemini", rate != null && rate > MAX_GEMINI_FAILURE_RATE_10M,
                String.format(Locale.ROOT,
                        "[WARNING] gemini_failure_rate_10m = %.0f%% (threshold: %.0f%%). Last error: %s. "
                                + "Recommendations are shown without explanations.",
                        ratePct, MAX_GEMINI_FAILURE_RATE_10M * 100, lastError),
                String.format(Locale.ROOT,
                        "[RECOVERY] gemini_failure_rate_10m = %.0f%%, back under %.0f%%",
                        ratePct, MAX_GEMINI_FAILURE_RATE_10M * 100));

    }

    private void evaluate(String rule, boolean breached, String alertMessage, String recoveryMessage) {
        boolean wasActive = active.getOrDefault(rule, false);
        if (breached && !wasActive) {
            send(alertMessage);
            active.put(rule, true);
        } else if (!breached && wasActive) {
            send(recoveryMessage);
            active.put(rule, false);
        }
    }

    private void send(String message) {
        System.out.println(message);
        try {
            telegram.sendMessage(message);
        } catch (Exception e) {
            System.out.println("Could not send to Telegram: " + e.getMessage());
        }
    }

    private JsonNode getJson(String url) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                return null;
            }
            return mapper.readTree(response.body());

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (Exception e) {
            System.out.println("Could not read " + url + ": " + e.getMessage());
            return null;
        }
    }

    private static Double number(JsonNode node) {
        return node.isNumber() ? node.asDouble() : null;
    }

    private static String env(String name, String fallback) {
        return System.getenv().getOrDefault(name, fallback);
    }

    public static void main(String[] args) {
        MonitoringMain monitoring = new MonitoringMain();

        Runtime.getRuntime().addShutdownHook(
                new Thread(() -> monitoring.scheduler.shutdown())
        );

        monitoring.start();
    }
}