# Releasing Foldbar

1. Work on a branch and open a pull request; CI runs the unit tests and a build. Merge it.
2. On GitHub: Actions → Release → Run workflow (branch `main`). `bump` is `minor` by default, so
   0.2.0 becomes 0.3.0; pick `patch` (0.2.1) or `major` (1.0.0) when that fits better. Or from a
   terminal:

   ```bash
   gh workflow run release.yml -f bump=minor
   ```

3. The workflow takes the latest release, raises its version, runs the tests, builds the APK with
   that version, checks it is signed with Foldbar's key and publishes release `v<version>` with
   `foldbar-<version>.apk`, tagging the commit it built. Phones running Foldbar pick it up from
   Settings → Updates (or the daily check).

Nobody edits the version in `app/build.gradle.kts`: it comes from the release (`-PappVersion`), and a
local build uses the latest `v*` tag. `versionCode` is worked out from it (1.2.3 → 10203), so every
release is higher than the one before. Pushing a tag by hand (`git tag v0.3.1 && git push origin
v0.3.1`) also releases that version.

The signing key is the `DEBUG_KEYSTORE_B64` repository secret (the keystore, base64). Every build so
far is signed with it, so changing it means everyone has to uninstall and reinstall once.
