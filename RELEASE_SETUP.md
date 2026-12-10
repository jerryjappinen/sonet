# Release setup

One-time setup for releasing Sonet and protecting the repository. Once it's done, each
release is a few steps: see [RELEASING.md](RELEASING.md).

| What | Where |
| --- | --- |
| Mark a release | `scripts/release.sh X.Y.Z` |
| Build, sign and publish | `.github/workflows/release.yml` (runs on `vX.Y.Z` tags) |
| Pull request checks | `.github/workflows/checks.yml`, `codeql.yml`, `security-review.yml` |
| Dependency updates | `.github/dependabot.yml` |
| Reporting vulnerabilities | `SECURITY.md` |

## 1. Create the release key

The key signs every release. Google Play only accepts updates signed with the same key, so
**back it up somewhere safe** (a password manager, for example). If it's lost, the app can't
be updated on Google Play.

```bash
keytool -genkeypair -v -keystore sonet-release.jks -storetype PKCS12 \
  -alias sonet -keyalg RSA -keysize 4096 -validity 10000
```

Keep the file outside the repository. `.gitignore` also ignores `*.jks` files, in case one
ends up in it.

## 2. Make a "release" environment with the signing secrets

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

## 3. Set up Google Play

1. **Create the app.** In the [Play Console](https://play.google.com/console), create the
   app.
2. **Choose the signing key.** Under **Test and release → App integrity**, choose to use your
   own key and upload `sonet-release.jks` as the **app signing key**. This makes the APKs on
   GitHub carry the same signature as Google Play's, so people can switch between the two
   without uninstalling. (If Google generates the key instead, the two can't update each
   other.)
3. **Upload the first bundle by hand.** Google Play's API can't upload an app's very first
   bundle. Make the first release as described in [RELEASING.md](RELEASING.md), download
   `sonet-X.Y.Z.aab` from the workflow run's artifacts, and upload it to the **Internal
   testing** track in the Play Console. Later releases are uploaded automatically.
4. **Create a service account for uploads.** Follow Google's guide, [Getting started with the
   Google Play Developer API](https://developers.google.com/android-publisher/getting_started):
   - create a service account in Google Cloud, with the Google Play Android Developer API
     enabled, and download its JSON key;
   - in the Play Console under **Users and permissions**, invite the service account's email,
     with permission to release to testing tracks (and to production, if you want
     releases to go there).
5. **Add the key to GitHub.** Add the JSON key's contents as the `release` environment secret
   `PLAY_SERVICE_ACCOUNT_JSON`, then delete the downloaded file.
6. **Choose the track.** Set these **repository variables** (**Settings → Secrets and
   variables → Actions → Variables**). You can change them later, before any release.

   | Variable | Default | Meaning |
   | --- | --- | --- |
   | `PLAY_TRACK` | `internal` | `internal`, `alpha` (closed testing), `beta` (open testing) or `production` |
   | `PLAY_RELEASE_STATUS` | `draft` | `draft` until the app has been published once on Play; then `completed` to roll out straight away |

## 4. Protect `main`, releases and pull requests

These are repository settings on GitHub. Open a pull request first and let its checks run once:
GitHub only offers checks it has seen in the last week when you pick required checks.

### Ruleset for `main`

**Settings → Rules → Rulesets → New ruleset → New branch ruleset**, named `main`:

- *Enforcement status:* **Active**. *Bypass list:* empty, so every change goes through a pull
  request with passing checks.
- *Target branches:* **Include default branch**.
- Turn on **Restrict deletions** and **Block force pushes**.
- Turn on **Require a pull request before merging**, with *Required approvals* at **0**.
  GitHub doesn't let you approve your own pull request, so with a single maintainer, any
  required approval (including *Require review from Code Owners*) would stop you merging
  your own work. Turn on *Require conversation resolution before merging*. Allow the
  **Merge** method (the one used so far); the others are up to you.
- Turn on **Require status checks to pass**, and add **Build, test and lint**,
  **Flag security-sensitive changes**, **Analyze (java-kotlin)** and **Analyze (actions)**,
  each with the source **GitHub Actions** (so nothing else can post a passing result under the
  same name). Leave *Require branches to be up to date before merging* off.
- Turn on **Require code scanning results**: tool **CodeQL**, *Security alerts* **High or
  higher**, *Alerts* **Errors**.
- Leave everything else off. In particular, *Require linear history* would forbid merge
  commits, and *Require signed commits* would reject unsigned pushes.

### Ruleset for release tags

**Settings → Rules → Rulesets → New ruleset → New tag ruleset**, named `Release tags`:

- *Enforcement status:* **Active**. *Bypass list:* **Repository admin**, set to **Always
  allow**.
- *Target tags:* **Include by pattern** `v*`.
- Turn on **Restrict creations**, **Restrict updates** and **Restrict deletions**. Only you
  (as the admin) can then create, move or delete version tags, so only you can start a
  release.

### Actions and security settings

- **Settings → Actions → General:**
  - set *Approval for running fork pull request workflows* to **Require approval for all
    external contributors**;
  - set *Workflow permissions* to **Read repository contents**. Each workflow asks for any
    other permission it needs.
- **Settings → Advanced Security** (or *Code security*): turn on **Private vulnerability
  reporting**, **Dependabot alerts**, **Dependabot security updates**, **Secret scanning** and
  **Push protection**. CodeQL is already configured by `codeql.yml`, so don't enable "default
  setup" as well.

### Checking that it works

- A `git push` straight to `main` is rejected, with a message about the ruleset.
- A pull request's merge box lists the four required checks and waits for them.
- **Settings → Rules → Rulesets → Rule insights** shows what each ruleset allowed or blocked.

## 5. Turn on the AI security review (optional)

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
