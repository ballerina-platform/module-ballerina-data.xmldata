# Change Log
This file contains all the notable changes done to the Ballerina XML Data package through the releases.

## [Unreleased]

### Fixed
- [[#9426] Fix the `NullPointerException` when constraint validation fails in a program that does not import `ballerina/constraint`, and the conversion of a field that is a union of a record and a singleton or enum](https://github.com/ballerina-platform/ballerina-library/issues/9426)

### Changed
- A union member that fails no longer discards the values read for earlier elements of a field, so repeated elements that the record member rejects now fill a following array member instead of failing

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
