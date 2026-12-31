package com.example.nicktab;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/** Dedicated settings and tools workspace for AI chat moderation. */
public final class AiModerationScreen extends Screen {
    private static final String[] SECTIONS = {
            "Общие", "Модели", "Фильтр", "Тест", "Опыт", "Стат.", "Команда"
    };

    private final Screen parent;
    private int selectedSection;
    private int px, py, pw, ph;
    private int contentY;
    private String status = "";
    private long clearArmedUntil;
    private EditBox ollamaEndpointField;
    private EditBox ollamaModelField;
    private EditBox groqField;
    private EditBox geminiField;
    private EditBox cloudflareTokenField;
    private EditBox cloudflareAccountField;
    private boolean showKeys;
    private String groqSecret = "";
    private String geminiSecret = "";
    private String cloudflareSecret = "";
    private boolean connectionTestRunning;
    private boolean aiPipelineTestRunning;
    private boolean manualTestRunning;
    private String manualTestMessage = "";
    private String manualTestResult = "";
    private EditBox manualTestField;
    private int statusScrollOffset;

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
        ollamaEndpointField = null;
        ollamaModelField = null;
        groqField = null;
        geminiField = null;
        cloudflareTokenField = null;
        cloudflareAccountField = null;
        manualTestField = null;

        int tabGap = 4;
        int tabWidth = Math.max(1, (pw - 24 - tabGap * 6) / 7);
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
                            else status = "ИИ включён. Для анализа нужны доступные правила и хотя бы один API-ключ.";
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
                addButton(left, y, wide,
                        "Основная модель Ollama · " + onOff(AiModerationSettings.isOllamaEnabled()),
                        () -> {
                            captureVisibleSecrets();
                            AiModerationSettings.setOllama(!AiModerationSettings.isOllamaEnabled(),
                                    ollamaEndpointField == null ? AiModerationSettings.getOllamaEndpoint() : ollamaEndpointField.getValue(),
                                    ollamaModelField == null ? AiModerationSettings.getOllamaModel() : ollamaModelField.getValue());
                            status = AiModerationSettings.isOllamaEnabled()
                                    ? "Ollama включена как основной провайдер."
                                    : "Ollama выключена; используются только резервные API.";
                        });
                y += 27;

                int gap = 6;
                int half = (wide - gap) / 2;
                ollamaEndpointField = providerField(left, y + 12, half, "Ollama endpoint",
                        AiModerationSettings.getOllamaEndpoint());
                ollamaModelField = providerField(left + half + gap, y + 12, half, "Ollama model",
                        AiModerationSettings.getOllamaModel());
                y += 40;

                groqSecret = AiModerationSettings.getGroqApiKey();
                geminiSecret = AiModerationSettings.getGeminiApiKey();
                groqField = providerField(left, y + 12, half, "Groq API key",
                        showKeys ? groqSecret : maskKey(groqSecret));
                geminiField = providerField(left + half + gap, y + 12, half, "Gemini API key",
                        showKeys ? geminiSecret : maskKey(geminiSecret));
                y += 40;

                cloudflareSecret = AiModerationSettings.getCloudflareApiToken();
                cloudflareTokenField = providerField(left, y + 12, half, "Cloudflare API token",
                        showKeys ? cloudflareSecret : maskKey(cloudflareSecret));
                cloudflareAccountField = providerField(left + half + gap, y + 12, half,
                        "Cloudflare Account ID", AiModerationSettings.getCloudflareAccountId());
                y += 40;

