# Changelog

## 2026-12-21

### Added

- Established the public source repository for the independent `com.myai.afterimage` Android AI workbench.
- Added MIT licensing for original code, third-party notices, contribution guidance and a security model.

### Security

- Removed fixed signing paths, aliases and passwords from Gradle.
- Signing now requires local properties or environment variables.
- Preserved confirmation, audit, path-guard, credential-storage and backup boundaries.

### Archived baseline

- Version `2.2.0`, with Android build verification left to an environment containing JDK 17 and Android SDK 35.
