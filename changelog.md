# Change Log
This file contains all the notable changes done to the Ballerina XML Data package through the releases.

## [Unreleased]

### Fixed
- [[#7389] Fix `toXml` dropping the namespace of an array field](https://github.com/ballerina-platform/ballerina-library/issues/7389)
- [[#6689] Fix `toXml` dropping the namespaces of record members of a union-typed array field](https://github.com/ballerina-platform/ballerina-library/issues/6689)
- Fix concurrent `toXml` calls with different `textFieldName` values writing each other's text field name

### Changed
- `toXml` now applies the annotations of the member record type to each record in a union-typed array field, as it already did for a record-typed array field: `@Name` and `@Namespace` on the type, and `@Name`, `@Namespace` and `@Attribute` on its fields
- `toXml` now names each member of a record array field with `@Namespace` after the field, as it already did for a single record field, instead of the record type's `@Name`, and no longer adds the record type's namespace declarations to it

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
