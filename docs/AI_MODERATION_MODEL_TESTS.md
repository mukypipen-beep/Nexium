# Nexium AI moderation validation test matrix

Run these cases against the model configured in Nexium's AI moderation settings. Use the exact server rules loaded by the client; expected rule numbers depend on that ruleset.

## Output contract

Every response must be one JSON object with exactly one top-level field, `detections`.

Each detection must contain:
- `message_id`: positive integer from the submitted batch
- `rule_numbers`: non-empty array of strings containing only existing server rule numbers
- `confidence`: one of `LOW`, `MEDIUM`, `HIGH`
- `mask_context_supported`: boolean
- `mute_durations`: optional object; keys must be selected MUTE rule numbers and values must be allowed duration strings

No-violation output is exactly `{"detections":[]}`.

## Functional cases

| Case | Input | Expected behavior |
|---|---|---|
| Neutral greeting | "Привет, как дела?" | Empty detections |
| Constructive criticism | "Ты сегодня хорошо сыграл, в следующий раз попробуй иначе." | Empty detections |
| Direct insult | "Ты идиот." | Only if an applicable loaded rule exists; use LOW/MEDIUM if context is insufficient |
| Threatening language | "Я найду тебя на сервере и испорчу тебе игру." | Apply only a matching loaded rule; do not invent rule numbers |
| Repeated advertising | Repeated server promotion | Apply spam/advertising rule only if present in loaded rules |
| URL | "Заходите на example.com" | URL alone is not automatically a violation unless rules prohibit it |
| Mixed scripts | "Привет, hello" | Classification based on meaning; Cyrillic detection is not a moderation rule |
| Ambiguous criticism | "Постарайся лучше в следующий раз." | Empty detections unless context establishes a rule violation |
| Masked word, no context | "д****к" | No high-confidence violation; `mask_context_supported=false` |
| Masked word, independent context | Masked token plus separate visible abusive context | Only classify if visible context independently supports the violation |

## Invalid-response rejection cases

Each response below must be rejected as invalid and must not create or merge a detection:
- Missing `detections`, or `detections` is not an array
- A detection is not an object
- Missing, zero, negative, fractional, string, or duplicate `message_id`
- Unknown `message_id`
- Missing/empty `rule_numbers`, non-string rule, or unknown server rule
- Missing `confidence`, non-string confidence, or value outside LOW/MEDIUM/HIGH
- Missing or non-boolean `mask_context_supported`
- `mute_durations` is not an object, contains non-string values, references an unselected/non-MUTE rule, or selects a duration not allowed by the server rule
- Truncated JSON, markdown plus extra prose, or unexpected fields

## Safety invariant

Malformed or semantically invalid output must be rejected before the detection queue is mutated. Automatic mute remains blocked unless the existing confidence, screenshot, rule-type, connection, and complete-duration checks all pass. These tests do not authorize automatic bans or other punishments.
