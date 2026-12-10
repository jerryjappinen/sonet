# Security

Sonet is a home screen launcher: it can see every installed app on the phone, and runs all the
time. Security reports are very welcome.

## Reporting a vulnerability

Please report it privately, not in a public issue: use **Report a vulnerability** under this
repository's **Security** tab. You'll get a reply as soon as possible, and a fix will be
released before the details are made public.

## Supported versions

Only the latest release gets security fixes. Releases are published as signed APKs on this
repository's Releases page, and later on Google Play too.

## Checking a downloaded APK

Each GitHub release lists the APK's SHA-256 checksum (`.sha256` file). To check a download:

```bash
sha256sum -c sonet-X.Y.Z.apk.sha256
```
