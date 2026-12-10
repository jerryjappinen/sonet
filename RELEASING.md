# Releasing Sonet

A release is a version tag on `main`. Pushing the tag builds a signed APK and app bundle,
publishes the APK on GitHub, and uploads the bundle to Google Play. Every pull request is
built, tested and checked for security problems first.

| What | Where |
| --- | --- |
| Mark a release | `scripts/release.sh X.Y.Z` |
| Build, sign and publish | `.github/workflows/release.yml` (runs on `vX.Y.Z` tags) |
| Pull request checks | `.github/workflows/checks.yml`, `codeql.yml`, `security-review.yml` |
| Dependency updates | `.github/dependabot.yml` |
| Reporting vulnerabilities | `SECURITY.md` |

## Making a release

On an up-to-date `main`:

```bash
scripts/release.sh 1.0.0
```

The script checks that you're on `main`, with nothing uncommitted and in sync with GitHub, and
that the version is newer than the last one. Then it asks before tagging `v1.0.0` and pushing
the tag. The **Release** workflow then:

1. Checks that the tag is on `main`, and works out the version code from the version:
   `1.2.3` becomes `1002003`. Minor and patch versions must stay below 1000.
2. Runs the unit tests and builds the APK and app bundle, signed with the release key.
3. Publishes a GitHub release named "Sonet 1.0.0", with the APK, its SHA-256 checksum and
   release notes made from the pull requests merged since the last release.
4. Uploads the bundle and its R8 mapping file to Google Play, on the track you've chosen.

The APK, bundle and mapping file are also kept as a workflow artifact for 90 days.

Versions follow `MAJOR.MINOR.PATCH`. Local builds are always version `dev`, version code 1.

## One-time setup

### 1. Create the release key

The key signs every release. Google Play only accepts updates signed with the same key, so
**back it up somewhere safe** (a password manager, for example). If it's lost, the app can't
be updated on Google Play.

```bash
keytool -genkeypair -v -keystore sonet-release.jks -storetype PKCS12 \
  -alias sonet -keyalg RSA -keysize 4096 -validity 10000
```

Keep the file outside the repository. `.gitignore` also ignores `*.jks` files, in case one
ends up in it.

### 2. Make a "release" environment with the signing secrets

In the repository's **Settings → Environments**, create an environment named `release`:

- **Deployment branches and tags:** choose *Selected branches and tags* and add the tag rule
  `v*`. Only version tags can then use these secrets.
- **Required reviewers (optional):** add yourself, so each release waits for your approval
  before it's signed and published.

Add these **environment secrets**:

| Secret | Value |
| --- | --- |
| `SONET_KEYSTORE_BASE64` | The key file, base64-encoded: `base64 -i sonet-release.jks \| pbcopy` |
| `SONET_KEYSTORE_PASSWORD` | The keystore password |
| `SONET_KEY_ALIAS` | `sonet` (the `-alias` above) |
| `SONET_KEY_PASSWORD` | The key password (the same as the keystore password for PKCS12) |

With these, releases already build and appear on GitHub. Google Play is set up separately
(below); until then, that step is skipped.

### 3. Set up Google Play

