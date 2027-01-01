package com.example.nicktab;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** One moderation episode for one player. */
public final class AiDetection {
    private final String id;
    private final String nickname;
    private final String pseudonym;
    private final UUID playerUuid;
    private final String firstMessage;
    private String latestMessage;
    private final long createdAt;
    private long lastViolationAt;
    private String rulesVersion;
    private AiModerationSettings.Confidence confidence;
    private boolean maskedEvidence;
    private boolean maskContextSupported = true;
    private final LinkedHashSet<String> ruleNumbers = new LinkedHashSet<>();
    private final Map<String, String> muteDurations = new LinkedHashMap<>();
    private final LinkedHashSet<String> missingMuteDurationRules = new LinkedHashSet<>();
    private final List<String> messages = new ArrayList<>();
    private final List<String> contextSnapshots = new ArrayList<>();
    private final List<Path> screenshots = new ArrayList<>();
    private long remainingNanos;
    private long timerLastNanos;
    private boolean hovered;
    private boolean active;
    private boolean capturePending;
    private boolean captureFailedFinal;
    private int captureAttempts;
    private long retryAtMillis;
    private String evidenceTranscript = "";
    private long evidenceMessageTimestamp;
    private long evidenceMessageId;
    private final LinkedHashSet<Long> evidenceMessageIds = new LinkedHashSet<>();
    private final LinkedHashSet<Long> pendingAiMessageIds = new LinkedHashSet<>();

    AiDetection(String id, String nickname, String pseudonym, UUID playerUuid,
                String message, String context, String rulesVersion,
                AiModerationSettings.Confidence confidence,
                List<String> rules, Map<String, String> durations,
                boolean maskedEvidence, boolean maskContextSupported) {
        this.id = id;
        this.nickname = nickname;
        this.pseudonym = pseudonym;
        this.playerUuid = playerUuid;
        this.firstMessage = message;
        this.latestMessage = message;
        this.createdAt = System.currentTimeMillis();
        this.lastViolationAt = createdAt;
        this.rulesVersion = rulesVersion == null ? "" : rulesVersion;
        this.confidence = confidence == null ? AiModerationSettings.Confidence.LOW : confidence;
        this.maskedEvidence = maskedEvidence;
        this.maskContextSupported = !maskedEvidence || maskContextSupported;
        this.remainingNanos = AiModerationSettings.getNotificationSeconds() * 1_000_000_000L;
        this.messages.add(message);
        if (context != null && !context.isBlank()) this.contextSnapshots.add(context);
        if (rules != null) this.ruleNumbers.addAll(rules);
        if (durations != null) this.muteDurations.putAll(durations);
        refreshMuteDurationState();
    }

