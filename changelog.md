# Change Log
This file contains all the notable changes done to the Ballerina XML Data package through the releases.

## [Unreleased]

### Fixed
- [[#9503] Fix `parseString` ending a record early when a child element has the same name as the record's element](https://github.com/ballerina-platform/ballerina-library/issues/9503)
- [[#7310] Fix `parseString` failing when a nested record has fields with the same names as the outer record](https://github.com/ballerina-platform/ballerina-library/issues/7310)
- [[#7303] Fix the `ClassCastException` in `parseString` for array fields in a nested record](https://github.com/ballerina-platform/ballerina-library/issues/7303)
- [[#7305] Fix `parseString` dropping repeated children of a rest element when they share names with fields of the enclosing record](https://github.com/ballerina-platform/ballerina-library/issues/7305)
- [[#9505] Fix `parseString` binding the children of an unmapped element to the enclosing record when data projection is allowed](https://github.com/ballerina-platform/ballerina-library/issues/9505)
- [[#9928] Fix the error in `parseString` for a rest element that follows a record-typed field](https://github.com/ballerina-platform/ballerina-library/issues/9928)
- [[#9635] Fix `parseString` failing with `'null'` for a recursive record type](https://github.com/ballerina-platform/ballerina-library/issues/9635)
- [[#9504] Fix `parseString` dropping text split by comments, processing instructions or CDATA sections](https://github.com/ballerina-platform/ballerina-library/issues/9504)
- [[#9910] Fix `parseString` leaving an `xml` field as `()` or failing when its element has content](https://github.com/ballerina-platform/ballerina-library/issues/9910)
- [[#9826] Fix `parseString` and `parseAsType` leaving a required field as `()` when its element is empty and its type cannot hold `()`](https://github.com/ballerina-platform/ballerina-library/issues/9826)
- [[#10002] Fix `parseAsType` returning escaped text for string fields](https://github.com/ballerina-platform/ballerina-library/issues/10002)

## [1.7.1] - 2026-10-16
### Changed

- [[#9301] Regroup standard library packages under new Area categories](https://github.com/ballerina-platform/ballerina-library/issues/9301)

## [1.7.0] - 2026-10-08

### Added
- [[#9274] Add package icon for the stdlib packages missing a logo in the Integration Store](https://github.com/ballerina-platform/ballerina-library/issues/9274)

### Changed
- [[#9132] Updated Keywords and Reformat README for Connector Store Discoverability](https://github.com/ballerina-platform/ballerina-library/issues/9132)
- Update the Java platform to 25
- Upgrade Gradle to 9.5.1 and the Ballerina Gradle plugin to 4.0.0
