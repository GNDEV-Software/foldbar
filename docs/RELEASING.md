# Releasing Foldbar

There are two kinds of build, and the Release workflow (Actions → Release → Run workflow) makes both:

| channel | build | from | published as | who gets it |
|---|---|---|---|---|
| `prod` (default) | **release** build | `main` only | the latest release, `v0.5.0` | phones update to it (Settings → Updates, or the daily check) |
| `dev` | **debug** build | any branch | a pre-release, `v0.5.0-dev.1`, `-dev.2` … | whoever installs the APK by hand; phones never update to it on their own |

## A prod release

1. Work on a branch and open a pull request; CI runs the unit tests and a build. Merge it.
2. Run the workflow on `main` with channel `prod`. `bump` is `minor` by default, so 0.4.0 becomes 0.5.0;
   pick `patch` (0.4.1) or `major` (1.0.0) when that fits better. From a terminal:

   ```bash
   gh workflow run release.yml -f channel=prod -f bump=minor
   ```

3. The workflow takes the latest release, raises its version, runs the tests, builds the **release** APK,
   checks it (not debuggable, the version it should be, signed with Foldbar's key) and publishes release
   `v<version>` with `foldbar-<version>.apk`, tagging the commit it built.

## A dev build, to try something before it is released

```bash
gh workflow run release.yml --ref my-branch -f channel=dev
```

This builds that branch as a **debug** APK, numbered after the release it is heading for: with 0.4.0
out, `bump=minor` gives `0.5.0-dev.1`, then `-dev.2` on the next run. It is published as a pre-release
(not "latest"), so the Updates screen ignores it. Install it by hand over the current app: it is signed
with the same key, and its version code sits between 0.4.0 and 0.5.0, so 0.5.0 later updates it.

## Versions

Nobody edits the version in `app/build.gradle.kts`: it comes from the release (`-PappVersion`), and a
local build uses the latest `v*` tag. `versionCode` is worked out from it, e.g. 0.4.0 → 40099,
0.5.0-dev.3 → 50003, 0.5.0 → 50099, so every build is higher than the one before it. Pushing a tag by
hand (`git tag v0.5.1 && git push origin v0.5.1`, or `v0.6.0-dev.2` for a dev build) does the same for
that version.

The signing key is the `DEBUG_KEYSTORE_B64` repository secret (the keystore, base64): the key every
Foldbar build so far is signed with, prod and dev alike, so changing it means everyone has to uninstall
and reinstall once. The name says "debug" only because it is the Android debug keystore of the machine
the first builds were made on; the prod APK is still a release build.
