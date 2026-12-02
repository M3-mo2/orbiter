Work only inside this repository. Never leave it.

Read SPEC.md in full before writing code.

## The build runs on GitHub Actions, not here

Do NOT run ./gradlew assembleDebug, build, or test in this container. There is not
enough memory for Gradle, and a Gradle run here has already killed agents with
`Failed to create thread`. Your commit is pushed, and the CI workflow
(.github/workflows/build.yml) builds the APK and runs the tests.

So the loop is:
1. write the code
2. check it by reading it — imports, symbol names, Gradle coordinates, version catalog
   keys. Every dependency you reference MUST exist in gradle/libs.versions.toml.
3. commit with the milestone message
4. you are done; CI reports the verdict

If you are unsure whether an API exists, prefer the boring, documented one. A compile
error in CI costs a full round trip.

## Rules

- Do not copy code, strings, or assets from any commercial app. docs/analysis/ holds the
  behavioural evidence to match the product surface with; every string you write is yours.
- Anything that needs an emulator or a device cannot be verified here — implement it and
  mark it UNVERIFIED in README.md.
