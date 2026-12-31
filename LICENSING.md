# Licensing

BookGoblin's original code and documentation owned by RobinV87 are licensed under the GNU General Public License, version 3 only (`GPL-3.0-only`). See [LICENSE](LICENSE) for the full terms. You may use, modify, and redistribute that material subject to those terms.

Third-party code, libraries, fonts, artwork, book covers, metadata, trademarks and other material are not relicensed by this notice. Their respective owners retain their rights, and any separate license and attribution requirements continue to apply. The project does not claim ownership of book content or cover artwork obtained through external services.

## Direct dependencies

The following is a starting point for tracking upstream license obligations, not an exhaustive inventory of all transitive dependencies or packaged assets. See the pinned dependency versions in [app/build.gradle.kts](app/build.gradle.kts).

| Dependency | Upstream license |
| --- | --- |
| [AndroidX and Jetpack Compose](https://github.com/androidx/androidx/blob/androidx-main/LICENSE.txt) | Apache-2.0 |
| [ZXing Android Embedded](https://github.com/journeyapps/zxing-android-embedded) and [ZXing](https://github.com/zxing/zxing) | Apache-2.0 |
| [commonmark-java and table extension](https://github.com/commonmark/commonmark-java/blob/commonmark-parent-0.24.0/LICENSE.txt) | BSD-2-Clause |
| [Coil 2.7.0](https://github.com/coil-kt/coil/blob/2.7.0/LICENSE.txt) | Apache-2.0 |
| [GoblinEngine](https://github.com/RobinV87/GoblinEngine) (optional build variants) | See the license for the exact upstream version used |
| [JUnit 4.13.2](https://github.com/junit-team/junit4/blob/r4.13.2/LICENSE-junit.txt) (test only) | EPL-1.0 |
| [JSON-java 20240303](https://github.com/stleary/JSON-java/blob/20240303/LICENSE) (test only) | Public domain, per upstream |

Preserve upstream license texts, copyright notices and required attribution in distributions. For binary releases, make the corresponding source and required build scripts for the exact released version available as required by the GPL, along with third-party notices and source obligations where applicable. A release must not be described as fully audited for licensing merely because this file exists.

This notice does not modify existing third-party terms or certify the provenance of independently sourced content.

Before distributing a GPL-licensed combined APK, review the exact GoblinEngine dependency version and its complete runtime dependency graph, particularly optional Google Play services/authentication components, for GPL compatibility. A source-only licensing change is not proof that existing or future binaries satisfy every dependency's terms.
