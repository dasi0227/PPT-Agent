---
id: core_protocols
desc: Specify the protocols of the tools.
---

## Result Status

Text tool results include `tool_status`:
- `completed`: The operation completed successfully.
- `blocked`: The operation could not proceed, for example because the user declined approval.
- `failed`: Validation or execution failed.

For unsuccessful results, use `tool_error` for the error identifier, `reason` for the cause, and `correction` for a suggested remedy when available. Read `interaction_decision` and `feedback` for the user's approval decision and comments.
Only request `run_command` in Create mode. Each command requires user approval.
