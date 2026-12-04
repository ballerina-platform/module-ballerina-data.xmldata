# Change Log
This file contains all the notable changes done to the Ballerina XML Data package through the releases.

## [Unreleased]

### Fixed
- [[#9426] Fix the `NullPointerException` when constraint validation fails in a program that does not import `ballerina/constraint`, and the conversion of a field that is a union of a record and a singleton or enum](https://github.com/ballerina-platform/ballerina-library/issues/9426)
- [[#9511] Fix `parseAsType` overwriting an earlier value of an array-or-scalar union field](https://github.com/ballerina-platform/ballerina-library/issues/9511)
- [[#9509] Fix `parseAsType` discarding earlier elements of a union-of-arrays field when a later element fits another member](https://github.com/ballerina-platform/ballerina-library/issues/9509)
- [[#9929] Fix `parseString` and `parseAsType` disagreeing on a zero-length array union member](https://github.com/ballerina-platform/ballerina-library/issues/9929)

### Changed
- All elements of a union-typed field now take the first member, in declared order, that holds every one of them, in both `parseString` and `parseAsType`; if none does, the conversion fails. A member that would drop elements, such as `int[0]` or a closed array shorter than the element count, is used only when no other member fits and data projection is allowed. `parseString` now reads a single element for `int[]|string` as `[100]`, not `"100"`, as `parseAsType` already did. To see every element of such a field, `parseString` and `parseStream` now read a record with a field whose type is a union of an array and another member, or a union with a closed-array or tuple member, into an XML tree before converting it, as they already did for unions with record members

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
