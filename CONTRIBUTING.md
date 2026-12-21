# Contributing

理砚助手 connects models to files, commands and local data. A change is not complete until its authorization and failure behavior is clear.

## Safety rules

- Never bypass a visible confirmation for writes, command execution or high-risk tools.
- Keep API keys, OAuth tokens and SSH passwords out of source, tests, logs and backups.
- Preserve append-only audit behavior and secret redaction.
- Do not weaken path guards, response-size limits, endpoint checks or backup integrity validation.
- Use synthetic data when testing records, profiles and remote hosts.
- Do not commit keystores, `local.properties`, real provider responses or provider credentials.

## Checks

With JDK 17 and Android SDK 35 available:

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
```

For a signed release, inject the four `LIYAN_*` signing values through local environment variables or Gradle properties. Do not add them to repository files.

## Pull requests

- Explain the capability being added, who confirms it and what happens when it fails.
- Add tests for authorization, redaction, path handling, backup restore and Room migrations.
- State whether screenshot baselines changed and why.
- Contributions to original code are accepted under the MIT license. Third-party binaries retain their upstream terms.
