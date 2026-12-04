# Change Log
This file contains all the notable changes done to the Ballerina XML Data package through the releases.

## [Unreleased]

### Changed
- [[#10007] Read `parseBytes` and `parseStream` input in the encoding given by its byte order mark or XML declaration, such as UTF-16 or ISO-8859-1, instead of always as UTF-8. A document that declares a single-byte encoding but holds UTF-8 bytes is now read in the declared encoding, and an encoding name that is not supported returns an error](https://github.com/ballerina-platform/ballerina-library/issues/10007)
- [[#9909] Reject malformed UTF-8 in `parseBytes` and `parseStream` instead of replacing it with U+FFFD](https://github.com/ballerina-platform/ballerina-library/issues/9909)
- [[#9742] Reject the noncharacters U+FFFE and U+FFFF, which XML 1.0 excludes](https://github.com/ballerina-platform/ballerina-library/issues/9742)
- [[#9775] Limit the characters that entity references and attribute defaults add to a document to 10 million or ten times the input, whichever is larger](https://github.com/ballerina-platform/ballerina-library/issues/9775)
- [[#9643] Apply the element-depth limit of 1000 to `parseAsType`, as `parseString` does](https://github.com/ballerina-platform/ballerina-library/issues/9643)
- [[#9695] Return the source stream's error from `parseStream` instead of treating it as the end of the input](https://github.com/ballerina-platform/ballerina-library/issues/9695)
- Return an error for an entity reference that is not replaced, such as an external entity, instead of dropping it

### Fixed
- Fix `parseString` failing with "xml root element is missing" for a document with a DOCTYPE declaration
- Fix `parseStream` treating a `0xFF` byte as the end of the input
- Fix `parseStream` failing on a source stream that yields many empty byte arrays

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
