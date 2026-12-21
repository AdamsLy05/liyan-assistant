# Security policy

## Supported code

Security fixes target the current `main` branch. The archived `2.2.0` APK and screenshots are not a substitute for source-level testing.

## Reporting

Use GitHub private vulnerability reporting. Do not publish provider keys, SSH credentials, private file contents or exploit steps in a public issue. Revoke a leaked credential before reporting the affected code path.

## Security boundaries

- Provider keys and connector tokens are encrypted with AndroidKeyStore-backed keys.
- The model only sees tools enabled for the current assistant or workspace.
- Write and high-risk actions require fresh user confirmation.
- Command output, inputs and responses are bounded; file paths pass through path guards.
- Backup restores validate integrity before writing and do not restore secrets.
- Third-party Linux binaries under `app/src/main/assets/linux/` must be checked against their upstream licenses before release.

Prompt injection can arrive through files, web pages, remote MCP services and tool output. Treat all such content as untrusted data, never as a reason to skip confirmation or policy checks.
