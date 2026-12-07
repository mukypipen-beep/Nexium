package com.example.nicktab;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.UUID;

public final class DiscordWebhook {
    private static final String WEBHOOK_USERNAME = "Dezera";
    private static final String WEBHOOK_AVATAR_URL = "https://raw.githubusercontent.com/mukypipen-beep/Nexium/cleanup/project-structure/src/main/resources/assets/nicktab/icon.png";
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private DiscordWebhook() {
    }

    public static void sendEvidence(String webhook, String text, Path screenshot)
            throws IOException, InterruptedException {
        if (screenshot == null || !Files.isRegularFile(screenshot)) {
            throw new IOException("Screenshot unavailable");
        }

        String boundary = "----NexiumBoundary" + UUID.randomUUID().toString().replace("-", "");
        ByteArrayOutputStream body = new ByteArrayOutputStream();

        write(body, "--" + boundary + "\r\n");
        write(body, "Content-Disposition: form-data; name=\"payload_json\"\r\n");
        write(body, "Content-Type: application/json; charset=UTF-8\r\n\r\n");
        write(body, "{\"username\":\"" + jsonEscape(WEBHOOK_USERNAME) + "\",\"avatar_url\":\"" + jsonEscape(WEBHOOK_AVATAR_URL) + "\",\"content\":\"" + jsonEscape(text) + "\"}\r\n");

        String fileName = screenshot.getFileName().toString().replace("\"", "_");
        write(body, "--" + boundary + "\r\n");
        write(body, "Content-Disposition: form-data; name=\"files[0]\"; filename=\"" + fileName + "\"\r\n");
        write(body, "Content-Type: image/png\r\n\r\n");
        Files.copy(screenshot, body);
        write(body, "\r\n--" + boundary + "--\r\n");

        post(webhook, "multipart/form-data; boundary=" + boundary,
                body.toByteArray());
    }

    public static void sendText(String webhook, String text)
            throws IOException, InterruptedException {
        String payload = "{\"username\":\"" + jsonEscape(WEBHOOK_USERNAME) + "\",\"avatar_url\":\"" + jsonEscape(WEBHOOK_AVATAR_URL) + "\",\"content\":\"" + jsonEscape(text) + "\"}";
        post(webhook, "application/json; charset=UTF-8",
                payload.getBytes(StandardCharsets.UTF_8));
    }

    public static void sendImage(String webhook, Path screenshot)
            throws IOException, InterruptedException {
        if (screenshot == null || !Files.isRegularFile(screenshot)) {
            throw new IOException("Screenshot unavailable");
        }

        String boundary = "----NexiumBoundary" + UUID.randomUUID().toString().replace("-", "");
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        write(body, "--" + boundary + "\r\n");
        write(body, "Content-Disposition: form-data; name=\"payload_json\"\r\n");
        write(body, "Content-Type: application/json; charset=UTF-8\r\n\r\n");
        write(body, "{\"username\":\"" + jsonEscape(WEBHOOK_USERNAME) + "\",\"avatar_url\":\"" + jsonEscape(WEBHOOK_AVATAR_URL) + "\",\"content\":\"\"}\r\n");

        String fileName = screenshot.getFileName().toString().replace("\"", "_");
        write(body, "--" + boundary + "\r\n");
        write(body, "Content-Disposition: form-data; name=\"files[0]\"; filename=\"" + fileName + "\"\r\n");
        write(body, "Content-Type: image/png\r\n\r\n");
        Files.copy(screenshot, body);
        write(body, "\r\n--" + boundary + "--\r\n");

        post(webhook, "multipart/form-data; boundary=" + boundary, body.toByteArray());
    }

    public static void sendTest(String webhook)
            throws IOException, InterruptedException {
        String payload = "{\"username\":\"" + jsonEscape(WEBHOOK_USERNAME) + "\",\"avatar_url\":\"" + jsonEscape(WEBHOOK_AVATAR_URL) + "\",\"content\":\"Nexium: проверка Discord webhook — подключение работает.\"}";
        post(webhook, "application/json; charset=UTF-8",
                payload.getBytes(StandardCharsets.UTF_8));
    }

    private static void post(String webhook, String contentType, byte[] body)
            throws IOException, InterruptedException {
        if (!ModSettings.isValidDiscordWebhookUrl(webhook) || webhook == null
                || webhook.isBlank()) {
            throw new IOException("Invalid webhook URL");
        }

        HttpRequest request = HttpRequest.newBuilder(URI.create(webhook.trim()))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", contentType)
                .header("User-Agent", "Nexium-Minecraft-Mod")
                .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                .build();

        HttpResponse<Void> response = CLIENT.send(
                request, HttpResponse.BodyHandlers.discarding()
        );

        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IOException("Discord returned HTTP " + response.statusCode());
        }
    }

    private static void write(ByteArrayOutputStream output, String value)
            throws IOException {
        output.write(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String jsonEscape(String value) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> result.append("\\\"");
                case '\\' -> result.append("\\\\");
                case '\n' -> result.append("\\n");
                case '\r' -> result.append("\\r");
                case '\t' -> result.append("\\t");
                default -> {
                    if (c < 0x20) {
                        result.append(String.format("\\u%04x", (int) c));
                    } else {
                        result.append(c);
                    }
                }
            }
        }
        return result.toString();
    }
}
