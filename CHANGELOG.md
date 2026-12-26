# Changelog

ReadAloudKit for Kotlin checks a reading aloud of a printed text against that text:
which written words were said, where in the text the reader is, and when each word
sounds in a recorded narration.

## 0.10.0

### Fixed

- A hearing table may vouch for a spelling with a figure that stands for two written
  words, such as `fall4` for "fall for": both words are now accepted. This needs
  ReadAlign 0.33.0, which this version requires.

### Upgrading

- No code changes. Hearing tables need no change.

## 0.9.0

### Added

- An allowance in a hearing table can hold only at the start of a check: give it an
  empty `after`. It accepts the first word of a take graded on its own, and not the
  same word after any other written word. `allows` without `after` asks about that
  start.

### Upgrading

- Hearing tables need no change. A table that scopes an allowance this way is safe
  for older versions: they apply it nowhere, so a reading that needs it is refused
  there, but no other reading is accepted.

## 0.8.1

### Changed

- When matching speech to printed text, ReadAloudKit now reuses each normalized
  spelling for the duration of one alignment. Matches and scores stay the same.
  You can keep your existing code and hearing tables.

## 0.8.0

### Changed

- `ReadingFallback` now lets you check a whole gap between accepted words, even
  when the recogniser split one word or joined several. A gap without speech
  cannot earn credit.

### Fixed

- A spelling rule conditioned on the previous word now works at the start of
  a gap, even when the first pass already accepted that previous word.

### Upgrading

- Replace the `accepts` predicate with an `accepted` callback. It receives a gap
  with printed words (`expected`), spoken words (`heard`) and aligned pairs
  (`matches`). Return a set of printed word indices instead of a Boolean.
  All indices start at zero in the original lists and keep their values inside
  the gap. The tracker ignores indices outside the gap.
  To keep a one-to-one rule, iterate over `gap.matches` and compare the words
  at each pair of indices. You can also credit words without an aligned pair.
  For example, for “blue sea bird” heard as “blue seaburd”, the callback can
  return indices 1 and 2 after checking the joined spelling.
- If you do not use `ReadingFallback`, no changes are needed.

## 0.7.0

### Added

- `SpokenLineTracker` takes an optional `ReadingFallback`, a second, more lenient check.
  It runs only when `progress` finds that some printed word was not said. Words already
  counted as said stay so; the words between them are matched again, and your own function
  decides whether a word heard differently counts. Without a `ReadingFallback` nothing
  changes. `SpokenWords.Check.refined` does the same matching without a tracker.

- `RecognizerQuirks`, the spellings a recognizer may return for a printed word, takes an
  optional `letterReplacements` map of lowercase letters to treat as the same. With
  `mapOf("á" to "a")`, a printed `está` heard as `esta` counts as said.

### Changed

- `SpokenWords.check` compares a number read in several words word by word, not as one
  run of letters.

- The ReadAlign dependency moves from 0.25.0 to 0.28.0 and comes with this library. It matches Polish numbers, a printed
  `twelve-hour` heard as `12 hour`, and a Serbian reading of two numbers that speech
  recognition joined with a hyphen, such as `9-8`.

- Every version is now published to GitHub Packages, and Maven Central gets the latest one
  once a month. To use 0.7.0 before it is on Maven Central, add the GitHub Packages
  repositories of ReadAloudKit and ReadAlign as the README shows.

## 0.6.0

### Added

- A number counts as said whichever way it is written: printed `twelve dollars` heard as
  `$12`, printed `mil novecientos noventa y seis` heard as `1996`, printed `„25. maj”`
  heard as `dvadeset peti`. A reader who says a different number is not credited, and
  neither is one whose recogniser wrote figures for words when no language is given.
  How a language says a number is ReadAlign's `numbers.yaml`; `eng`, `spa` and `srp` are
  there.

### Changed

- `SpokenLineTracker(line, …)`, `SpokenLineTracker(lines, …)`, `SpokenWords.check` and
  `SpokenLineTracker.isFaithful` take `numerals` with no default, as they take
  `elisions`: pass `Numerals.of(code)` from ReadAlign for the language of the lines, or
  null for a language it does not describe: `SpokenLineTracker(lines, quirks, elisions,
  tokenizer)` becomes `SpokenLineTracker(lines, quirks, elisions, tokenizer,
  Numerals.of("eng"))`.
