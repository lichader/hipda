# Dependencies

The build pins and checks every dependency it downloads, Gradle plugins included (TD-43):

- **Locking.** Each module's `gradle.lockfile` (`hipda/`, `forum/`) and the root `buildscript-gradle.lockfile` (the Gradle plugins) list the exact version every configuration resolves to. A configuration that resolves to a different version fails the build. Locking isn't strict: a configuration with no entry resolves as it would without locking, since AGP resolves internal configurations that only some tasks use.
- **Verification.** [gradle/verification-metadata.xml](../gradle/verification-metadata.xml) holds the SHA-256 of every file Gradle downloads, POMs and Gradle module files included. A file whose checksum differs, or that has no entry, fails the build. Sources and javadoc jars, which IDEs download, are trusted without a checksum.

Both files change only when a dependency changes. Robolectric downloads its Android runtime jars itself, not through Gradle, so the metadata doesn't cover them.

## After a dependency or plugin change

Change the version in the build files, then, from the repository root, rewrite the lockfiles and add the new checksums:

```sh
./gradlew --write-locks --write-verification-metadata sha256 buildEnvironment dependencies :forum:dependencies :hipda:dependencies
./gradlew --write-locks --write-verification-metadata sha256 :hipda:assembleDebug :hipda:assembleRelease
./gradlew --write-locks --write-verification-metadata sha256 :forum:check :forum:jacocoTestReport :hipda:createDebugUnitTestCoverageReport
./gradlew --write-locks --write-verification-metadata sha256 :hipda:lintDebug
```

The first command resolves every configuration that the projects declare and the plugin classpath. The others run what CI runs, which also resolves AGP's internal configurations and downloads files outside the declared ones, such as AAPT2 and lint's checks. They are split as CI splits them; one build with all of them can run out of memory. Each command rewrites the lock state of the configurations it resolves and keeps the rest.

Then check before committing:

- The lockfiles' diff shows only the versions you meant to change and the dependencies they bring in.
- The new entries in `verification-metadata.xml` come from the groups you expect. Writing the metadata only adds entries, so delete those of versions no longer used.
- The same four commands, without the `--write-…` options, pass with an empty Gradle cache, as on CI: run them with `GRADLE_USER_HOME` set to a new empty directory.

AAPT2 is downloaded for the build machine's system, so the metadata also has its macOS and Windows jars, added by hand. When AGP's version changes, add the new AAPT2 version's `-osx.jar` and `-windows.jar` the same way, with the SHA-256 of the files from Google's Maven repository.

If a build fails with `Dependency verification failed`, don't regenerate the metadata to make it pass: first find out why the file differs. The report under `build/reports/dependency-verification/` names the file and both checksums.
