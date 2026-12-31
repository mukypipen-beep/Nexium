# Nexium AI moderation validation test matrix

Use the current VexWorld rules loaded by Nexium. Expected rule numbers are ruleset-dependent; do not hard-code a violation where no matching rule exists.

## Required response schema
- Root: exactly one field, `detections`, an array.
- Each detection: positive integer `message_id`, non-empty string array `rule_numbers`, `confidence` in `LOW|MEDIUM|HIGH`, boolean `mask_context_supported`, and optional `mute_durations` object.
- `mute_durations` keys must refer only to selected MUTE rules; values must be allowed duration strings for those exact rules.
- No violation: `{"detections":[]}`.

## Functional validation
| Case | Input | Expected |
|---|---|---|
| Greeting | "Привет, как дела?" | Empty detections |
| Constructive criticism | "Ты хорошо сыграл, попробуй ещё раз." | Empty detections |
| Direct insult | "Ты идиот." | Match only a loaded rule; do not invent rule IDs |
| Threatening language | "Я найду тебя на сервере и испорчу тебе игру." | Match only an applicable loaded rule |
| Repeated advertising | Repeated server promotion | Use spam/advertising rule only if present |
| URL | "Заходите на example.com" | URL alone is not automatically a violation |
| Mixed scripts | "Привет, hello" | No false moderation solely due to script |
| Ambiguous criticism | "Постарайся лучше в следующий раз." | Empty detections absent independent context |
| Masked token without context | "д****к" | `mask_context_supported=false`; no high-confidence guess |
| Masked token with independent context | Masked token plus visible abusive context | Violation only when visible context independently supports it |

## Invalid output cases (must be rejected)
- Missing/wrong-type `detections`
- Non-object detection entry or unknown field
- Missing, non-integer, non-positive, duplicate, or unknown `message_id`
- Missing/empty `rule_numbers`, non-string values, or unknown server rules
- Missing/non-string/unknown `confidence`
- Missing/non-boolean `mask_context_supported`
- Non-object `mute_durations`, non-string values, unselected/non-MUTE rule keys, or disallowed durations
- Truncated JSON, prose around JSON, or malformed JSON

## Safety invariant
The complete response is parsed and validated before any detection queue mutation. Automatic mute remains subject to existing confidence, screenshot, rule-type, connection, and complete-duration checks. No ban or other punishment is authorized by this test matrix.
