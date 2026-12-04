# Change Log
This file contains all the notable changes done to the Ballerina XML Data package through the releases.

## [Unreleased]

### Changed
- [[#9506] Return an error when an attribute value does not convert to its `@xmldata:Attribute` field type, instead of leaving the field out or setting it to a filler value](https://github.com/ballerina-platform/ballerina-library/issues/9506)

### Fixed
- [[#9827] Fix `parseAsType` accepting an out-of-range `byte` value whose low 32 bits are in range, and support `byte` fields in `parseString`](https://github.com/ballerina-platform/ballerina-library/issues/9827)
- [[#9510] Support `int:` subtype fields, with range checks, for elements and attributes](https://github.com/ballerina-platform/ballerina-library/issues/9510)
- [[#9507] Bind the text of an element to an `xml:Text` field instead of the element itself](https://github.com/ballerina-platform/ballerina-library/issues/9507)
- [[#9508] Fix `parseAsType` storing a renamed `json` or `anydata` field under the element name](https://github.com/ballerina-platform/ballerina-library/issues/9508)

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
