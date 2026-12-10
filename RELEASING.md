# Releasing Sonet

How to make a release, once the one-time setup in [RELEASE_SETUP.md](RELEASE_SETUP.md) is done.

A release is a version tag on `main`. Pushing the tag builds a signed APK and publishes it on
this repository's Releases page. Once Google Play is set up ([part 2 of the
setup](RELEASE_SETUP.md#part-2-google-play)), the app bundle is also uploaded there. Steps
marked **Google Play** only apply from then on.

## 1. Get `main` ready

- Merge everything that should ship into `main` through pull requests, with all checks
  passing. Look at any security findings on those pull requests (CodeQL, the sensitive-change
  warnings, the Claude review) before merging.
- Update your local `main`:

  ```bash
  git switch main
  git pull
  ```

## 2. Pick the version number

Versions are `MAJOR.MINOR.PATCH`, and each must be higher than the last:

- **Patch** (`1.0.0` → `1.0.1`): fixes only.
- **Minor** (`1.0.1` → `1.1.0`): new features.
- **Major** (`1.1.0` → `2.0.0`): big changes, such as something users need to redo.

Never reuse a version, even if its release failed. Minor and patch numbers must stay below
1000, since they make up the version code (`1.2.3` becomes `1002003`), which Android uses to
tell which release is newer.

**Google Play:** if this release should go to a different track than the last one (for
example from internal testing to production), change the `PLAY_TRACK` and
`PLAY_RELEASE_STATUS` repository variables first; see [step 8 of the
setup](RELEASE_SETUP.md#8-turn-on-uploads-from-github).

## 3. Tag the release

```bash
scripts/release.sh 1.2.0
```

The script checks that you're on `main`, with nothing uncommitted and in sync with GitHub, and
that the version is newer than the last one. It shows the commit it will tag and asks before
tagging `v1.2.0` and pushing the tag. Pushing the tag starts the **Release** workflow.

## 4. Approve and follow the build

Open the repository's **Actions** tab and the **Release** run for the tag.

- If the `release` environment has required reviewers, the run waits for you: click **Review
  deployments**, tick `release` and **Approve and deploy**. **Google Play:** it asks once more
  for the upload.
- The run then:
  1. checks that the tag is on `main` and works out the version code;
  2. runs the unit tests and builds the APK and app bundle, signed with the release key;
  3. publishes a GitHub release named "Sonet 1.2.0", with the APK, its SHA-256 checksum and
     release notes made from the pull requests merged since the last release;
  4. **Google Play:** uploads the bundle and its R8 mapping file. Until then, the
     *Upload to Google Play* job shows as skipped.

The APK, bundle and mapping file are also kept as the run's `release` artifact for 90 days.

## 5. Check the results

- **GitHub:** open the release under **Releases**. Edit the notes if you want to explain
  the changes better than the pull request titles do. Optionally install the APK on a phone
  to check it.
- **Google Play:** in the Play Console, open the track you released to.
  - With `PLAY_RELEASE_STATUS` set to `draft`, the release is waiting there: check it, add
    release notes, and click **Review release → Start rollout**.
  - With `completed`, it's already rolling out after Google's review.
  - To go from testing to production, either promote the release in the Play Console, or
    change `PLAY_TRACK` before the next release.

## If something goes wrong

- **The release failed before publishing:** fix the problem on `main` with a pull request,
  then release the next patch version.
- **The run says a secret isn't set:** see [RELEASE_SETUP.md](RELEASE_SETUP.md).
- **A bad release reached users:** release a fixed patch version. On GitHub you can also
  delete the release (the tag stays, so the version isn't reused).
- **Google Play:** if the GitHub release worked but the upload failed, re-run the failed job
  from the workflow run; it uses the bundle that was already built. To stop a bad release,
  halt its rollout in the Play Console.