- `WordTokenizer` keeps figures in a word, wherever they stand, with a punctuation mark
  between two figures and a currency sign, `%` or `‰` beside them: `4.30`, `$12`, `10%`,
  `21st` are one word each. Before, figures were not part of any word and a printed
  number in figures could not be said at all. A line with figures now has more words, so
  its word indices and `lineLengths` change, and a `NarrationAlignment` built before
  0.6.0 from text with figures is refused with `wordCountMismatch` until it is built
  again. Where `numerals` is null, printed figures are credited only to the same
  figures, so a reader who says `twelve` for a printed `12` does not finish the line.
- `TranscriptAligner.timings` takes no numerals: a narrator who says a printed number in
  words leaves it unmatched, and it is given time as unmatched words are.
- ReadAlign 0.25.0 changes what counts as the same word, and quirks and elisions reach
  it through `equivalent`: `$12` is no longer `12`, `COVID-19` is no longer a heard
  `COVID`, and a quirk keyed by the letters of a word with figures no longer applies.
  Its notes list the rest.
- `SpokenWords.check` no longer takes `threshold`; it compares words at the tracker's
  close-similarity threshold, which was its default and which no caller changed.
- The library now needs ReadAlign 0.25.0 or later, where numbers are read. It is an `api`
  dependency, so an app that calls ReadAlign's `align` itself passes
  `language = SpokenLanguage(weighting)` in place of `weighting`.

## 0.5.0

### Changed

- `SpokenLineTracker` counts printed words as said when the recogniser wrote any number
  of them as one word: "I am a nurse at the hospital." heard as "I am anurseat the
  hospital.", or "Dobro jutro, kako ste danas?" heard as "Dobrojutrokakostedanas?". The
  heard word must be those printed words written together, letter for letter and in
  order; case, punctuation and accents on Latin letters are ignored, as in every match,
  and no other letter may differ. Before, three or more printed words written as one
  came back as missed unless the `RecognizerQuirks` hearing table listed them. The
  package now needs readalign-kotlin 0.24.0, where this match lives. The same as
  readaloudkit-swift 0.5.0, checked against the same shared cases.
- `NarrationTimeline.leadIn`, `NarrationTimeline.linePause` and
  `SpokenLineTracker.closeSimilarityThreshold` are renamed to Kotlin constant names:
  `NarrationTimeline.LEAD_IN`, `NarrationTimeline.LINE_PAUSE` and
  `SpokenLineTracker.CLOSE_SIMILARITY_THRESHOLD`. Their values are unchanged; rename
  them where you use them.

## 0.4.0

### Added

- `SpokenLineTracker.corrected(transcript)`: a transcript with the tracker's hearing
  table applied, the answer a recogniser gives once it carries its own table. Every
  span the table lets stand for printed words comes back in the printed spelling; the
  rest, case and punctuation included, stays as heard. A full form the work lists for
  an elided spelling is left as heard, since saying it already counts as saying the
  printed word. Call it with the table of the build that heard the transcript, then
  check the result with `RecognizerQuirks.none`, as you would a transcript from a
  server that applies its own table. The same as readaloudkit-swift 0.4.0, checked
  against the same shared cases.

## 0.3.1

### Changed

- Built for Java 17 instead of Java 21. 0.3.0 could not be added to an Android app or
  a JVM project on Java 17; 0.3.1 can, with no change to your code. Behaviour on Java 21
  is the same as 0.3.0's. On a Java 17 JVM, a word held together by a zero-width joiner
  or non-joiner, as in Persian or Bengali, is split in two, because that JDK's
  `java.text.BreakIterator` does not keep it whole. On Android, `BreakIterator` is the
  platform's own, built on the device's ICU, so how such a word is split follows the
  device rather than a JDK.

## 0.3.0

### Added

