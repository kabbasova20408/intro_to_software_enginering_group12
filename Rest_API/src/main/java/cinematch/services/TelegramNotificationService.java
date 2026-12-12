
package cinematch.services;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

public class TelegramNotificationService {

    private final String botToken;
    private final String chatId;

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public TelegramNotificationService() {
        this.botToken = System.getenv("TELEGRAM_BOT_TOKEN");
        this.chatId = System.getenv("TELEGRAM_CHAT_ID");

        if (botToken == null || botToken.isBlank()) {
            throw new IllegalStateException(
                    "TELEGRAM_BOT_TOKEN environment variable is missing."
            );
        }

        if (chatId == null || chatId.isBlank()) {
            throw new IllegalStateException(
                    "TELEGRAM_CHAT_ID environment variable is missing."
            );
        }

        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();

        this.objectMapper = new ObjectMapper();
    }

    public void sendMessage(String message) {
        try {
            String url = "https://api.telegram.org/bot"
                    + botToken + "/sendMessage";

            String requestBody = objectMapper.writeValueAsString(
                    Map.of(
                            "chat_id", chatId,
                            "text", message
                    )
            );

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(15))
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            JsonNode responseJson = objectMapper.readTree(response.body());

            if (response.statusCode() != 200
                    || !responseJson.path("ok").asBoolean()) {
                throw new IllegalStateException(
                        "Telegram message failed: " + response.body()
                );
            }

            System.out.println("Telegram notification sent successfully!");

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(
                    "Telegram request was interrupted.", e
            );

        } catch (Exception e) {
            throw new IllegalStateException(
                    "Could not send Telegram notification.", e
            );
        }
    }
}
