# Releasing Foldbar

1. Work on a branch and open a pull request; CI runs the unit tests and a build.
2. In the release PR, raise `versionCode` and `versionName` in `app/build.gradle.kts`.
3. After merging, tag `main` with the version and push the tag:

   ```bash
   git tag v0.3.0 && git push origin v0.3.0
   ```

4. The Release workflow checks that the tag matches `versionName`, runs the tests, builds the APK,
   checks it is signed with Foldbar's key and publishes a GitHub release with `foldbar-<version>.apk`.
   Phones running Foldbar pick it up from Settings → Updates (or the daily check).

The signing key is the `DEBUG_KEYSTORE_B64` repository secret (the keystore, base64). Every build so
far is signed with it, so changing it means everyone has to uninstall and reinstall once.