    public String id() { return id; }
    public String nickname() { return nickname; }
    public String pseudonym() { return pseudonym; }
    public UUID playerUuid() { return playerUuid; }
    public String firstMessage() { return firstMessage; }
    public String latestMessage() { return latestMessage; }
    public long createdAt() { return createdAt; }
    public long lastViolationAt() { return lastViolationAt; }
    public String rulesVersion() { return rulesVersion; }
    public AiModerationSettings.Confidence confidence() { return confidence; }
    public boolean hasMaskedEvidence() { return maskedEvidence; }
    public boolean maskContextSupported() { return maskContextSupported; }
    public List<String> ruleNumbers() {
        List<String> ordered = new ArrayList<>(ruleNumbers);
        if (ordered.remove("2.11")) {
            ordered.add(0, "2.11");
        }
        return List.copyOf(ordered);
    }
    public Map<String, String> muteDurations() { return Map.copyOf(muteDurations); }
    public List<String> messages() { return List.copyOf(messages); }
    public List<String> contextSnapshots() { return List.copyOf(contextSnapshots); }
    public List<Path> screenshots() { return List.copyOf(screenshots); }
    public synchronized String evidenceTranscript() { return evidenceTranscript; }
    public synchronized long evidenceMessageTimestamp() { return evidenceMessageTimestamp; }
    public synchronized long evidenceMessageId() { return evidenceMessageId; }
    public synchronized boolean hasEvidenceMessageId(long messageId) {
        return evidenceMessageIds.contains(messageId);
    }
    public synchronized boolean aiClassificationPending() { return !pendingAiMessageIds.isEmpty(); }
    public synchronized void addAiClassificationPending(long messageId) {
        pendingAiMessageIds.add(messageId);
        timerLastNanos = System.nanoTime();
    }
    public synchronized void completeAiClassification(long messageId) {
        pendingAiMessageIds.remove(messageId);
        timerLastNanos = System.nanoTime();
    }
    public synchronized void pauseTimer(long nowNanos) {
        timerLastNanos = nowNanos;
    }
    public synchronized void setEvidenceContext(String transcript, long timestamp, long messageId) {
        evidenceTranscript = transcript == null ? "" : transcript;
        evidenceMessageTimestamp = timestamp;
        evidenceMessageId = messageId;
        evidenceMessageIds.add(messageId);
    }
    public boolean captureComplete() { return !screenshots.isEmpty() && !capturePending && !captureFailedFinal; }
    public boolean capturePending() { return capturePending; }
    public boolean active() { return active; }
    public boolean hovered() { return hovered; }

    public boolean canConfirm() {
        return !screenshots.isEmpty() && !capturePending && !captureFailedFinal;
    }

    public String screenshotStatus() {
        if (canConfirm()) return "Скриншот создан";
        if (capturePending || (captureAttempts == 0 && !captureFailedFinal)) return "Создание скриншота...";
        return "Не удалось создать скриншот";
    }

    public List<String> muteRuleNumbers() {
        List<String> result = new ArrayList<>();
        for (String number : ruleNumbers) {
            ServerRules.RuleInfo info = ServerRules.ruleInfo(number);
            if (info != null && info.kind() == ServerRules.PunishmentKind.MUTE) result.add(number);
        }
        return List.copyOf(result);
    }

    public boolean hasMuteRules() {
        return !muteRuleNumbers().isEmpty();
    }

    public boolean muteDurationsComplete() {
        if (!missingMuteDurationRules.isEmpty()) return false;
        for (String number : muteRuleNumbers()) {
            if (!muteDurations.containsKey(number)
                    || ServerRules.durationMillis(muteDurations.get(number)) <= 0L) return false;
        }
        return true;
    }

    private void refreshMuteDurationState() {
        for (String number : ruleNumbers) {
            ServerRules.RuleInfo info = ServerRules.ruleInfo(number);
            if (info != null && info.kind() == ServerRules.PunishmentKind.MUTE
                    && !muteDurations.containsKey(number)) {
                missingMuteDurationRules.add(number);
            }
        }
    }

    public boolean hasManualOnlyRules() {
        for (String number : ruleNumbers) {
            ServerRules.RuleInfo info = ServerRules.ruleInfo(number);
            if (info != null && info.kind() != ServerRules.PunishmentKind.MUTE) return true;
        }
        return false;
    }

    public long totalMuteMillis() {
        long total = 0L;
        for (String number : muteRuleNumbers()) {
            long millis = ServerRules.durationMillis(muteDurations.get(number));
            if (millis > 0L) {
                try { total = Math.addExact(total, millis); }
                catch (ArithmeticException ignored) { return Long.MAX_VALUE; }
            }
        }
        return total;
    }

    public long totalMuteMinutes() {
        long millis = totalMuteMillis();
        return millis <= 0L ? 0L : Math.max(1L,
                millis / 60_000L + (millis % 60_000L == 0L ? 0L : 1L));
    }

