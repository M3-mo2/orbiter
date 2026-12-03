Add a release workflow that publishes the APK when a tag is pushed, and make the build report
what it verified.

The existing `.github/workflows/build.yml` builds on every push to `main` and uploads an artifact.
That is not enough: an artifact expires and cannot be installed by anyone who is not signed in.

**Do not run Gradle locally. Do not change `gradle.properties`.** Own only `.github/`.

## Deliver

### 1. `.github/workflows/release.yml`

Triggered on `push` of tags matching `v*`, and on `workflow_dispatch` with an optional `tag` input.

It must:

1. check out the tag
2. set up JDK 17 and the same Android SDK steps `build.yml` uses — copy them, do not invent
   a different setup, because that setup is the one that works on `ubuntu-latest`
3. run `./gradlew :app:assembleDebug` **and** `./gradlew test`; fail the job if either fails
   (unlike `build.yml`, `continue-on-error` must not be used here: a release that ships a broken
   tree is worse than no release)
4. rename the APK to `orbiter-<tag>.apk`
5. compute its SHA-256 and size, and write a short release body containing: the tag, the commit
   subject, the test count if it can be parsed from the XML results, the byte size and the
   SHA-256
6. create a GitHub release with `softprops/action-gh-release@v2`, attaching the APK, marked
   `prerelease: true` (these are debug builds)

### 2. `.github/workflows/build.yml`

Add a step after the tests that prints a one-line summary to the job log: the number of test
results found, how many failed, and the APK size in bytes. It must not fail the job.

### 3. A tag

Create and push the tag `v0.8.0` on the current `main` head so the workflow runs once and proves
itself. Use the message `0.8.0 — the geometry, the browser, the components`.

## Verification, and this is the part that matters

After pushing the tag, watch the run with `gh run list` and `gh run watch` until it finishes.
Then **fetch the release and confirm the asset exists and its size matches** with
`gh release view v0.8.0 --json assets`. Paste that JSON in your final message. A workflow that
ran green but produced no asset is a failure, and this project has already shipped one of those.

Your final message must contain the release URL and the asset's size and digest as reported by
`gh`, not as reported by the workflow's own log.

## Gate

Commit:

```
ci: publish the APK to a GitHub release on a tag, with its digest
```

Body: the tag pushed, the run id, and the asset size and digest read back from the release.
