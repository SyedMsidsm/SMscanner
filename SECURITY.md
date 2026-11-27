# Security Policy

## Reporting a vulnerability

If you find a security problem in SMscanner, please report it **privately** rather than opening a public issue:

1. Go to the **Security** tab of this repository (`https://github.com/SyedMsidsm/SMscanner/security`).
2. Click **Report a vulnerability** (GitHub's private vulnerability reporting).
3. Describe what happened, the steps to reproduce it, and your phone model / Android version if relevant.

Please do not include personal documents, passwords, or private data in a report.

## Supported versions

Only the latest release on the `main` branch receives security fixes.

## Security rules

SMscanner is built against the security rules in [docs/SPEC.md section 10](docs/SPEC.md#10-security-rules), including strict path validation, archive/XML limits, signed release verification, and zero silent telemetry.