                addButton(left, y, wide, "Сохранить настройки моделей и API", () -> saveProviders());
                y += 26;
                addButton(left, y, wide,
                        connectionTestRunning ? "Проверка провайдеров..." : "Проверить цепочку AI-провайдеров",
                        () -> testProviders());
                y += 26;
                addButton(left, y, wide,
                        "Порядок резервных API · " + AiModerationSettings.getCloudProviderOrder().replace(",", " → ")
                                + " (нажми для смены)",
                        () -> AiModerationSettings.rotateCloudProviderOrder());
                y += 26;
                addRenderableWidget(Button.builder(Component.literal(showKeys ? "Скрыть ключи" : "Показать ключи"), button -> {
                    if (showKeys) {
                        captureVisibleSecrets();
                        showKeys = false;
                        if (groqField != null) groqField.setValue(maskKey(groqSecret));
                        if (geminiField != null) geminiField.setValue(maskKey(geminiSecret));
                        if (cloudflareTokenField != null) cloudflareTokenField.setValue(maskKey(cloudflareSecret));
                    } else {
                        showKeys = true;
                        if (groqField != null) groqField.setValue(groqSecret);
                        if (geminiField != null) geminiField.setValue(geminiSecret);
                        if (cloudflareTokenField != null) cloudflareTokenField.setValue(cloudflareSecret);
                    }
                    button.setMessage(Component.literal(showKeys ? "Скрыть ключи" : "Показать ключи"));
                }).bounds(left, y, wide, 20).build());
                status = status.isBlank()
                        ? "Локальная Ollama — основная. При сбое сообщения, включая ЛС, могут перейти резервным облачным API."
                        : status;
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
                addButton(left, y, wide, "Подтянуть наказания из локального журнала для рецидивов",
                        () -> {
                            int imported = PunishLog.reloadLocalJournalForRecidivism();
                            status = "Локальный журнал перечитан. Найдено наказаний с правилами после даты вайпа: "
                                    + imported + ". Повторный импорт не создаёт дубликаты.";
                        });
                y += 29;
                addButton(left, y, wide, "Импортировать муты из локального журнала наказаний",
                        () -> {
                            int imported = AiModerationService.importHistoricalMutes();
                            status = "Добавлено новых примеров мутов: " + imported
                                    + ". Старые записи не содержат исходные скриншоты и чат.";
                        });
                y += 29;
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
            case 6 -> {
                addButton(left, y, wide, "Открыть базу участников команды",
                        () -> openFolder(TeamRosterStore.folder()));
                y += 29;
                addButton(left, y, wide, "Очистить кэш рангов",
                        () -> { TeamRosterStore.clear(); status = "Кэш рангов очищен."; });
                y += 39;
                status = status.isBlank()
                        ? "Ранги определяются по префиксу чата и сохраняются локально. Командных участников: "
                            + TeamRosterStore.size() + "."
                        : status;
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
        statusScrollOffset = 0;
        rebuild();
        AiModerationService.testMessage(manualTestMessage, result -> {
            manualTestRunning = false;
            manualTestResult = result;
            status = result;
            statusScrollOffset = 0;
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

    private EditBox providerField(int x, int y, String label, String value) {
        return providerField(x, y, Math.max(1, pw - 48), label, value);
    }

    private EditBox providerField(int x, int y, int fieldWidth, String label, String value) {
        EditBox field = new EditBox(font, x, y, Math.max(1, fieldWidth), 20, Component.literal(label));
        field.setMaxLength(512);
        field.setValue(value);
        addRenderableWidget(field);
        return field;
    }

    private static String maskKey(String value) {
        return value == null || value.isBlank() ? "" : "••••••••••••••••";
    }

    private void captureVisibleSecrets() {
        if (groqField != null && (showKeys || !groqField.getValue().contains("•")))
            groqSecret = groqField.getValue();
        if (geminiField != null && (showKeys || !geminiField.getValue().contains("•")))
            geminiSecret = geminiField.getValue();
        if (cloudflareTokenField != null && (showKeys || !cloudflareTokenField.getValue().contains("•")))
            cloudflareSecret = cloudflareTokenField.getValue();
    }

    private boolean saveProviders() {
        if (ollamaEndpointField == null || ollamaModelField == null || groqField == null
                || geminiField == null || cloudflareTokenField == null || cloudflareAccountField == null)
            return false;
        captureVisibleSecrets();
        AiModerationSettings.setOllama(AiModerationSettings.isOllamaEnabled(),
                ollamaEndpointField.getValue(), ollamaModelField.getValue());
        AiModerationSettings.setProviders(groqSecret, geminiSecret,
                cloudflareSecret, cloudflareAccountField.getValue());
        status = "Настройки моделей и API сохранены локально в config/nicktab.";
        return true;
    }

    private void testProviders() {
        if (connectionTestRunning || !saveProviders()) return;
        if (!AiModerationSettings.hasApiKey()) {
            status = "Сначала добавь хотя бы один API-ключ. Для Cloudflare нужны токен и Account ID.";
            return;
        }
        connectionTestRunning = true;
        status = "Проверяю подключённые провайдеры по очереди...";
        long started = System.currentTimeMillis();
        AiProviderClient.testConnection().whenComplete((ignored, error) -> {
            long elapsed = System.currentTimeMillis() - started;
            Minecraft.getInstance().execute(() -> {
                connectionTestRunning = false;
                status = error == null
                        ? "Успех: один из подключённых API ответил (" + elapsed + " мс)."
                        : connectionError(error);
                if (Minecraft.getInstance().gui.screen() == this) rebuild();
            });
        });
    }

    private static String connectionError(Throwable error) {
        Throwable cause = error;
        while (cause.getCause() != null
                && (cause instanceof java.util.concurrent.CompletionException
                || cause instanceof java.util.concurrent.ExecutionException)) cause = cause.getCause();
        String message = cause.getMessage() == null ? "" : cause.getMessage();
        return "Не удалось подключиться ни к одному API: " + clip(message, 150);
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
            Path target = folder.toAbsolutePath().normalize();
            Files.createDirectories(target);
            String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
            if (os.contains("win")) {
                new ProcessBuilder("explorer.exe", target.toString()).start();
            } else if (java.awt.Desktop.isDesktopSupported()) {
                java.awt.Desktop.getDesktop().open(target.toFile());
            } else {
                status = "Не удалось запустить файловый менеджер для: " + target;
            }
        } catch (Exception error) {
            status = "Не удалось открыть папку: " + folder.getFileName()
                    + " (" + error.getClass().getSimpleName() + ")";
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
        if (selectedSection != 1) {
            graphics.text(font, clip(sectionDescription(), Math.max(12, (pw - 48) / 6)),
                    px + 24, cardY + 9, UiTheme.muted(), shadow);
        }
        if (selectedSection == 6) {
            int rowY = contentY + 12;
            graphics.text(font, "СОХРАНЁННЫЕ УЧАСТНИКИ: " + TeamRosterStore.size(), px + 24, rowY, UiTheme.text(), shadow);
            rowY += 22;
            for (TeamRosterStore.Member member : TeamRosterStore.members()) {
                if (rowY > py + ph - 70) break;
                String line = member.nickname() + "  ·  " + member.rank();
                graphics.text(font, clip(line, Math.max(12, pw / 6)), px + 24, rowY, UiTheme.text(), shadow);
                rowY += 16;
            }
        }
        if (selectedSection == 1) {
            int labelX = px + 24;
            int labelY = contentY;
            int gap = 6;
            int half = (pw - 48 - gap) / 2;
            graphics.text(font, "Ollama endpoint", labelX, labelY + 28, UiTheme.text(), shadow);
            graphics.text(font, "Модель Ollama", labelX + half + gap, labelY + 28, UiTheme.text(), shadow);
            graphics.text(font, "Groq · console.groq.com/keys", labelX, labelY + 68, UiTheme.text(), shadow);
            graphics.text(font, "Gemini · aistudio.google.com/apikey",
                    labelX + half + gap, labelY + 68, UiTheme.text(), shadow);
            graphics.text(font, "Cloudflare · API Token", labelX, labelY + 108, UiTheme.text(), shadow);
            graphics.text(font, "Cloudflare · Account ID",
                    labelX + half + gap, labelY + 108, UiTheme.text(), shadow);
        }
        if (!status.isBlank()) {
            int statusColor = status.startsWith("Не удалось") || status.startsWith("Импорт не")
                    || status.startsWith("Ошибка") ? 0xFFE06B72 : UiTheme.accent();
            int statusX = px + 24;
            int statusWidth = Math.max(40, pw - 48);
            java.util.List<String> lines = wrapStatus(status, statusWidth);

            if (selectedSection == 3) {
                int statusY = contentY + 64;
                int statusBottom = py + ph - 40;
                int visibleLines = Math.max(1, (statusBottom - statusY - 12) / 10);
                int maxScroll = Math.max(0, lines.size() - visibleLines);
                statusScrollOffset = Math.max(0, Math.min(statusScrollOffset, maxScroll));
                UiTheme.drawCard(graphics, statusX - 8, statusY - 8,
                        statusWidth + 16, statusBottom - statusY + 8, false);
                for (int i = 0; i < visibleLines && statusScrollOffset + i < lines.size(); i++) {
                    graphics.text(font, lines.get(statusScrollOffset + i),
                            statusX, statusY + i * 10, statusColor, shadow);
                }
                if (maxScroll > 0) {
                    String hint = "Прокрутка: " + (statusScrollOffset + 1) + "-"
                            + Math.min(lines.size(), statusScrollOffset + visibleLines)
                            + " / " + lines.size();
                    graphics.text(font, hint, statusX, statusBottom - 8, UiTheme.muted(), shadow);
                }
            } else {
                int statusY = py + ph - 61;
                int visibleLines = 3;
                int maxScroll = Math.max(0, lines.size() - visibleLines);
                statusScrollOffset = Math.max(0, Math.min(statusScrollOffset, maxScroll));
                for (int i = 0; i < visibleLines && statusScrollOffset + i < lines.size(); i++) {
                    graphics.text(font, lines.get(statusScrollOffset + i),
                            statusX, statusY + i * 10, statusColor, shadow);
                }
                if (maxScroll > 0) {
                    graphics.text(font, "↕", px + pw - 22, statusY + 10, UiTheme.muted(), shadow);
                }
            }
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        ScreenTransition.draw(graphics, width, height);
    }

    private java.util.List<String> wrapStatus(String value, int maxWidth) {
        java.util.List<String> result = new java.util.ArrayList<>();
        if (value == null || value.isBlank()) return result;
        for (String paragraph : value.split("\\R", -1)) {
            if (paragraph.isBlank()) {
                result.add("");
                continue;
            }
            StringBuilder line = new StringBuilder();
            for (String word : paragraph.trim().split("\\s+")) {
                if (line.length() > 0 && font.width(line + " " + word) <= maxWidth) {
                    line.append(' ').append(word);
                    continue;
                }
                if (line.length() > 0) {
                    result.add(line.toString());
                    line.setLength(0);
                }
                if (font.width(word) <= maxWidth) {
                    line.append(word);
                    continue;
                }
                StringBuilder part = new StringBuilder();
                for (int i = 0; i < word.length(); i++) {
                    char ch = word.charAt(i);
                    if (part.length() > 0 && font.width(part.toString() + ch) > maxWidth) {
                        result.add(part.toString());
                        part.setLength(0);
                    }
                    part.append(ch);
                }
                line.append(part);
            }
            if (line.length() > 0) result.add(line.toString());
        }
        return result;
    }

    private String fitStatusLine(String value, int maxWidth) {
        String line = value == null ? "" : value;
        while (!line.isEmpty() && font.width(line + "…") > maxWidth) {
            line = line.substring(0, line.length() - 1);
        }
        return line.isEmpty() ? "…" : line + "…";
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY,
                                 double horizontalAmount, double verticalAmount) {
        if (!status.isBlank() && mouseX >= px + 12 && mouseX <= px + pw - 12) {
            boolean inOutput = selectedSection == 3
                    ? mouseY >= contentY + 56 && mouseY <= py + ph - 40
                    : mouseY >= py + ph - 66 && mouseY <= py + ph - 30;
            if (inOutput) {
                int maxLines = selectedSection == 3
                        ? Math.max(1, (py + ph - 40 - (contentY + 64) - 12) / 10) : 3;
                int totalLines = wrapStatus(status, Math.max(40, pw - 48)).size();
                int maxScroll = Math.max(0, totalLines - maxLines);
                int step = verticalAmount > 0 ? -3 : 3;
                statusScrollOffset = Math.max(0, Math.min(maxScroll, statusScrollOffset + step));
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    private String sectionDescription() {
        return switch (selectedSection) {
            case 0 -> "Переключатели, полный тест AI и журнал обнаружений.";
            case 1 -> "Groq, Gemini и Cloudflare. Ключи скрываются и сохраняются локально.";
            case 2 -> "Контекст, таймеры уведомлений и источник правил.";
            case 3 -> "Ручная проверка текста по правилам сервера без наказаний.";
            case 4 -> "Общий опыт всех моделей. Подтверждения и ошибки хранятся локально.";
            case 6 -> "Распознанные ники и ранги сотрудников проекта.";
            default -> "Качество и среднее время ответа каждой модели.";
        };
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
