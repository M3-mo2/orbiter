Work only inside this repository. Never leave it.

Read SPEC.md in full before writing code. Then implement the milestones in order,
committing after each one that compiles.

The build is the authority: `./gradlew :app:assembleDebug` must succeed before you
commit. Environment: Android SDK at $HOME/android-sdk (ANDROID_HOME is set),
platform android-34, build-tools 34.0.0, JDK 17.

Do not copy code, strings, or assets from KineMaster. docs/analysis/ contains the
behavioural evidence (screens, features, palette) to match the product surface with.
Every string you write must be your own.

If something cannot be done in this environment (an emulator, a physical device),
implement it and mark it UNVERIFIED in README.md rather than skipping it.
