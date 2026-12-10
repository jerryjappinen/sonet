# Release setup

One-time setup for releasing Sonet and protecting the repository, in two parts:

- **[Part 1: GitHub releases](#part-1-github-releases).** Signed APKs published on this
  repository's Releases page, and checks on every pull request. Enough to start releasing.
- **[Part 2: Google Play](#part-2-google-play).** Can be done any time later. Until it's
  turned on, releases are on GitHub only.

Once a part is done, each release is a few steps: see [RELEASING.md](RELEASING.md).

| What | Where |
| --- | --- |
| Mark a release | `scripts/release.sh X.Y.Z` |
| Build, sign and publish | `.github/workflows/release.yml` (runs on `vX.Y.Z` tags) |
| Pull request checks | `.github/workflows/checks.yml`, `codeql.yml`, `security-review.yml` |
| Dependency updates | `.github/dependabot.yml` |
| Reporting vulnerabilities | `SECURITY.md` |

## Part 1: GitHub releases

### 1. Make the repository public

GitHub releases are meant for anyone to download, and several protections below only work on
public repositories on a free plan: CodeQL results, and the rulesets. (In a private
repository, CodeQL's results upload is refused and the rulesets aren't enforced.)

Before you do, know what becomes public:

- **All of the code and its full history.** It was checked on 10 December 2026: no keys,
  passwords or tokens were ever committed, and `.gitignore` now keeps key files out.
- **The name and email address on every commit.** To keep your email private in future
  commits, turn on *Keep my email addresses private* in your GitHub account's email settings
  and use the `@users.noreply.github.com` address it gives you as `git config user.email`.
  Past commits keep the address they have.
- **Android Studio settings in `.idea/`**, including one that names your emulator's path on
  your Mac. Nothing sensitive.

Then: **Settings → General → Danger Zone → Change repository visibility → Change to public**.
Re-run any checks that failed while the repository was private.

### 2. Create the release key

The key signs every release, and every update must be signed with the same key: Android won't
install an update signed with a different one. So **back it up somewhere safe** (a password
manager, for example). If it's lost, people can't update to new releases without
uninstalling first. The same key will be used for Google Play later (part 2), so that
installs from GitHub and from Google Play can update each other.

```bash
keytool -genkeypair -v -keystore sonet-release.jks -storetype PKCS12 \
  -alias sonet -keyalg RSA -keysize 4096 -validity 10000
```

Keep the file outside the repository. `.gitignore` also ignores `*.jks` files, in case one
ends up in it.

### 3. Make a "release" environment with the signing secrets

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

### 4. Protect `main`, releases and pull requests

These are repository settings on GitHub. Open a pull request first and let its checks run once:
GitHub only offers checks it has seen in the last week when you pick required checks.

#### Ruleset for `main`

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

#### Ruleset for release tags

**Settings → Rules → Rulesets → New ruleset → New tag ruleset**, named `Release tags`:

- *Enforcement status:* **Active**. *Bypass list:* **Repository admin**, set to **Always
  allow**.
- *Target tags:* **Include by pattern** `v*`.
- Turn on **Restrict creations**, **Restrict updates** and **Restrict deletions**. Only you
  (as the admin) can then create, move or delete version tags, so only you can start a
  release.

#### Actions and security settings

- **Settings → Actions → General:**
  - set *Approval for running fork pull request workflows* to **Require approval for all
    external contributors**;
  - set *Workflow permissions* to **Read repository contents**. Each workflow asks for any
    other permission it needs.
- **Settings → Advanced Security** (or *Code security*): turn on **Private vulnerability
  reporting**, **Dependabot alerts**, **Dependabot security updates**, **Secret scanning** and
  **Push protection**. CodeQL is already configured by `codeql.yml`, so don't enable "default
  setup" as well.

#### Checking that it works

- A `git push` straight to `main` is rejected, with a message about the ruleset.
- A pull request's merge box lists the four required checks and waits for them.
- **Settings → Rules → Rulesets → Rule insights** shows what each ruleset allowed or blocked.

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

### Part 1 done

Releases now build, and their APKs appear on the Releases page: make the first one as
described in [RELEASING.md](RELEASING.md). The Google Play upload stays off until part 2.

## Part 2: Google Play

Do this whenever you're ready to publish on Google Play. Releases made before then keep
working: their version codes are lower, so later releases still count as updates.

### 6. Create the app, with your release key

1. In the [Play Console](https://play.google.com/console), create the app.
2. Under **Test and release → App integrity**, choose to use your own key, and upload the
   release key from step 2 (`sonet-release.jks`) as the **app signing key**. Google Play then
   signs installs with the same key as the GitHub APKs, so people can switch between the two
   without uninstalling. (If Google generates a key instead, installs from GitHub and from
   Google Play can't update each other.)

### 7. Upload the first bundle by hand

Google Play's API can't upload an app's very first bundle, so this one goes in by hand:

1. Open the **Release** run of your latest release under the repository's **Actions** tab, and
   download its `release` artifact. It holds `sonet-X.Y.Z.aab`. (Artifacts are kept for 90
   days; if it's gone, make a new patch release first.)
2. In the Play Console, create a release on the **Internal testing** track and upload the
   `.aab` file.

### 8. Create a service account for uploads

Follow Google's guide, [Getting started with the Google Play Developer
API](https://developers.google.com/android-publisher/getting_started):

- create a service account in Google Cloud, with the Google Play Android Developer API
  enabled, and download its JSON key;
- in the Play Console under **Users and permissions**, invite the service account's email,
  with permission to release to testing tracks (and to production, if you want releases to
  go there).

### 9. Turn on uploads from GitHub

1. Add the JSON key's contents as the `release` **environment secret**
   `PLAY_SERVICE_ACCOUNT_JSON`, then delete the downloaded file.
2. Add these **repository variables** (**Settings → Secrets and variables → Actions →
   Variables**):

   | Variable | Value | Meaning |
   | --- | --- | --- |
   | `PLAY_UPLOAD` | `true` | Turns on the upload. Remove it (or set anything else) to go back to GitHub-only releases. |
   | `PLAY_TRACK` | `internal` (default) | `internal`, `alpha` (closed testing), `beta` (open testing) or `production` |
   | `PLAY_RELEASE_STATUS` | `draft` (default) | `draft` until the app has been published once on Play; then `completed` to roll out straight away |

### Part 2 done

From the next release on, the bundle is also uploaded to Google Play, on the track you chose.

## What checks every pull request

| Check | What it does |
| --- | --- |
| **Build, test and lint** | Checks the Gradle wrapper hasn't been tampered with, builds the debug and (unsigned) release app, and runs the unit tests and lint. Lint errors fail the check. |
| **Flag security-sensitive changes** | Adds warnings, and a list in the job summary, for changes to permissions, exported components, dependencies, the build, CI, and new code that uses the network, reflection, logging and the like. It never fails the check, and reads its rules from the base branch. |
| **CodeQL** | GitHub's static analysis of the Kotlin code and of the workflows, with the extended security queries. Also runs weekly on `main`. |
| **Security review** | Claude's review (optional, see step 5). |

Dependabot opens weekly pull requests for new versions of dependencies and actions. Actions are
pinned to exact commits, so a changed tag can't change what runs; Dependabot keeps the pins up
to date.
