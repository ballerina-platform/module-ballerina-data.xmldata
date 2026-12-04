# Change Log
This file contains all the notable changes done to the Ballerina XML Data package through the releases.

## [Unreleased]

### Fixed
- [[#7477] Fix the namespace mismatch error when an `@Namespace` annotation uses a different prefix from the XML for the same URI](https://github.com/ballerina-platform/ballerina-library/issues/7477)
- [[#7547] Fix the namespace mismatch error for SOAP envelopes whose prefix differs from the record's `@Namespace` prefix](https://github.com/ballerina-platform/ballerina-library/issues/7547)

### Changed
- With `useSemanticEquality` (the default), an `@Namespace` annotation now matches any prefix bound to its URI. Records that are told apart only by prefix for the same URI need `useSemanticEquality: false`.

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
