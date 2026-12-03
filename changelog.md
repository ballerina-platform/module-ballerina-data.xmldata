# Change Log
This file contains all the notable changes done to the Ballerina XML Data package through the releases.

## [Unreleased]

### Fixed
- [[#9825] Return an `xmldata:Error` instead of panicking on malformed XML when the target has a union type](https://github.com/ballerina-platform/ballerina-library/issues/9825)
- [[#9643] Return an `xmldata:Error` instead of panicking on the element-depth limit when the target has a union type](https://github.com/ballerina-platform/ballerina-library/issues/9643)
- [[#9923] Fix the panic in `parseString` for a fixed-length array rest field with a simple member type](https://github.com/ballerina-platform/ballerina-library/issues/9923)
- [[#9635] Fix `parseString` failing with `'null'` for a recursive record type](https://github.com/ballerina-platform/ballerina-library/issues/9635)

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
