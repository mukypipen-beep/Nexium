package com.example.nicktab;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.awt.Desktop;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/** Dedicated settings and tools workspace for AI chat moderation. */
public final class AiModerationScreen extends Screen {
    private static final String[] SECTIONS = {
            "Общие", "Модели", "Фильтр", "Тест", "Опыт", "Стат."
    };

    private final Screen parent;
    private int selectedSection;
    private int px, py, pw, ph;
    private int contentY;
    private String status = "";
    private long clearArmedUntil;
    private EditBox apiKeyField;
    private EditBox primaryModelField;
    private EditBox fallbackModelField;
    private boolean connectionTestRunning;
    private boolean aiPipelineTestRunning;
    private boolean manualTestRunning;
    private String manualTestMessage = "";
    private String manualTestResult = "";
    private EditBox manualTestField;

    public AiModerationScreen(Screen parent) {
        super(Component.literal("Nexium - AI Moderation"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        pw = Math.min(480, Math.max(1, width - 24));
        ph = Math.min(460, Math.max(1, height - 20));
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        contentY = py + 78;
        rebuild();
    }

    private void addButton(int x, int y, int w, String label, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), button -> {
            action.run();
            rebuild();
        }).bounds(x, y, w, 20).build());
    }

    private void rebuild() {
        clearWidgets();
        apiKeyField = null;
        primaryModelField = null;
        fallbackModelField = null;
        manualTestField = null;

        int tabGap = 4;
        int tabWidth = Math.max(1, (pw - 24 - tabGap * 5) / 6);
        for (int i = 0; i < SECTIONS.length; i++) {
            final int tab = i;
            addButton(px + 12 + i * (tabWidth + tabGap), py + 43, tabWidth,
                    SECTIONS[i], () -> {
                        selectedSection = tab;
                        status = "";
                    });
        }

        int left = px + 24;
        int right = px + pw - 24;
        int wide = right - left;
        int y = contentY;

        switch (selectedSection) {
            case 0 -> {
                addButton(left, y, wide,
                        "ИИ-модерация · " + onOff(AiModerationSettings.isEnabled()),
                        () -> {
                            boolean enabled = !AiModerationSettings.isEnabled();
                            AiModerationSettings.setEnabled(enabled);
                            if (!enabled) status = "ИИ отключён. Необработанная очередь очищается.";
                            else status = "ИИ включён. Для анализа нужны доступные правила и API-ключ.";
                        });
                y += 29;
                addButton(left, y, wide,
                        "Автоматическое применение мутов · " + onOff(AiModerationSettings.isAutoMuteEnabled()),
                        () -> AiModerationSettings.setAutoMuteEnabled(!AiModerationSettings.isAutoMuteEnabled()));
                y += 29;
                addButton(left, y, wide,
                        "Минимальная уверенность · " + confidenceName(AiModerationSettings.getMinimumConfidence()),
                        () -> AiModerationSettings.setMinimumConfidence(nextConfidence(
                                AiModerationSettings.getMinimumConfidence())));
                y += 39;
                addButton(left, y, wide,
                        aiPipelineTestRunning ? "Полный тест AI выполняется..." : "Запустить полный тест AI",
                        () -> testAiPipeline());
                y += 29;
                addButton(left, y, wide, "Открыть журнал обнаружений",
                        () -> Minecraft.getInstance().gui.setScreen(new AiModerationJournalScreen(this)));
                y += 29;
                addButton(left, y, wide, "Открыть текущие правила сервера",
                        () -> Minecraft.getInstance().gui.setScreen(new RulesScreen(this, true)));
                y += 29;
                addButton(left, y, wide, "Открыть папку скриншотов Minecraft",
                        () -> openFolder(Minecraft.getInstance().gameDirectory.toPath().resolve("screenshots")));
            }
            case 1 -> {
                apiKeyField = new EditBox(font, left, y, wide, 20, Component.literal("OpenRouter API key"));
                apiKeyField.setMaxLength(256);
                apiKeyField.setValue(AiModerationSettings.getApiKey());
                addRenderableWidget(apiKeyField);
                y += 28;
                primaryModelField = new EditBox(font, left, y, wide, 20, Component.literal("Primary model"));
                primaryModelField.setMaxLength(180);
                primaryModelField.setValue(AiModerationSettings.getPrimaryModel());
                addRenderableWidget(primaryModelField);
                y += 28;
                fallbackModelField = new EditBox(font, left, y, wide, 20, Component.literal("Fallback model"));
                fallbackModelField.setMaxLength(180);
                fallbackModelField.setValue(AiModerationSettings.getFallbackModel());
                addRenderableWidget(fallbackModelField);
                y += 30;
                addButton(left, y, wide, "Сохранить настройки моделей",
                        () -> saveModels());
                y += 28;
                addButton(left, y, wide,
                        connectionTestRunning ? "Проверка OpenRouter..." : "Проверить соединение OpenRouter",
                        () -> testOpenRouter());
                y += 30;
                status = status.isBlank() ? "Ключ и названия моделей хранятся локально в config/nicktab." : status;
            }
            case 2 -> {
                addButton(left, y, wide,
                        "Глубина контекста · " + AiModerationSettings.getContextMinutes() + " мин",
                        () -> AiModerationSettings.setContextMinutes(
                                AiModerationSettings.getContextMinutes() >= 15
                                        ? 1 : AiModerationSettings.getContextMinutes() + 1));
                y += 29;
                addButton(left, y, wide,
                        "Время уведомления · " + AiModerationSettings.getNotificationSeconds() + " сек",
                        () -> AiModerationSettings.setNotificationSeconds(
                                AiModerationSettings.getNotificationSeconds() >= 60
                                        ? 5 : AiModerationSettings.getNotificationSeconds() + 5));
                y += 29;
                addButton(left, y, wide,
                        "Окно объединения эпизода · " + AiModerationSettings.getMergeWindowSeconds() + " сек",
                        () -> AiModerationSettings.setMergeWindowSeconds(
                                AiModerationSettings.getMergeWindowSeconds() >= 600
                                        ? 30 : AiModerationSettings.getMergeWindowSeconds() + 30));
                y += 39;
                addButton(left, y, wide, "Перезагрузить правила сервера",
                        () -> {
                            status = "Запрашиваю правила...";
                            ServerRules.loadOnOpen(data -> status = "Правила загружены.",
                                    changed -> status = changed ? "Правила обновились." : "Правила не изменились.");
                        });
                y += 31;
                status = status.isBlank()
                        ? "Источник: https://vexworld.ru/rules · при ошибке загрузки повтор через 5 минут."
                        : status;
            }
            case 3 -> {
                manualTestField = new EditBox(font, left, y, wide, 20, Component.literal("Тестовое сообщение"));
                manualTestField.setMaxLength(500);
                manualTestField.setValue(manualTestMessage);
                addRenderableWidget(manualTestField);
                y += 30;
                addButton(left, y, wide, manualTestRunning ? "Проверка выполняется..." : "Проверить сообщение",
                        () -> runManualMessageTest());
                y += 31;
                status = status.isBlank() ? "Проверка по правилам сервера. Без наказаний и записей." : status;
            }
            case 4 -> {
                addButton(left, y, wide, "Экспортировать базу опыта",
                        () -> exportExperience());
                y += 29;
                addButton(left, y, wide, "Импортировать базу опыта из config/nicktab/import/ai-experience.jsonl",
                        () -> importExperience());
                y += 29;
                String clearLabel = System.currentTimeMillis() < clearArmedUntil
                        ? "НАЖМИ ЕЩЁ РАЗ: ОЧИСТИТЬ ТОЛЬКО ОПЫТ"
                        : "Очистить базу опыта";
                addButton(left, y, wide, clearLabel, () -> clearExperience());
                y += 39;
                addButton(left, y, wide, "Открыть папку данных ИИ",
                        () -> openFolder(FabricLoader.getInstance().getConfigDir().resolve("nicktab")));
            }
            case 5 -> {
                addButton(left, y, wide,
                        "Запросы OpenRouter сегодня · " + AiModerationStats.dailyRequests()
                                + " / " + AiModerationStats.dailyRequestLimit(), () -> status = "Счётчик обновляется автоматически.");
                y += 29;
                addButton(left, y, wide,
                        "Подтверждено · " + AiModerationStats.acceptedCount()
                                + "    Ошибок ИИ · " + AiModerationStats.rejectedCount(),
                        () -> Minecraft.getInstance().gui.setScreen(new AiModerationJournalScreen(this)));
                y += 39;
                for (Map.Entry<String, AiModerationStats.ModelStats> entry
                        : AiModerationStats.modelStats().entrySet()) {
                    AiModerationStats.ModelStats stats = entry.getValue();
                    String label = clip(entry.getKey(), 36) + " · OK " + stats.successes()
                            + " / ошибок " + stats.failures()
                            + " / среднее " + stats.averageLatencyMs() + "мс";
                    addButton(left, y, wide, label, () -> status = "Статистика модели: " + entry.getKey());
                    y += 25;
                    if (y > py + ph - 60) break;
                }
            }
            default -> { }
        }

        addButton(px + 12, py + ph - 28, pw - 24, "← На главную",
                () -> NexiumTabs.open(this, NexiumTabs.HOME));
    }


    private void runManualMessageTest() {
        if (manualTestRunning || manualTestField == null) return;
        manualTestMessage = manualTestField.getValue().trim();
        if (manualTestMessage.isBlank()) { status = "Введи сообщение для проверки."; rebuild(); return; }
        manualTestRunning = true;
        manualTestResult = "Отправляю сообщение на анализ...";
        status = manualTestResult;
        rebuild();
        AiModerationService.testMessage(manualTestMessage, result -> {
            manualTestRunning = false;
            manualTestResult = result;
            status = result;
            if (Minecraft.getInstance().gui.screen() == this) rebuild();
        });
    }

    private void testAiPipeline() {
        if (aiPipelineTestRunning) return;
        aiPipelineTestRunning = true;
        status = "Проверяю API, JSON и сопоставление правил...";
        rebuild();
        AiModerationService.runDiagnosticTest(result -> {
            aiPipelineTestRunning = false;
            status = result;
            Notifier.show(result);
            if (Minecraft.getInstance().gui.screen() == this) rebuild();
        });
    }

    private boolean saveModels() {
        if (apiKeyField == null || primaryModelField == null || fallbackModelField == null) return false;
        String primaryModel = primaryModelField.getValue().trim();
        if (primaryModel.isBlank()) {
            status = "Укажи ID основной модели OpenRouter.";
            return false;
        }
        AiModerationSettings.setApiKey(apiKeyField.getValue());
        AiModerationSettings.setPrimaryModel(primaryModel);
        AiModerationSettings.setFallbackModel(fallbackModelField.getValue());
        status = "Настройки моделей сохранены.";
        return true;
    }

    private void testOpenRouter() {
        if (connectionTestRunning) return;
        if (!saveModels()) return;

        String apiKey = AiModerationSettings.getApiKey();
        String model = AiModerationSettings.getPrimaryModel();
        if (apiKey.isBlank()) {
            status = "Ошибка: сначала укажи API-ключ OpenRouter.";
            return;
        }
        if (!AiModerationStats.reserveRequest()) {
            status = "Ошибка: достигнут дневной лимит запросов Nexium.";
            return;
        }

        connectionTestRunning = true;
        status = "Проверяю OpenRouter: " + clip(model, 34) + "...";
        long started = System.currentTimeMillis();
        AiOpenRouterClient.testConnection(apiKey, model).whenComplete((ignored, error) -> {
            long elapsed = System.currentTimeMillis() - started;
            AiModerationStats.recordResult(model, error == null, elapsed);
            Minecraft.getInstance().execute(() -> {
                connectionTestRunning = false;
                status = error == null
                        ? "Успех: OpenRouter ответил (" + elapsed + " мс)."
                        : connectionError(error);
                if (Minecraft.getInstance().gui.screen() == this) rebuild();
            });
        });
    }

    private static String connectionError(Throwable error) {
        Throwable cause = error;
        while (cause.getCause() != null
                && (cause instanceof java.util.concurrent.CompletionException
                || cause instanceof java.util.concurrent.ExecutionException)) {
            cause = cause.getCause();
        }
        String message = cause.getMessage() == null ? "" : cause.getMessage();
        String lower = message.toLowerCase(java.util.Locale.ROOT);

        if (message.contains("HTTP 401"))
            return "Ошибка: OpenRouter отклонил API-ключ (401).";
        if (message.contains("HTTP 402"))
            return "Ошибка: на аккаунте OpenRouter недостаточно средств (402).";
        if (message.contains("HTTP 403"))
            return "Ошибка: нет доступа к выбранной модели (403).";
        if (message.contains("HTTP 404"))
            return "Ошибка: модель не найдена. Проверь её ID (404).";
        if (message.contains("HTTP 429"))
            return "Ошибка: превышен лимит запросов OpenRouter (429).";
        if (message.contains("HTTP 400") && (lower.contains("response_format")
                || lower.contains("json_object") || lower.contains("structured")))
            return "Ошибка: модель/провайдер не поддерживает JSON-режим (400).";
        if (message.contains("HTTP 400"))
            return "Ошибка: OpenRouter отклонил параметры запроса (400).";
        if (message.matches("(?s).*HTTP 5\\d\\d.*"))
            return "Ошибка: OpenRouter или провайдер временно недоступен.";
        if (cause instanceof java.net.http.HttpTimeoutException
                || lower.contains("timeout") || lower.contains("timed out"))
            return "Ошибка: OpenRouter не ответил вовремя (тайм-аут).";
        if (cause instanceof java.net.UnknownHostException
                || cause instanceof java.net.ConnectException
                || lower.contains("no route to host"))
            return "Ошибка: нет соединения с OpenRouter.";

        return "Ошибка OpenRouter: " + clip(message.isBlank()
                ? cause.getClass().getSimpleName() : message, 88);
    }

    private void exportExperience() {
        try {
            Path folder = FabricLoader.getInstance().getConfigDir()
                    .resolve("nicktab").resolve("export");
            Files.createDirectories(folder);
            Path target = folder.resolve("ai-experience-" + System.currentTimeMillis() + ".jsonl");
            AiExperienceStore.exportTo(target);
            status = "Экспорт завершён: " + target.getFileName();
        } catch (Exception error) {
            status = "Не удалось экспортировать опыт: " + error.getClass().getSimpleName();
        }
    }

    private void importExperience() {
        try {
            Path source = FabricLoader.getInstance().getConfigDir()
                    .resolve("nicktab").resolve("import").resolve("ai-experience.jsonl");
            int imported = AiExperienceStore.importFrom(source);
            status = "Импортировано новых примеров: " + imported;
        } catch (Exception error) {
            status = "Импорт не выполнен. Файл должен лежать в config/nicktab/import/ai-experience.jsonl";
        }
    }

    private void clearExperience() {
        long now = System.currentTimeMillis();
        if (now >= clearArmedUntil) {
            clearArmedUntil = now + 5_000L;
            status = "Для очистки нажми эту кнопку ещё раз в течение 5 секунд.";
            rebuild();
            return;
        }
        AiExperienceStore.clear();
        clearArmedUntil = 0L;
        status = "База опыта очищена. Журнал и статистика сохранены.";
    }

    private void openFolder(Path folder) {
        try {
            Files.createDirectories(folder);
            if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(folder.toFile());
            else status = "Открой папку вручную: " + folder;
        } catch (Exception error) {
            status = "Не удалось открыть папку: " + folder;
        }
    }

    private static String onOff(boolean value) { return value ? "ВКЛ" : "ВЫКЛ"; }

    private static String confidenceName(AiModerationSettings.Confidence value) {
        return switch (value) {
            case LOW -> "Низкая";
            case MEDIUM -> "Средняя";
            case HIGH -> "Высокая";
        };
    }

    private static AiModerationSettings.Confidence nextConfidence(AiModerationSettings.Confidence value) {
        return switch (value) {
            case LOW -> AiModerationSettings.Confidence.MEDIUM;
            case MEDIUM -> AiModerationSettings.Confidence.HIGH;
            case HIGH -> AiModerationSettings.Confidence.LOW;
        };
    }

    private static String clip(String value, int max) {
        if (value == null) return "";
        return value.length() <= max ? value : value.substring(0, max - 1) + "…";
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        UiTheme.drawPanel(graphics, px, py, pw, ph);
        boolean shadow = !UiTheme.light();
        graphics.text(font, "NEXIUM", px + 16, py + 6, UiTheme.accent(), shadow);
        graphics.text(font, "/  ИИ-модерация", px + 78, py + 6, UiTheme.text(), shadow);
        String state = AiModerationService.status();
        graphics.text(font, state, px + pw - 16 - font.width(state), py + 6,
                AiModerationSettings.isEnabled() ? 0xFF55C98A : UiTheme.muted(), shadow);

        int cardY = py + 70;
        UiTheme.drawCard(graphics, px + 12, cardY, pw - 24, ph - 110, false);
        graphics.text(font, clip(sectionDescription(), Math.max(12, (pw - 48) / 6)), px + 24, cardY + 9, UiTheme.muted(), shadow);
        if (selectedSection == 3 && !manualTestResult.isBlank()) {
            graphics.text(font, clip(manualTestResult, Math.max(12, (pw - 48) / 6)), px + 24, cardY + 34, UiTheme.accent(), shadow);
        }
        if (!status.isBlank()) {
            graphics.text(font, status, px + 24, py + ph - 54,
                    status.startsWith("Не удалось") || status.startsWith("Импорт не")
                            || status.startsWith("Ошибка")
                            ? 0xFFE06B72 : UiTheme.accent(), shadow);
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        ScreenTransition.draw(graphics, width, height);
    }

    private String sectionDescription() {
        return switch (selectedSection) {
            case 0 -> "Переключатели, полный тест AI и журнал обнаружений.";
            case 1 -> "OpenRouter API и выбор основной/резервной модели.";
            case 2 -> "Контекст, таймеры уведомлений и источник правил.";
            case 3 -> "Ручная проверка текста по правилам сервера без наказаний.";
            case 4 -> "Общий опыт всех моделей. Подтверждения и ошибки хранятся локально.";
            default -> "Статистика запросов и качества каждой модели.";
        };
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
