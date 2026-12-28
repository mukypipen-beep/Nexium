package com.example.nicktab;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/** Minimal asynchronous OpenAI-compatible OpenRouter client. */
public final class AiOpenRouterClient {
    private static final URI CHAT_COMPLETIONS =
            URI.create("https://openrouter.ai/api/v1/chat/completions");
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private AiOpenRouterClient() {}

    public static CompletableFuture<String> complete(
            String apiKey, String model, String systemPrompt, String userPrompt) {
        return complete(apiKey, model, systemPrompt, userPrompt, 450, 7);
    }

    public static CompletableFuture<String> complete(
            String apiKey, String model, String systemPrompt, String userPrompt,
            int maxTokens, int timeoutSeconds) {
        if (apiKey == null || apiKey.isBlank()) {
            return CompletableFuture.failedFuture(new IOException("API key is not configured"));
        }
        if (model == null || model.isBlank()) {
            return CompletableFuture.failedFuture(new IOException("Model is not configured"));
        }

        JsonObject payload = new JsonObject();
        payload.addProperty("model", model);
        payload.addProperty("temperature", 0.1);
        payload.addProperty("max_tokens", Math.max(128, Math.min(4096, maxTokens)));

        JsonArray messages = new JsonArray();
        JsonObject system = new JsonObject();
        system.addProperty("role", "system");
        system.addProperty("content", systemPrompt);
        messages.add(system);

        JsonObject user = new JsonObject();
        user.addProperty("role", "user");
        user.addProperty("content", userPrompt);
        messages.add(user);
        payload.add("messages", messages);

        // Nemotron 3.5 Lightning (free) does not support response_format.
        // Its prompts still request JSON and the response is validated below.
        if (!model.trim().equalsIgnoreCase("nvidia/nemotron-3.5-lightning:free")) {
            JsonObject responseFormat = new JsonObject();
            responseFormat.addProperty("type", "json_object");
            payload.add("response_format", responseFormat);
        }

        HttpRequest request = HttpRequest.newBuilder(CHAT_COMPLETIONS)
                .timeout(Duration.ofSeconds(Math.max(6, Math.min(30, timeoutSeconds))))
                .header("Authorization", "Bearer " + apiKey.trim())
                .header("Content-Type", "application/json")
                .header("HTTP-Referer", "https://github.com/mukypipen-beep/Nexium")
                .header("X-Title", "Nexium AI Chat Moderation")
                .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
                .build();

        return CLIENT.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenApply(response -> {
                    if (response.statusCode() < 200 || response.statusCode() >= 300) {
                        String retryAfter = response.headers().firstValue("Retry-After").orElse("");
                        String resetAt = response.headers().firstValue("X-RateLimit-Reset").orElse("");
                        String rateHeaders = (!retryAfter.isBlank() || !resetAt.isBlank())
                                ? " [Retry-After=" + retryAfter + "; X-RateLimit-Reset=" + resetAt + "]" : "";
                        throw new CompletionException(new IOException(
                                "OpenRouter HTTP " + response.statusCode() + rateHeaders + ": "
                                        + shortMessage(response.body())));
                    }
                    try {
                        JsonObject root = JsonParser.parseString(response.body()).getAsJsonObject();
                        JsonArray choices = root.getAsJsonArray("choices");
                        if (choices == null || choices.size() == 0) {
                            throw new IOException("OpenRouter returned no choices");
                        }
                        JsonObject choice = choices.get(0).getAsJsonObject();
                        JsonObject choiceError = choice.has("error") && choice.get("error").isJsonObject()
                                ? choice.getAsJsonObject("error") : null;
                        if (root.has("error") && root.get("error").isJsonObject()) {
                            JsonObject rootError = root.getAsJsonObject("error");
                            throw new IOException("OpenRouter generation error: "
                                    + shortMessage(rootError.has("message")
                                        ? rootError.get("message").getAsString() : rootError.toString()));
                        }
                        if (choiceError != null) {
                            throw new IOException("OpenRouter generation error: "
                                    + shortMessage(choiceError.has("message")
                                        ? choiceError.get("message").getAsString() : choiceError.toString()));
                        }
                        JsonObject message = choice.has("message") && choice.get("message").isJsonObject()
                                ? choice.getAsJsonObject("message") : null;
                        String finishReason = choice.has("finish_reason") && !choice.get("finish_reason").isJsonNull()
                                ? choice.get("finish_reason").getAsString() : "unknown";
                        if (message == null || message.get("content") == null
                                || message.get("content").isJsonNull()) {
                            throw emptyResponseError(finishReason);
                        }
                        String responseText = message.get("content").getAsString();
                        if (responseText == null || responseText.isBlank()) {
                            throw emptyResponseError(finishReason);
                        }
                        String cleaned = stripCodeFence(responseText.trim());
                        JsonObject parsed = JsonParser.parseString(cleaned).getAsJsonObject();
                        if (parsed.getAsJsonArray("detections") == null) {
                            throw new IOException("OpenRouter response has no detections array");
                        }
                        return cleaned;
                    } catch (RuntimeException | IOException error) {
                        throw new CompletionException(error);
                    }
                });
    }

    /**
     * Sends a minimal real completion through the configured model and validates the
     * same JSON envelope required by the moderation pipeline.
     */
    public static CompletableFuture<Void> testConnection(String apiKey, String model) {
        return complete(apiKey, model,
                "Ты выполняешь техническую проверку OpenRouter. Верни только JSON-объект "
                        + "{\"detections\":[]}. Не добавляй пояснений.",
                "Проверка соединения. Верни ровно {\"detections\":[]} и ничего больше.")
                .thenApply(ignored -> null);
    }

    private static IOException emptyResponseError(String finishReason) {
        if ("length".equalsIgnoreCase(finishReason)) {
            return new IOException("OpenRouter returned empty content (finish_reason=length): "
                    + "the model likely used its output-token limit for reasoning; increase max_tokens "
                    + "or use a model with shorter reasoning");
        }
        return new IOException("OpenRouter returned empty content (finish_reason="
                + shortMessage(finishReason) + ")");
    }

    private static String shortMessage(String body) {
        if (body == null || body.isBlank()) return "empty response";
        String clean = body.replaceAll("\\s+", " ").trim();
        return clean.length() > 240 ? clean.substring(0, 240) : clean;
    }

    private static String stripCodeFence(String value) {
        String fence = "\u0060\u0060\u0060";
        String clean = value;
        if (clean.startsWith(fence)) {
            int firstBreak = clean.indexOf('\n');
            int lastFence = clean.lastIndexOf(fence);
            if (firstBreak >= 0 && lastFence > firstBreak) {
                clean = clean.substring(firstBreak + 1, lastFence).trim();
            }
        }
        return clean;
    }
}