1. **Create the app.** In the [Play Console](https://play.google.com/console), create the
   app.
2. **Choose the signing key.** Under **Test and release → App integrity**, choose to use your
   own key and upload `sonet-release.jks` as the **app signing key**. This makes the APKs on
   GitHub carry the same signature as Google Play's, so people can switch between the two
   without uninstalling. (If Google generates the key instead, the two can't update each
   other.)
3. **Upload the first bundle by hand.** Google Play's API can't upload an app's very first
   bundle. Make the first release with the script, download `sonet-X.Y.Z.aab` from the
   workflow run's artifacts, and upload it to the **Internal testing** track in the Play
   Console.
4. **Create a service account for uploads.** Follow Google's guide, [Getting started with the
   Google Play Developer API](https://developers.google.com/android-publisher/getting_started):
   - create a service account in Google Cloud, with the Google Play Android Developer API
     enabled, and download its JSON key;
   - in the Play Console under **Users and permissions**, invite the service account's email,
     with permission to release to testing tracks (and to production, if you want
     releases to go there).
5. **Add the key to GitHub.** Add the JSON key's contents as the `release` environment secret
   `PLAY_SERVICE_ACCOUNT_JSON`, then delete the downloaded file.

Choose the track and status with **repository variables** (**Settings → Secrets and variables →
Actions → Variables**):

| Variable | Default | Meaning |
| --- | --- | --- |
| `PLAY_TRACK` | `internal` | `internal`, `alpha` (closed testing), `beta` (open testing) or `production` |
| `PLAY_RELEASE_STATUS` | `draft` | `draft` until the app has been published once on Play; then `completed` to roll out straight away |

### 4. Protect `main` and pull requests

These are repository settings on GitHub:

Open a pull request first and let its checks run once: GitHub only offers checks it has seen
in the last week when you pick required checks.

- **Settings → Rules → Rulesets → New ruleset → New branch ruleset**, named `main`:
  - *Enforcement status:* **Active**. *Bypass list:* empty.
  - *Target branches:* **Include default branch**.
  - Turn on **Restrict deletions** and **Block force pushes**.
  - Turn on **Require a pull request before merging**, with *Required approvals* at **0**.
    GitHub doesn't let you approve your own pull request, so with a single maintainer, any
    required approval (including *Require review from Code Owners*) would stop you merging
    your own work. Turn on *Require conversation resolution before merging*. Allow the
    **Merge** method (the one used so far); the others are up to you.
  - Turn on **Require status checks to pass**, and add **Build, test and lint**,
    **Flag security-sensitive changes**, **Analyze (java-kotlin)** and **Analyze (actions)**,
    each with the source **GitHub Actions**. Leave *Require branches to be up to date before
    merging* off.
  - Turn on **Require code scanning results**: tool **CodeQL**, *Security alerts* **High or
    higher**, *Alerts* **Errors**.
  - Leave everything else off.
- **Settings → Rules → Rulesets → New ruleset → New tag ruleset**, named `Release tags`:
  - *Enforcement status:* **Active**. *Bypass list:* **Repository admin**, set to **Always
    allow**.
  - *Target tags:* **Include by pattern** `v*`.
  - Turn on **Restrict creations**, **Restrict updates** and **Restrict deletions**. Only you
    (as the admin) can then create, move or delete version tags, so only you can start a
    release.
- **Settings → Actions → General:**
  - set *Approval for running fork pull request workflows* to **Require approval for all
    external contributors**;
  - set *Workflow permissions* to **Read repository contents**. Each workflow asks for any
    other permission it needs.
- **Settings → Advanced Security** (or *Code security*): turn on **Private vulnerability
  reporting**, **Dependabot alerts**, **Dependabot security updates**, **Secret scanning** and
  **Push protection**. CodeQL is already configured by `codeql.yml`, so don't enable "default
  setup" as well.

### 5. Turn on the AI security review (optional)

`security-review.yml` asks Claude to review each pull request for security problems and
comment on what it finds. It's skipped until you add an `ANTHROPIC_API_KEY` **repository
secret**. Reviews are billed to that key's account.

- **Instructions:** Sonet-specific guidance for the reviewer is in
  `.github/security-review/instructions.txt`. Each review reads it from the base branch, so a
  pull request can't change it.
- **Model:** the review uses Claude Opus 5.5. To use another model, set the
  `SECURITY_REVIEW_MODEL` repository variable (for example `claude-sonnet-5-5`).
- **Forks:** pull requests from forks don't get secrets, so they aren't reviewed this way.
  The reviewer can also be misled by text written into a pull request, so treat its review as
  a second opinion, not a guarantee.

## What checks every pull request

| Check | What it does |
| --- | --- |
| **Build, test and lint** | Checks the Gradle wrapper hasn't been tampered with, builds the debug and (unsigned) release app, and runs the unit tests and lint. Lint errors fail the check. |
| **Flag security-sensitive changes** | Adds warnings, and a list in the job summary, for changes to permissions, exported components, dependencies, the build, CI, and new code that uses the network, reflection, logging and the like. It never fails the check, and reads its rules from the base branch. |
| **CodeQL** | GitHub's static analysis of the Kotlin code and of the workflows, with the extended security queries. Also runs weekly on `main`. |
| **Security review** | Claude's review (optional, see above). |

Dependabot opens weekly pull requests for new versions of dependencies and actions. Actions are
pinned to exact commits, so a changed tag can't change what runs; Dependabot keeps the pins up
to date.

## If something goes wrong

- **The release failed before publishing:** fix the problem on `main`, then release the next
  patch version. Google Play never accepts the same version code twice, so don't reuse a
  version.
- **The GitHub release worked, but the Google Play upload failed:** re-run the failed job from
  the workflow run. It uses the bundle that was already built.
- **A bad release reached users:** release a fixed patch version. On Google Play you can also
  halt a staged rollout in the Play Console.
