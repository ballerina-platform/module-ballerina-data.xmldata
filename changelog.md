# Change Log
This file contains all the notable changes done to the Ballerina XML Data package through the releases.

## [Unreleased]

### Fixed
- [[#9431] Fix the `NullPointerException` in `parseAsType` when a fixed-length array field is absent](https://github.com/ballerina-platform/ballerina-library/issues/9431)
- [[#9977] Fix the `NullPointerException` in `parseAsType` for an array field with a default value](https://github.com/ballerina-platform/ballerina-library/issues/9977)
- [[#9828] Return an error when a fixed-length array field has fewer elements than its length and its member type has no filler value](https://github.com/ballerina-platform/ballerina-library/issues/9828)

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