    synchronized void addRelated(String message, String context, String version,
                                 AiModerationSettings.Confidence nextConfidence,
                                 List<String> rules, Map<String, String> durations,
                                 boolean incomingMaskedEvidence, boolean incomingMaskContextSupported) {
        if (incomingMaskedEvidence) {
            maskContextSupported = maskedEvidence
                    ? maskContextSupported && incomingMaskContextSupported
                    : incomingMaskContextSupported;
            maskedEvidence = true;
        }
        if (message != null && !message.isBlank()) {
            latestMessage = message;
            messages.add(message);
        }
        if (context != null && !context.isBlank()) contextSnapshots.add(context);
        if (version != null && !version.isBlank()) rulesVersion = version;
        if (nextConfidence != null && nextConfidence.ordinal() > confidence.ordinal()) {
            confidence = nextConfidence;
        }
        if (rules != null) {
            ruleNumbers.addAll(rules);
            for (String number : rules) {
                ServerRules.RuleInfo info = ServerRules.ruleInfo(number);
                if (info != null && info.kind() == ServerRules.PunishmentKind.MUTE
                        && (durations == null || !durations.containsKey(number))) {
                    missingMuteDurationRules.add(number);
                }
            }
        }
        if (durations != null) {
            for (Map.Entry<String, String> entry : durations.entrySet()) {
                // Only accumulate a duration that is valid for this exact server rule.
                if (!ServerRules.isAllowedMuteDuration(entry.getKey(), entry.getValue())) continue;
                String previous = muteDurations.get(entry.getKey());
                long nextMillis = ServerRules.durationMillis(entry.getValue());
                if (previous == null || ServerRules.durationMillis(previous) <= 0L || nextMillis <= 0L) {
                    if (nextMillis > 0L) muteDurations.put(entry.getKey(), entry.getValue());
                    continue;
                }
                try {
                    long combined = Math.addExact(ServerRules.durationMillis(previous), nextMillis);
                    long roundedMinutes = combined / 60_000L
                            + (combined % 60_000L == 0L ? 0L : 1L);
                    muteDurations.put(entry.getKey(), roundedMinutes + "m");
                } catch (ArithmeticException ignored) {
                    muteDurations.put(entry.getKey(), (Long.MAX_VALUE / 60_000L) + "m");
                }
            }
        }
        // Recalculate from the complete rule/duration maps. A missing duration in an
        // earlier related message must not permanently block a later valid selection.
        refreshMuteDurationState();
        lastViolationAt = System.currentTimeMillis();
        extendTimer();
        // A new related chat message can be outside the previous screenshot frame.
        captureAttempts = 0;
        capturePending = false;
        captureFailedFinal = false;
        retryAtMillis = 0L;
    }

    /** Merges additional rules classified for the exact same chat message without duplicating its evidence text. */
    synchronized void mergeSameMessageClassification(String context, String version,
                                                       AiModerationSettings.Confidence nextConfidence,
                                                       List<String> rules, Map<String, String> durations,
                                                       boolean incomingMaskedEvidence,
                                                       boolean incomingMaskContextSupported) {
        if (incomingMaskedEvidence) {
            maskContextSupported = maskedEvidence
                    ? maskContextSupported && incomingMaskContextSupported
                    : incomingMaskContextSupported;
            maskedEvidence = true;
        }
        if (version != null && !version.isBlank()) rulesVersion = version;
        // For one message, retain the least certain confidence across its combined rules.
        if (nextConfidence != null && nextConfidence.ordinal() < confidence.ordinal()) {
            confidence = nextConfidence;
        }
        if (rules != null) {
            ruleNumbers.addAll(rules);
        }
        if (durations != null) {
            for (Map.Entry<String, String> entry : durations.entrySet()) {
                ServerRules.RuleInfo info = ServerRules.ruleInfo(entry.getKey());
                if (!ruleNumbers.contains(entry.getKey()) || info == null
                        || info.kind() != ServerRules.PunishmentKind.MUTE
                        || !ServerRules.isAllowedMuteDuration(entry.getKey(), entry.getValue())) continue;
                muteDurations.put(entry.getKey(), entry.getValue());
            }
        }
        if (context != null && !context.isBlank()
                && (contextSnapshots.isEmpty() || !contextSnapshots.get(contextSnapshots.size() - 1).equals(context))) {
            contextSnapshots.add(context);
        }
        missingMuteDurationRules.clear();
        refreshMuteDurationState();
        lastViolationAt = System.currentTimeMillis();
        extendTimer();
    }

