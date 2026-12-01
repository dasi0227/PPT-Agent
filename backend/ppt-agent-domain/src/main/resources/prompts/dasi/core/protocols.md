---
id: core_protocols
desc: Specify the protocols of the tools.
---

## Result Status

Text tool results include `tool_result_status`:
- `completed`: The operation completed successfully.
- `blocked`: The operation could not proceed, for example because the user declined approval.
- `failed`: Validation or execution failed.

For unsuccessful results, use `result_code` for the error identifier, `reason` for the cause, and `correction` for a suggested remedy when available.
