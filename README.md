# readaloudkit-kotlin

[![Tests](https://github.com/apakabarlabs/readaloudkit-kotlin/actions/workflows/tests.yml/badge.svg)](https://github.com/apakabarlabs/readaloudkit-kotlin/actions/workflows/tests.yml)
[![Documentation](https://github.com/apakabarlabs/readaloudkit-kotlin/actions/workflows/documentation.yml/badge.svg)](https://apakabarlabs.github.io/readaloudkit-kotlin/)

Decides whether a person reading a printed text aloud said what is written, and
holds that decision in one place so that every side of a product answers the
same way.

A recogniser does not return the text that was read. It returns today's spelling
for an old one, a word boundary in the wrong place, and now and then a different
word for the same sound. What counts as having said a word is therefore a rule,
not a comparison, and a rule that lives in two places drifts: the phone clears a
line the server holds, and nobody can say which is right.

This is a Kotlin/JVM port of [readaloudkit-swift](https://github.com/apakabarlabs/readaloudkit-swift),
with the same names, held to the same shared cases. It is built on
[readalign-kotlin](https://github.com/apakabarlabs/readalign-kotlin), as the Swift
library is built on readalign-swift.

## What it decides

- **Whether a word was said.** The recogniser's output is lined up against the
  text, and each pair is the written word itself or a spelling written down for
  the build that misheard it.
- **What a build is allowed to mishear.** `RecognizerQuirks` carries those
  spellings, narrowed where a word is only misheard in one turn of phrase.
- **What a recogniser answers.** `SpokenLineTracker.corrected(transcript)` applies a
  build's table to its own transcript, so a transcript leaves the recogniser already
  patched and whatever checks it needs no table of the build that heard it.
- **Where the reader is.** Which line is being read, which words of it are
  already behind, and which word the narration is on.
- **Whether a piece is finished**, and what a stage of a drill still owes.

## Use

```kotlin
import fm.apakabar.readalign.Numerals
import fm.apakabar.readaloudkit.Elisions
import fm.apakabar.readaloudkit.RecognizerQuirks
import fm.apakabar.readaloudkit.SpokenLineTracker
import fm.apakabar.readaloudkit.WordTokenizer

val tokenizer = WordTokenizer(interiorMarks = work.interiorMarks)
val elisions = Elisions(fullForms = work.elisions)
val tracker =
    SpokenLineTracker(
        lines = lines,
        quirks = RecognizerQuirks.none,
        elisions = elisions,
        tokenizer = tokenizer,
        numerals = Numerals.of("eng"),
    )
val saidEveryWord = tracker.progress(heard = transcript).isComplete
```

`work` stands for the data that comes with the work, not with this library: the marks
its script keeps inside a word, such as an apostrophe or a hyphen, and the full forms of
each elided spelling it prints, such as `tattered` for `tatter’d`. Nothing here knows a
language or picks one for you, and an elision the work does not list is not restored.

A written word nothing was heard for is left out of `SpokenWords.check(...).matches`
altogether, so comparing how many matches were faithful with how many there were
does not show that every word was said; `isComplete` does.

Where a character ends and whether it is a letter follow the Unicode data of the
platform the code runs on: the JDK's own tables on the JVM, the system's ICU on Android.
Two runtimes of different ages can cut a character Unicode has since changed in
different places, and nothing here promises otherwise.

Every Kotlin example in this README is code the tests run, and a test fails when one is
not.

## Checking an incomplete reading

Give `SpokenLineTracker` a `ReadingFallback` to retry only the gaps left
after matching words. The tracker applies the extra spelling and number
rules first. For each remaining gap with both printed and spoken words it
calls `accepted` once. The callback sees maps keyed by original index of `expected`
and `heard`, and the suggested `matches`. Return the set of printed indices
to credit. All indices are positions in the original lists, starting at zero.
For example, if the first word matches and the next two were spoken together,
check the joined spelling before returning indices 1 and 2. A gap with no
speech remains incorrect. This affects `progress` only.

## Cases

What the library answers for a given input is written down once, in YAML under
`Tests/ReadAloudKitTests/Resources/` in readaloudkit-swift, and copied into
`src/test/resources/` here with `make sync-yaml` in readaloudkit-swift. A test fetches each listed file from
that repository's `main` and fails when the copy differs, so the ports cannot quietly
drift apart.

## Reading what the server publishes

`PublishedAlignment.decode` and `RecognizerQuirks.decode` refuse a document that lacks a
field or holds a value of another type, and read past a field they do not know. An app
already installed cannot learn a field the server adds later, so such a field must not
stop it. A key repeated within one object keeps one of its values; which one is not
promised and may differ between ports.

That leniency rests on a contract with the server. It may add a field, but never one
that changes the meaning of a field the library already reads, such as a field that
narrows an allowance, and it never renames or drops a field. The library cannot tell a
break of that contract from an added field: an allowance whose `after` is misspelt is
read as an allowance with no `after`, allowed after any word.

An empty `after` limits an allowance to the start of a check, where no written word
comes before: the first word of a take graded on its own, wherever the take stands in
the work. A version older than 0.9 reads it as a word, compares it with the word before
and never finds it, so it loses the allowance rather than widening it to every
occurrence of the word.

## Install

Every version is published to GitHub Packages. Maven Central gets the latest version once
a month, so a new version may not be there yet. ReadAloudKit depends on readalign-kotlin,
so the build needs the repositories of both. A test holds the version below to the latest
one in the CHANGELOG.

In `settings.gradle.kts`:

```kts
dependencyResolutionManagement {
    repositories {
        mavenCentral()
        listOf("readaloudkit-kotlin", "readalign-kotlin").forEach { library ->
            maven("https://maven.pkg.github.com/apakabarlabs/$library") {
                name = library
                credentials {
                    username = providers.gradleProperty("gpr.user")
                        .orElse(providers.environmentVariable("GITHUB_ACTOR")).orNull
                    password = providers.gradleProperty("gpr.key")
                        .orElse(providers.environmentVariable("GITHUB_TOKEN")).orNull
                }
                content { includeModule("fm.apakabar", library) }
            }
        }
    }
}
```

In the module's `build.gradle.kts`:

```kts
dependencies {
    implementation("fm.apakabar:readaloudkit-kotlin:0.10.0")
}
```

GitHub Packages asks for a token even for a public package:

- On your machine, create a
  [personal access token (classic)](https://docs.github.com/en/authentication/keeping-your-account-and-data-secure/managing-your-personal-access-tokens)
  with the `read:packages` scope, and set `gpr.user` to your GitHub login and `gpr.key` to
  the token in `~/.gradle/gradle.properties`.
- In GitHub Actions, give the job `packages: read` and pass `${{ github.token }}` to the
  Gradle step as `GITHUB_TOKEN`.

A version that is on Maven Central needs only `mavenCentral()` and no token.

It is built for Java 17 and runs there, Android included. It splits text into extended
grapheme clusters with `java.text.BreakIterator` and needs no other library for it. On a
JVM that class does this correctly from Java 21: on Java 17 a word held together by a
zero-width joiner or non-joiner, as in Persian or Bengali, comes apart in two. On Android
the class comes from the platform's ICU rather than from a JDK.

The API is not settled before 1.0 and may change between minor versions.

## Documentation

The [Dokka API reference](https://apakabarlabs.github.io/readaloudkit-kotlin/) is generated from the public Kotlin API and deployed by GitHub Actions.

## Develop

```bash
make test
make lint
make docs
make build
make -C ../readaloudkit-swift sync-yaml   # after the cases change there
```

Every version is published to GitHub Packages by the [Release workflow](https://github.com/apakabarlabs/readaloudkit-kotlin/actions/workflows/release.yml).
Once a month the [Maven Central workflow](https://github.com/apakabarlabs/readaloudkit-kotlin/actions/workflows/maven-central.yml)
publishes a released version there, built from its tag.

## Lines of Code

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="https://raw.githubusercontent.com/apakabarlabs/readaloudkit-kotlin/main/.github/loc-history-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset="https://raw.githubusercontent.com/apakabarlabs/readaloudkit-kotlin/main/.github/loc-history-light.svg">
  <img alt="Lines of Code graph" src="https://raw.githubusercontent.com/apakabarlabs/readaloudkit-kotlin/main/.github/loc-history-light.svg">
</picture>