- The first release: the Kotlin/JVM port of
  [readaloudkit-swift](https://github.com/apakabarlabs/readaloudkit-swift) 0.3.0,
  numbered 0.3.0 to match the Swift release it ports. It is published on Maven Central
  as `fm.apakabar:readaloudkit-kotlin`, needs Java 21 or later, and is built on
  [readalign-kotlin](https://github.com/apakabarlabs/readalign-kotlin) 0.17.2. It gives
  the answers the Swift library gives, checked against the same shared test cases: the
  passage and its words, the check of a spoken attempt, narration alignment and
  timelines, verse layout, staged-reading progress, and the playback and waveform
  envelopes.
- Names follow the Swift library, written the Kotlin way: enum cases in upper case
  (`StageState.COMPLETE` for `.complete`), line ranges as `IntRange`, times as `Double`
  seconds, and malformed JSON refused with `SerializationException` where Swift throws
  `DecodingError`. Two names differ:
  - `StageState.stored(raw)` for Swift's `StageState(stored:)`. It throws
    `UnknownStageState` for a stored number other than 0, 1 or 2, such as one a newer
    version of your app wrote.
  - `NarrationTimeline.wordAtFraction(fraction, ofLine, timings)` and
    `wordAtFraction(fraction, ofLines, timings)` for Swift's
    `NarrationTimeline.word(atFraction:ofLine:in:)` and `word(atFraction:ofLines:in:)`,
    since Kotlin cannot tell them from `word(at, ofLines, timings)` by argument labels.
- Two JSON documents your server may publish are read: a *narration alignment*, the
  start and end time of every word in a recorded reading, by `PublishedAlignment.decode`
  in the shape `{"version": ..., "alignment": {...}}`; and a *hearing table*, the
  spellings one speech-recognition model build is known to write for particular words,
  by `RecognizerQuirks.decode(data, build)` in the shape
  `{"build": ..., "version": ..., "words": {written: [{"heard": ..., "after": ...}]}}`:
  `build` is the recogniser build's name; `version` is a string that changes whenever
  the table does, required but not otherwise used by the library; each key of `words` is
  a word as printed, and each of its entries allows the recogniser to return `heard` for
  it, only where the printed word before it is `after`, or anywhere if `after` is left
  out. The `build` you pass is the name of the recogniser build your app ships, the same
  name the table was published under; a table published for another build throws
  `RecognizerQuirks.WrongBuild`.

  Both throw for a missing field, a value of the wrong type, or a word's `line` outside
  `Int`, and skip a field they do not know, so that a field added to the documents later
  does not break an app already installed. When a key repeats within one JSON object,
  one of its values is kept; which one is not promised and may differ from the Swift
  library. An alignment whose word times cannot describe one recording read in order (a
  negative start, an end before its start, or a start before the previous word's)
  throws `NarrationAlignment.TimingError`, naming the word and its line. Decoding
  `NarrationAlignment` or `NarrationAlignment.Word` with your own `Json` instance applies
  these same rules whatever its settings, such as `ignoreUnknownKeys`.

  Both documents are read as UTF-8, with or without a byte order mark at the start;
  other text throws `NotUTF8`. A second byte order mark, a lone surrogate escaped in a
  string, and a control character written raw inside a string throw
  `SerializationException`, as JSON forbids them.
- Nothing defaults to English or to Latin script, so the same code serves texts in other
  languages. `SpokenLineTracker` takes `quirks`, `elisions` and `tokenizer` with no
  default: pass the `RecognizerQuirks` read from your recogniser's hearing table, or
  `RecognizerQuirks.none` if you have none. `SpokenLineTracker.wordsPerLine`,
  `NarrationAlignment.timings` and `NarrationTimeline.estimate` take a tokenizer, and
  `NarrationTimeline.estimate` and `TranscriptAligner.timings` a weighting, the
  language's rule for how long each word takes to say, such as readalign-kotlin's
  `EnglishSyllableWeighting()`.

  These come from your text's own data, which this library does not supply.
  `WordTokenizer(interiorMarks = "'’-")` keeps inside a word the marks its script keeps
  there, given as a `String` of those characters or as a `Set<Int>` of their code
  points. `Elisions(fullForms = mapOf("tatter’d" to listOf("tattered")))` lists each
  elided spelling your text prints, a word with a letter left out, with the full forms a
  recogniser writes for it; a full form not listed does not count as saying it.
  `SpokenLineTracker`, `SpokenWords.check` and `SpokenLineTracker.isFaithful` take it.
- Words are split into the user-perceived characters the runtime's
  `java.text.BreakIterator` finds, and a character's being a letter follows the
  runtime's Unicode data, the JDK's on the JVM and the system's on Android. For a
  character Unicode has changed, that can differ from the Swift library on the same text.
