package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public final class RulesScreen extends Screen {
    private static volatile String[] SECTION_NAMES = {
        "Общие", "Правила чата", "Аккаунт", "Игровые", "Список модов", "Кастомные титулы"
    };

    private static volatile List<List<String>> SECTIONS = List.of(
        List.of(
            "1.1 Незнание правил не освобождает от ответственности.",
            "1.2 Начиная играть на сервере, вы автоматически соглашаетесь со всеми правилами.",
            "1.3 Администрация может принять решение в ситуации, которая не описана в правилах, но наносит ущерб серверу или игрокам.",
            "1.4 Администрация не несёт ответственности за потерю игровых ценностей из-за технических сбоев.",
            "1.5 Администрация старается обеспечивать стабильную работу сервера и при сбоях по возможности помогает восстановить потерянное.",
            "1.6 Администрация ведёт логи всех действий и сообщений игроков.",
            "1.7 Администрация оставляет за собой право вносить изменения в правила. О важных изменениях объявляют в Discord и на сайте за 3–7 дней до введения."
        ),
        List.of(
            "2.1 Запрещены капс, спам, флуд в любом чате. Наказание: мут 30 мин.",
            "2.2 Запрещены унижения и оскорбления игроков, в том числе в личных сообщениях. Наказание: мут 3 часа.",
            "2.3 Запрещено разжигание межнациональной розни, расизм. Наказание: мут 6 часов.",
            "2.4 Запрещено оскорбление или упоминание родственников в плохом ключе. Наказание: мут 9 часов.",
            "2.5 Запрещена реклама сторонних ресурсов, не связанных с проектом. Наказание: бан навсегда.",
            "2.6 Запрещено упоминание других Minecraft-серверов. Наказание: мут 4 часа.",
            "2.7 Запрещено оскорблять или говорить в плохом ключе о проекте. Наказание: бан от 14 дней до перманентного.",
            "2.8 Запрещён обход блокировки чата (мут). Наказание: мут по IP с удвоенным сроком.",
            "2.9 Запрещён слив личных данных игроков (доксинг, сват). За угрозу докса — мут 24 часа. За сам слив — бан от 30 дней.",
            "2.10 Запрещена лексика сексуального или аморального характера. Наказание: мут 1 час.",
            "2.11 Запрещено попрошайничество в любом виде. Наказание: мут 10 мин.",
            "2.12 Запрещено провоцировать игроков на нарушение правил. Наказание: мут 2 часа.",
            "2.13 Запрещено обсуждать выданное наказание в чате. Для жалоб есть специальный канал. Наказание: мут 30 мин.",
            "2.14 Запрещено оскорблять или неуважительно общаться с администрацией и участниками команды проекта. Наказание: мут 9 часов.",
            "2.15 Запрещено флудить командами (например, /msg или /pay). Наказание: кик; при повторе или автоматизации — бан на 1 день.",
            "2.16 Запрещено вводить игроков в заблуждение. Наказание: мут 12 часов.",
            "2.17 Запрещена отправка кликабельных ссылок в глобальный чат. Контакты Discord и ВК можно оставлять текстом для поиска тиммейтов. Наказание: мут 30 мин.",
            "2.18 Любое признание в нарушении (даже шуточное) приравнивается к реальному нарушению. Наказание выдаётся как за совершённое нарушение.",
            "2.19 Запрещены любые угрозы в адрес сервера (DDoS-атаки, взломы, кража базы данных). Наказание: бан навсегда по IP в лобби."
        ),
        List.of(
            "3.1 Ник не должен содержать мат, скрытый мат, оскорбления или унижения. Наказание: бан навсегда.",
            "3.2 Ник не должен быть похож на названия читов или других проектов. Наказание: бан навсегда.",
            "3.3 Ник не должен быть похож на ники администрации или ютуберов проекта. Наказание: бан навсегда.",
            "3.4 Владелец аккаунта отвечает за всё, что делается с его аккаунта.",
            "3.5 Донат нельзя перенести на другой аккаунт.",
            "3.6 Запрещён обход действующей блокировки аккаунта (бан) с помощью альтернативных аккаунтов. Наказание: бан навсегда аккаунта, с которого обходили, и увеличение срока бана основного аккаунта в 2 раза или до перманентного."
        ),
        List.of(
            "4.1 Запрещено мошенничество и обман администрации. Наказание: бан на 7 дней.",
            "4.2 Запрещена продажа ресурсов, валюты или услуг на сервере за реальные деньги, а также обмен на донат, ресурсы или услуги на стороннем проекте (например, через Discord, FunPay, Playerok и другие площадки). Попытка тоже считается нарушением. Наказание: бан навсегда и снятие привилегий.",
            "4.3 Запрещено пользоваться любыми сторонними программами, упрощающими игру: читами, скриптами, кликерами. Наказание: бан от 30 дней до перманентного.",
            "4.3.1 Если игрок продолжает играть с читами с нового аккаунта и это доказано, он блокируется по IP на увеличенный срок в два раза.",
            "4.3.2 Запрещено хранение читов, скриптов и модов, упрощающих игру. Наказание: бан на 30 дней.",
            "4.3.3 Признание на проверке в использовании читов, скриптов или запрещённых модов. Наказание: бан на 14 дней.",
            "4.3.4 Тим с читером. Незнание того, что тиммейт играет с читами, не освобождает от ответственности. Наказание: бан на 30 дней.",
            "4.3.5 Выход из игры, игнорирование требований модератора или отказ от предоставления контактов во время проверки на читы. Наказание: бан на 30 дней.",
            "4.4 Запрещено использование модов из отдельного списка (пункт 4.15). Наказание зависит от группы.",
            "4.5 Запрещены любые действия, вызывающие лаги или попытки обрушить сервер, а также строительство и запуск лаг-машин. Наказание: бан навсегда по IP в лобби.",
            "4.6 Запрещено выдавать себя за представителя команды проекта или ютубера сервера, устраивать ложные проверки на читы и требовать личные данные. Наказание: бан на 7 дней.",
            "4.7 Запрещено использовать, распространять или скрывать от администрации любые игровые ошибки, независимо от предполагаемого преимущества.",
            "4.7.1 Запрещено использование багов в корыстных целях. Наказание: бан от 7 дней до перманентного.",
            "4.7.2 Рекомендуется сообщать об обнаруженных багах администрации. Сообщившему могут выдать бонусы.",
            "4.8 Запрещено строить символику 18+ (полового характера) или нацистскую символику. Наказание: бан на 7 дней.",
            "4.9 Запрещено препятствовать работе команды проекта. Наказание: бан на 3 часа.",
            "4.10 Названия кланов не должны содержать упоминания читов или макросов, нецензурную лексику, оскорбления, бытовую ругань, отсылки к контенту 18+ и национализму. Наказание: бан создателю клана на 10 дней и полное удаление клана.",
            "4.11 Игроки имеют право обратиться к хелперам или модераторам, чтобы они выступили гарантом при сделке. Хелпер или модератор может отказаться.",
            "4.11.1 Запрещена попытка обмануть гаранта во время сделки. Наказание: бан на 14 дней и конфискация предметов.",
            "4.12 Запрещено иметь предметы с названиями, нарушающими правила или содержащими оскорбления. Наказание: предмет изымается.",
            "4.13 Запрещено использование систем и макросов для обхода AFK-кика. Наказание: кик; при повторе — бан на 1 день.",
            "4.14 Запрещено использовать визуальные клиенты, которые не находятся в списке разрешённых визуалов (пункт 4.16). Наказание: бан от 30 дней до перманентного.",
            "4.14.1 Запрещено хранить запрещённые визуальные клиенты и модификации. Наказание: бан на 30 дней.",
            "4.16 Разрешённые визуалы: PulseVisuals, Prizrak Visuals, Stark Helper, AstrixVisuals, Adaptive Visuals (все версии)."
        ),
        List.of(
            "4.15 Список запрещённых модов",
            "Категория A — тяжкие нарушения / читы. Наказание: бан от 30 дней до перманентного.",
            "X-Ray (включая advanced-xray и прочие варианты); AutoCrystal / AnchorAura; Baritone / Fabaritone; FreeCam; CMDcam; ChestStealer; InventoryTotem; AutoTotem / SmartTotem.",
            "AutoBuy / AutoSell / AutoCasino (включая TopkaAutoBuy, XorekAutoBuy, XorekMyst и аналоги); AutoDisconnect / AutoLog / AutoLeave; DiamondGen / BaseFinder; TrueSight / AntiInvis.",
            "ElytraAutoPilot / AutoPilot; SeedCracker / SeedCrackerX; Scaffold / Bridge; Tracers / ESP / PlayerESP / Player Spotlight / Friend Highlighter / Re:Entity Outline.",
            "KillAura / AutoAttack / CleanCut / AutoAim; автокликер и аналоги; AutoMining / AutoFish (полная добыча без участия); CheatUtils.",
            "Взломанные версии модов и самостоятельно модифицированные моды; иные модификации, которые являются прямой интерпретацией чит-функций.",
            "Категория B — спорные / клиентские моды. Наказание: бан от 15 дней до перманентного.",
            "Neat / Neat+; Accurate Block Placement (Reborn) / FasterBlockPlacement / Effortless Building; InventoryMove / InvMove / Movement in GUI; MobHealthBar / HealthBarPlus; BetterPvP; ChunkAnimator.",
            "BadlionClient / FeatherLauncher; Schematica / Litematica / WorldEdit; Advanced Compass; Remove Blindness / No Darkness Effect (removewardeneffect); Tweakeroo; FreeLook / Perspective Mod; IsometricRender / Flashback; WorldDownloader.",
            "ReplantingCrops, AutoHarvest, Reap; AucHelper, ChestTracker, Donut Auctions, funtime-ah-helper, InventoryControlTweaks, Foodslot, Quickstack, ItemSwap, AutoTool, Inventory Profiles Next.",
            "block-entity-tooltip, Cooldowns HUD (UseTracker); Dont Heat Teammates, Don’t hit teammates, autojumpreset, Firework Helper."
        ),
        List.of(
            "5.1 Кастомный титул не должен содержать нецензурную брань, бытовую ругань и оскорбления.",
            "5.2 Кастомный титул не должен преступать нормы общественной морали и адекватного поведения.",
            "5.3 Кастомный титул не должен содержать имена политических деятелей любых времён.",
            "5.4 Кастомный титул не должен содержать названия стран, городов, посёлков, деревень, а также любых спорных территорий.",
            "5.5 Кастомный титул не должен содержать политические и националистические лозунги, оскорбительные этнонимы, аббревиатуры или символику реальных военных и политических организаций.",
            "5.6 Кастомный титул не должен содержать отсылки к трагическим историческим событиям (теракты, войны, катастрофы) и зашифрованные символы ненависти.",
            "5.7 Кастомный титул не должен нарушать остальные правила чата.",
            "5.8 Кастомный титул не должен содержать текст уникальных титулов: Легенда, Топер.",
            "5.9 Запрещён намеренный обход данных правил: транслит, спецсимволы или замена букв цифрами.",
            "5.10 Если при создании титула игрок допустил ошибку, жетон не возвращается: необходимо приобрести новый жетон и создать титул заново.",
            "Наказание за нарушение правил создания кастомных титулов: отклонение заявки, жетон сгорает."
        )
    );

    private static final int NAV_WIDTH = 136;
    private static final int PANEL_MAX_WIDTH = 700;
    private static final int PANEL_MAX_HEIGHT = 420;
    private static final int[] SECTION_COLORS = {
        0xFF55D7FF,
        0xFFB58AFF,
        0xFFFFD166,
        0xFF76D7A7,
        0xFFFFA65C,
        0xFF55D6C2,
        0xFFB58AFF
    };
    private static final int TEXT_COLOR = 0xFFC4CBD6;
    private static final int MUTED_COLOR = 0xFFADB8C8;
    private static final int PENALTY_START = 0xFFFF7777;
    private static final int PENALTY_END = 0xFFB00020;
    private static final int CAT_A_COLOR = 0xFFFF5C8A;
    private static final int CAT_B_COLOR = 0xFFFFB347;

    private static volatile String[] NAV_NAMES = {
        "Общие", "Чат", "Аккаунт", "Игровые",
        "Моды", "Проверка", "Донат"
    };

    private final Screen parent;
    private int selectedSection;
    private int scrollOffset;
    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;
    private int contentX;
    private int contentY;
    private int contentWidth;
    private int contentBottom;
    private List<CopyTarget> copyTargets = new ArrayList<>();
    private long copyNoticeUntil;
    private long openStart;
    private int modCategory;
    private int scrollTarget;
    static boolean lightTheme = ModSettings.isLightTheme();
    private static int sessionSection;
    private final List<Integer> cardColors = new ArrayList<>();

    private record StyledLine(String text, int color, boolean gradient) { }
    private record CopyTarget(String text, int offsetY) { }

    public RulesScreen(Screen parent) {
        this(parent, false);
    }

    RulesScreen(Screen parent, boolean keepSection) {
        super(Component.literal("Nexium - Server Rules"));
        this.parent = parent;
        this.openStart = System.currentTimeMillis();
        this.selectedSection = Math.max(0, Math.min(ModSettings.getLastSection(), SECTION_NAMES.length - 1));
        ServerRules.load(this::applyServerRules);
        if (!keepSection) {
            
            NexiumTabs.root = parent;
        }
    }


    private void applyServerRules(ServerRules.RulesData data) {
        SECTION_NAMES = data.sectionNames();
        NAV_NAMES = data.navNames();
        SECTIONS = data.sections();

        selectedSection = Math.max(
            0,
            Math.min(selectedSection, SECTION_NAMES.length - 1)
        );

        scrollOffset = 0;
        scrollTarget = 0;

        rebuildButtons();
    }
    @Override
    protected void init() {
        panelWidth = ModSettings.panelWidth(width);
        panelHeight = ModSettings.panelHeight(height);
        panelX = (width - panelWidth) / 2;
        panelY = (height - panelHeight) / 2;
        contentX = panelX + NAV_WIDTH + 40;
        contentY = panelY + 84;
        contentWidth = panelX + panelWidth - 54 - contentX;
        contentBottom = panelY + panelHeight - 42;
        rebuildButtons();
    }

    private void rebuildButtons() {
        clearWidgets();
        int navX = panelX + 12;
        int navY = panelY + 56;
        int secX = panelX + 92;
        int secW = (panelWidth - 92 - 12 - 3 * (SECTION_NAMES.length - 1)) / SECTION_NAMES.length;
        for (int i = 0; i < SECTION_NAMES.length; i++) {
            final int index = i;
            String label = NAV_NAMES[i];
            addRenderableWidget(Button.builder(Component.literal(label), button -> {
                selectedSection = index;
                ModSettings.setLastSection(index);
                scrollOffset = 0; scrollTarget = 0;
                rebuildButtons();
            }).bounds(secX + i * (secW + 3), panelY + 10, secW, 20).build());
        }

        addRenderableWidget(Button.builder(Component.literal("Правила"), button -> { }).bounds(navX, navY, NAV_WIDTH, 18).build());

        int toolY = navY + 24;
        addRenderableWidget(Button.builder(Component.literal("\u0416\u0443\u0440\u043D\u0430\u043B"),
            button -> NexiumTabs.open(this, NexiumTabs.JOURNAL))
            .bounds(navX, toolY, NAV_WIDTH, 18).build());
        addRenderableWidget(Button.builder(Component.literal("\u0421\u043A\u0440\u0438\u043D\u0448\u043E\u0442\u044B"),
            button -> NexiumTabs.open(this, NexiumTabs.SCREENSHOTS))
            .bounds(navX, toolY + 24, NAV_WIDTH, 18).build());
        addRenderableWidget(Button.builder(Component.literal("\u041F\u0440\u043E\u0432\u0435\u0440\u043A\u0430 \u043C\u043E\u0434\u043E\u0432"),
            button -> NexiumTabs.open(this, NexiumTabs.MODS))
            .bounds(navX, toolY + 48, NAV_WIDTH, 18).build());
        addRenderableWidget(Button.builder(Component.literal("\u041D\u0430\u0441\u0442\u0440\u043E\u0439\u043A\u0438"),
            button -> NexiumTabs.open(this, NexiumTabs.SETTINGS))
            .bounds(navX, toolY + 72, NAV_WIDTH, 18).build());
        addRenderableWidget(Button.builder(Component.literal("IP"),
            button -> NexiumTabs.open(this, NexiumTabs.IP))
            .bounds(navX, toolY + 96, NAV_WIDTH, 18).build());
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, width, height, 0xA9000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int px = panelX, py = panelY, pr = panelX + panelWidth, pb = panelY + panelHeight;
        boolean light = lightTheme;

        // soft shadow
        for (int i = 6; i >= 1; i--) {
            graphics.fill(px - i, py - i, pr + i, pb + i, (0x0C * (7 - i)) << 24);
        }
        // border + vertical gradient background
        graphics.fill(px - 1, py - 1, pr + 1, pb + 1, light ? blend(ModSettings.accentB(), 0xFFFFFFFF, 0.4f) : blend(ModSettings.accentB(), 0xFF000000, 0.55f));
        for (int row = 0; row < panelHeight; row += 2) {
            float t = (float) row / panelHeight;
            graphics.fill(px, py + row, pr, Math.min(pb, py + row + 2),
                light ? blend(0xFFF6F8FC, 0xFFDDE3F0, t) : blend(0xF01C2433, 0xF010131D, t));
        }
        // top accent bar (gold -> purple)
        for (int x = px; x < pr; x += 2) {
            float t = (float) (x - px) / panelWidth;
            graphics.fill(x, py, Math.min(pr, x + 2), py + 3, blend(ModSettings.accentA(), ModSettings.accentB(), t));
        }

        int sep = light ? 0xFFB8C0D0 : 0xFF2E3748;

        // header
        graphics.text(font, "NEXIUM", px + 18, py + 17, light ? blend(ModSettings.accentA(), 0xFF000000, 0.5f) : ModSettings.accentA(), !light);
        
        graphics.fill(px + 12, py + 40, pr - 12, py + 41, sep);
        

        // sidebar background, divider and active-section marker
        graphics.fill(px + 6, py + 46, px + NAV_WIDTH + 11, pb - 8, light ? 0x22000000 : 0x55000000);
        graphics.fill(px + NAV_WIDTH + 12, py + 46, px + NAV_WIDTH + 13, pb - 12, sep);
        int accent = themed(SECTION_COLORS[Math.min(selectedSection, SECTION_COLORS.length - 1)]);
        int secW = (panelWidth - 92 - 12 - 3 * (SECTION_NAMES.length - 1)) / SECTION_NAMES.length;
        graphics.fill(px + 92 + selectedSection * (secW + 3), py + 31,
            px + 92 + selectedSection * (secW + 3) + secW, py + 34, accent);
        graphics.fill(px + 8, py + 56, px + 11, py + 74, accent);

        String sectionTitle = (selectedSection + 1) + ". " + SECTION_NAMES[selectedSection];
        graphics.text(font, sectionTitle, contentX, py + 55, accent, !light);
        graphics.fill(contentX - 22, py + 73, pr - 22, py + 74, sep);
        graphics.fill(contentX - 22, py + 72,
            contentX + font.width(sectionTitle) + 6, py + 74, accent);

        List<StyledLine> lines = wrappedLines();
        int viewportHeight = Math.max(1, contentBottom - contentY);
        int totalHeight = totalContentHeight(lines);
        int maxScroll = Math.max(0, totalHeight - viewportHeight);
        scrollTarget = Math.max(0, Math.min(scrollTarget, maxScroll));
        int scrollDiff = scrollTarget - scrollOffset;
        scrollOffset += Math.abs(scrollDiff) <= 1 ? scrollDiff : Math.round(scrollDiff * 0.3f);
        scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll));

        // rule cards (background + colored stripe)
        int cardL = contentX - 22;
        int cardR = panelX + panelWidth - 22;
        for (int c = 0; c < copyTargets.size(); c++) {
            CopyTarget target = copyTargets.get(c);
            int top = contentY - scrollOffset + target.offsetY() - 5;
            int endOffset = c + 1 < copyTargets.size() ? copyTargets.get(c + 1).offsetY() - 10 : totalHeight - 10;
            int bottom = contentY - scrollOffset + endOffset;
            int t0 = Math.max(top, contentY - 6);
            int b0 = Math.min(bottom, contentBottom);
            if (b0 <= t0) continue;
            int cardAccent = themed(c < cardColors.size() ? cardColors.get(c) : TEXT_COLOR);
            graphics.fill(cardL, t0, cardR, b0, ((lightTheme ? 0x1C : 0x22) << 24) | (cardAccent & 0xFFFFFF));
            graphics.fill(cardL, t0, cardL + 3, b0, cardAccent);
        }

        int y = contentY - scrollOffset;
        for (StyledLine line : lines) {
            int lineHeight = line.text().isEmpty() ? 10 : 14;
            if (!line.text().isEmpty() && y >= contentY && y + 9 <= contentBottom) {
                if (line.gradient()) {
                    drawPenaltyPlaque(graphics, line.text(), contentX, y);
                    drawGradientText(graphics, line.text(), contentX, y,
                        lightTheme ? 0xFFB71C1C : PENALTY_START, lightTheme ? 0xFF7F0015 : PENALTY_END);
                } else {
                    graphics.text(font, line.text(), contentX, y, themed(line.color()), !lightTheme);
                }
            }
            y += lineHeight;
        }

        int copyButtonX = panelX + panelWidth - 44;
        for (CopyTarget target : copyTargets) {
            int buttonY = contentY - scrollOffset + target.offsetY() - 3;
            if (buttonY < contentY - 6 || buttonY + 16 > contentBottom + 2) continue;
            boolean hovered = mouseX >= copyButtonX && mouseX < copyButtonX + 16
                && mouseY >= buttonY && mouseY < buttonY + 16;
            int buttonColor = lightTheme ? (hovered ? 0xFFB9C2D6 : 0xFFD4DAE8) : (hovered ? 0xFF46566B : 0xFF273345);
            int iconColor = lightTheme ? (hovered ? 0xFF1B2230 : 0xFF4A5568) : (hovered ? 0xFFFFFFFF : 0xFFC4CBD6);
            graphics.fill(copyButtonX - 1, buttonY - 1, copyButtonX + 17, buttonY + 17, hovered ? ModSettings.accentA() : 0xFF3B4657);
            graphics.fill(copyButtonX, buttonY, copyButtonX + 16, buttonY + 16, buttonColor);
            // Two small overlapping page outlines form a copy icon.
            graphics.fill(copyButtonX + 6, buttonY + 2, copyButtonX + 13, buttonY + 10, iconColor);
            graphics.fill(copyButtonX + 7, buttonY + 3, copyButtonX + 12, buttonY + 9, buttonColor);
            graphics.fill(copyButtonX + 3, buttonY + 6, copyButtonX + 10, buttonY + 14, iconColor);
            graphics.fill(copyButtonX + 4, buttonY + 7, copyButtonX + 9, buttonY + 13, buttonColor);
        }

        if (System.currentTimeMillis() < copyNoticeUntil) {
            String copiedText = "\u0421\u043A\u043E\u043F\u0438\u0440\u043E\u0432\u0430\u043D\u043E!";
            graphics.text(font, copiedText, panelX + panelWidth - 40 - font.width(copiedText) - 8,
                panelY + panelHeight - 23, lightTheme ? 0xFF2D3748 : 0xFFC4CBD6, true);
        }if (maxScroll > 0) {
            int barX = panelX + panelWidth - 16;
            graphics.fill(barX, contentY, barX + 3, contentBottom, 0xFF3B4657);
            int thumbHeight = Math.max(18, viewportHeight * viewportHeight / Math.max(viewportHeight, totalHeight));
            int thumbY = contentY + (viewportHeight - thumbHeight) * scrollOffset / maxScroll;
            graphics.fill(barX, thumbY, barX + 3, thumbY + thumbHeight, ModSettings.accentA());
        }

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        float fade = Math.min(1.0f, (System.currentTimeMillis() - openStart) / 220.0f);
        if (fade < 1.0f) {
            float eased = 1.0f - (1.0f - fade) * (1.0f - fade);
            int fadeAlpha = (int) ((1.0f - eased) * 255);
            graphics.fill(panelX - 1, panelY - 1, panelX + panelWidth + 1, panelY + panelHeight + 1, fadeAlpha << 24);
        }
    }

    private List<StyledLine> wrappedLines() {
        List<StyledLine> result = new ArrayList<>();
        copyTargets.clear(); cardColors.clear(); modCategory = 0;
        for (String rawRule : SECTIONS.get(selectedSection)) {
            if (rawRule == null || rawRule.isBlank()) {
                result.add(new StyledLine("", TEXT_COLOR, false));
                continue;
            }

            int copyOffsetY = totalContentHeight(result);
            int cardStartIndex = result.size();
            RuleParts parts = parseRule(rawRule);
            if (parts.number() != null) {
                int color = colorForRule(parts.number());
                addWrapped(result, "[" + parts.number() + "] " + parts.title(), color, false);
                if (!parts.description().isBlank()) {
                    addWrapped(result, parts.description(), TEXT_COLOR, false);
                }
                if (!parts.penalty().isBlank()) {
                    addWrapped(result, "[Наказание: " + parts.penalty() + "]", PENALTY_START, true);
                }
            } else {
                int color = modColor(rawRule);
                if (rawRule.regionMatches(true, 0, "Наказание за", 0, "Наказание за".length())) {
                    int colon = rawRule.indexOf(':');
                    String punishment = colon >= 0 ? rawRule.substring(colon + 1).trim() : rawRule;
                    addWrapped(result, "[Наказание: " + punishment + "]", PENALTY_START, true);
                } else {
                    String heading = rawRule;
                    String penalty = extractPenalty(rawRule);
                    if (!penalty.isBlank()) {
                        int marker = indexOfIgnoreCase(rawRule, "Наказание:");
                        if (marker >= 0) heading = rawRule.substring(0, marker).trim();
                    }
                    addWrapped(result, heading, color, false);
                    if (!penalty.isBlank()) addWrapped(result, "[Наказание: " + penalty + "]", PENALTY_START, true);
                }
            }
            copyTargets.add(new CopyTarget(rawRule, copyOffsetY));
            cardColors.add(result.size() > cardStartIndex ? result.get(cardStartIndex).color() : TEXT_COLOR);
            result.add(new StyledLine("", TEXT_COLOR, false));
        }
        return result;
    }

    private record RuleParts(String number, String title, String description, String penalty) { }

    private RuleParts parseRule(String raw) {
        int firstSpace = raw.indexOf(' ');
        String number = null;
        String body = raw;
        if (firstSpace > 0) {
            String candidate = raw.substring(0, firstSpace);
            if (candidate.matches("\\d+(?:\\.\\d+)*")) {
                number = candidate;
                body = raw.substring(firstSpace + 1).trim();
            }
        }

        String penalty = extractPenalty(body);
        if (!penalty.isBlank()) {
            int marker = indexOfIgnoreCase(body, "Наказание:");
            if (marker < 0) marker = indexOfIgnoreCase(body, "Наказание за нарушение");
            if (marker < 0) marker = indexOfIgnoreCase(body, "За угрозу докса");
            if (marker >= 0) body = body.substring(0, marker).trim();
        }

        int sentenceEnd = body.indexOf(". ");
        String title;
        String description;
        if (sentenceEnd >= 0 && sentenceEnd < body.length() - 2) {
            title = body.substring(0, sentenceEnd + 1).trim();
            description = body.substring(sentenceEnd + 2).trim();
        } else {
            title = body;
            description = "";
        }
        return new RuleParts(number, title, description, penalty);
    }

    private String extractPenalty(String text) {
        int marker = indexOfIgnoreCase(text, "Наказание:");
        if (marker >= 0) return text.substring(marker + "Наказание:".length()).trim();
        marker = indexOfIgnoreCase(text, "Наказание за нарушение");
        if (marker >= 0) {
            int colon = text.indexOf(':', marker);
            if (colon >= 0) return text.substring(colon + 1).trim();
        }
        marker = indexOfIgnoreCase(text, "За угрозу докса");
        if (marker >= 0) return text.substring(marker).trim();
        return "";
    }

    private static int indexOfIgnoreCase(String source, String target) {
        return source.toLowerCase(java.util.Locale.ROOT).indexOf(target.toLowerCase(java.util.Locale.ROOT));
    }

    private int colorForRule(String number) {
        return themed(colorForRuleNumber(number));
    }

    public static int colorForRuleNumber(String number) {
        if (number == null || number.isBlank()) {
            return TEXT_COLOR;
        }

        int dot = number.indexOf('.');
        String chapterText = dot < 0 ? number : number.substring(0, dot);

        try {
            int chapter = Integer.parseInt(chapterText);
            return chapter >= 1 && chapter <= SECTION_COLORS.length
                    ? SECTION_COLORS[chapter - 1] : TEXT_COLOR;
        } catch (NumberFormatException ignored) {
            return TEXT_COLOR;
        }
    }

    private void addWrapped(List<StyledLine> output, String text, int color, boolean gradient) {
        if (text == null || text.isBlank()) return;
        StringBuilder current = new StringBuilder();
        String continuation = "    ";
        for (String word : text.split("\\s+")) {
            String candidate = current.length() == 0 ? word : current + " " + word;
            if (current.length() > 0 && font.width(candidate) > contentWidth - 4) {
                output.add(new StyledLine(current.toString(), color, gradient));
                current.setLength(0);
                current.append(continuation).append(word);
            } else {
                current.setLength(0);
                current.append(candidate);
            }
        }
        if (current.length() > 0) output.add(new StyledLine(current.toString(), color, gradient));
    }

    private int totalContentHeight(List<StyledLine> lines) {
        int total = 0;
        for (StyledLine line : lines) total += line.text().isEmpty() ? 10 : 14;
        return total;
    }

    private void drawGradientText(GuiGraphicsExtractor graphics, String text, int x, int y, int startColor, int endColor) {
        int[] codePoints = text.codePoints().toArray();
        int count = Math.max(1, codePoints.length);
        for (int i = 0; i < codePoints.length; i++) {
            String glyph = new String(Character.toChars(codePoints[i]));
            float t = count <= 1 ? 0.0f : (float) i / (count - 1);
            int color = blend(startColor, endColor, t);
            graphics.text(font, glyph, x, y, color, !lightTheme);
            x += font.width(glyph);
        }
    }

    private int blend(int from, int to, float amount) {
        int a = (int) (((from >>> 24) & 0xFF) * (1 - amount) + ((to >>> 24) & 0xFF) * amount);
        int r = (int) (((from >>> 16) & 0xFF) * (1 - amount) + ((to >>> 16) & 0xFF) * amount);
        int g = (int) (((from >>> 8) & 0xFF) * (1 - amount) + ((to >>> 8) & 0xFF) * amount);
        int b = (int) ((from & 0xFF) * (1 - amount) + (to & 0xFF) * amount);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private int themed(int color) {
        if (!lightTheme) return color;
        return blend(color, 0xFF000000, 0.5f);
    }

    private int modColor(String raw) {
        if (selectedSection == 4) {
            String prefix = "\u041A\u0430\u0442\u0435\u0433\u043E\u0440\u0438\u044F ";
            if (raw.startsWith(prefix) && raw.length() > prefix.length()) {
                char c = raw.charAt(prefix.length());
                if (c == 'A' || c == '\u0410') modCategory = 1;
                else if (c == 'B' || c == '\u0412') modCategory = 2;
            }
            if (modCategory == 1) return CAT_A_COLOR;
            if (modCategory == 2) return CAT_B_COLOR;
            return SECTION_COLORS[3];
        }
        return selectedSection == 5 ? SECTION_COLORS[4]
            : SECTION_COLORS[Math.min(selectedSection, SECTION_COLORS.length - 1)];
    }

    private void drawPenaltyPlaque(GuiGraphicsExtractor graphics, String text, int x, int y) {
        int w = font.width(text);
        int x0 = x - 17;
        graphics.fill(x0, y - 3, panelX + panelWidth - 46, y + 11, lightTheme ? 0x40C62828 : 0x40B00020);
        graphics.fill(x0, y - 3, x0 + 1, y + 11, lightTheme ? 0xFFC62828 : 0xFFFF7777);
        if (text.startsWith("[")) drawPenaltyIcon(graphics, text, x - 14, y);
    }

    private void drawPenaltyIcon(GuiGraphicsExtractor graphics, String text, int ix, int iy) {
        String s = text.toLowerCase(java.util.Locale.ROOT);
        int colon = s.indexOf(':');
        if (colon >= 0) s = s.substring(colon + 1);
        int ban = s.indexOf("\u0431\u0430\u043D");
        int mute = s.indexOf("\u043C\u0443\u0442");
        int kick = s.indexOf("\u043A\u0438\u043A");
        int kind = 0;
        int best = Integer.MAX_VALUE;
        if (ban >= 0 && ban < best) { best = ban; kind = 1; }
        if (mute >= 0 && mute < best) { best = mute; kind = 2; }
        if (kick >= 0 && kick < best) { best = kick; kind = 3; }

        if (kind == 3) {
            // kick: arrow pointing right
            int c = 0xFFFF9F43;
            graphics.fill(ix, iy + 3, ix + 5, iy + 6, c);
            graphics.fill(ix + 5, iy, ix + 6, iy + 9, c);
            graphics.fill(ix + 6, iy + 1, ix + 7, iy + 8, c);
            graphics.fill(ix + 7, iy + 2, ix + 8, iy + 7, c);
            graphics.fill(ix + 8, iy + 3, ix + 9, iy + 6, c);
            return;
        }

        int disc = kind == 1 ? 0xFFE53935 : kind == 2 ? 0xFFFFC857 : 0xFFFF9F43;
        int[] widths = {5, 7, 9, 9, 9, 9, 9, 7, 5};
        for (int r = 0; r < 9; r++) {
            int off = (9 - widths[r]) / 2;
            graphics.fill(ix + off, iy + r, ix + off + widths[r], iy + r + 1, disc);
        }
        if (kind == 1) {
            // ban: diagonal slash
            for (int k = 2; k <= 6; k++) graphics.fill(ix + k, iy + k, ix + k + 2, iy + k + 1, 0xFFFFFFFF);
        } else if (kind == 2) {
            // mute: clock hands
            graphics.fill(ix + 4, iy + 2, ix + 5, iy + 5, 0xFF3A2F00);
            graphics.fill(ix + 4, iy + 4, ix + 7, iy + 5, 0xFF3A2F00);
        } else {
            // other: exclamation mark
            graphics.fill(ix + 4, iy + 2, ix + 5, iy + 5, 0xFFFFFFFF);
            graphics.fill(ix + 4, iy + 6, ix + 5, iy + 7, 0xFFFFFFFF);
        }
    }

    public static List<String[]> ruleIndex() {
        List<String[]> out = new ArrayList<>();
        for (List<String> section : SECTIONS) {
            for (String raw : section) {
                if (raw == null) continue;
                int space = raw.indexOf(' ');
                if (space <= 0) continue;
                String number = raw.substring(0, space);
                if (!number.matches("\\d+(?:\\.\\d+)*")) continue;
                String title = raw.substring(space + 1).trim();
                int cut = indexOfIgnoreCase(title, "\u041D\u0430\u043A\u0430\u0437\u0430\u043D\u0438\u0435:");
                if (cut > 0) title = title.substring(0, cut).trim();
                if (title.length() > 60) title = title.substring(0, 57) + "...";
                out.add(new String[] {number, title});
            }
        }
        return out;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        if (event.button() == 0) {
            int copyButtonX = panelX + panelWidth - 44;
            for (CopyTarget target : copyTargets) {
                int buttonY = contentY - scrollOffset + target.offsetY() - 3;
                if (mouseX >= copyButtonX && mouseX < copyButtonX + 16
                    && mouseY >= buttonY && mouseY < buttonY + 16
                    && mouseY >= contentY - 6 && mouseY < contentBottom + 2) {
                    minecraft.keyboardHandler.setClipboard(target.text());
                    copyNoticeUntil = System.currentTimeMillis() + 1200L;
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (mouseX >= contentX && mouseX <= panelX + panelWidth - 12 && mouseY >= contentY && mouseY <= contentBottom) {
            int maxScroll = Math.max(0, totalContentHeight(wrappedLines()) - (contentBottom - contentY));
            scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget - (int) Math.signum(verticalAmount) * 30));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        // Tab = next section, Shift+Tab = previous section
        if (event.key() == 258) {
            int count = SECTION_NAMES.length;
            selectedSection = (selectedSection + (event.hasShiftDown() ? count - 1 : 1)) % count;
            ModSettings.setLastSection(selectedSection);
            scrollOffset = 0; scrollTarget = 0;
            rebuildButtons();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