    synchronized void addScreenshot(Path path) {
        if (path != null && !screenshots.contains(path)) screenshots.add(path);
        capturePending = false;
        captureFailedFinal = false;
        captureAttempts = 0;
        retryAtMillis = 0L;
    }

    synchronized void beginCaptureAttempt(long retryAtMillis) {
        captureAttempts++;
        capturePending = true;
        captureFailedFinal = false;
        this.retryAtMillis = retryAtMillis;
    }

    synchronized boolean captureTimedOut(long now) {
        if (!capturePending || retryAtMillis <= 0L || now < retryAtMillis) return false;
        capturePending = false;
        if (captureAttempts >= 2) captureFailedFinal = true;
        return true;
    }

    synchronized boolean canRetryCapture(long now) {
        return !capturePending && !captureFailedFinal && captureAttempts == 1
                && retryAtMillis > 0L && now >= retryAtMillis;
    }

    synchronized int captureAttempts() { return captureAttempts; }

    synchronized void failCaptureAttempt(long retryAt) {
        capturePending = false;
        retryAtMillis = retryAt;
        if (captureAttempts >= 2) captureFailedFinal = true;
    }

    synchronized long retryAtMillis() { return retryAtMillis; }

    synchronized void replaceClassification(String version,
                                               AiModerationSettings.Confidence nextConfidence,
                                               List<String> rules,
                                               Map<String, String> durations) {
        rulesVersion = version == null ? "" : version;
        ruleNumbers.clear();
        muteDurations.clear();
        missingMuteDurationRules.clear();
        if (rules != null) ruleNumbers.addAll(rules);
        if (durations != null) muteDurations.putAll(durations);
        refreshMuteDurationState();
        confidence = nextConfidence == null ? AiModerationSettings.Confidence.LOW : nextConfidence;
    }

    synchronized void retainRulesForNewVersion(String version, List<String> retained) {
        rulesVersion = version == null ? "" : version;
        LinkedHashSet<String> keep = new LinkedHashSet<>(retained == null ? List.of() : retained);
        ruleNumbers.removeIf(rule -> !keep.contains(rule));
        muteDurations.keySet().removeIf(rule -> !keep.contains(rule));
        missingMuteDurationRules.retainAll(keep);
        refreshMuteDurationState();
    }

    synchronized void clearRulesForNewVersion(String version) {
        rulesVersion = version == null ? "" : version;
        ruleNumbers.clear();
        muteDurations.clear();
        missingMuteDurationRules.clear();
    }

    synchronized void setActive(boolean value) {
        active = value;
        timerLastNanos = System.nanoTime();
    }

    synchronized void setHovered(boolean value) {
        hovered = value;
        timerLastNanos = System.nanoTime();
    }

    synchronized void tickTimer(long nowNanos) {
        if (!active) return;
        if (timerLastNanos == 0L) timerLastNanos = nowNanos;
        long elapsed = Math.max(0L, nowNanos - timerLastNanos);
        timerLastNanos = nowNanos;
        if (!hovered) remainingNanos = Math.max(0L, remainingNanos - elapsed);
    }

    synchronized boolean expired() { return active && remainingNanos <= 0L; }

    synchronized long remainingMillis() {
        return Math.max(0L, remainingNanos / 1_000_000L);
    }

    synchronized void extendTimer() {
        remainingNanos = AiModerationSettings.getNotificationSeconds() * 1_000_000_000L;
        timerLastNanos = System.nanoTime();
    }

    synchronized String allContextForExperience() {
        return String.join("\n---\n", contextSnapshots);
    }

    synchronized String allMessagesForExperience() {
        return String.join("\n---\n", messages);
    }
}
