# Nexium VexWorld dataset v1.0

- Train examples: 273
- Validation examples: 27 (unchanged inputs and labels from v0.9)
- The same compact system prompt is used in all train and validation rows.
- System prompt compressed to fit Colab T4 2048-token context while retaining all agreed rules and rule boundaries.
- Qwen3 mode: enable_thinking=false.
- Assistant-only targets remain JSON response only.
- Exact normalized message-text overlap between train and validation: 0 (rechecked).
- JSONL structure, target evidence IDs, allowed rules and negative-case conventions checked.

## Memory-safe configuration

The notebook uses `MAX_SEQ_LENGTH=2048`; no CPU-only training or increased Colab GPU quota is required. The notebook measures token lengths with the actual loaded Qwen3 tokenizer and stops before training if any example exceeds 2048.

## Important

This is a small synthetic pilot dataset. Validation scores are for iterative testing only and do not certify production readiness. Do not use the model for automatic punishments; Java-side checks and administrator confirmation remain required.
