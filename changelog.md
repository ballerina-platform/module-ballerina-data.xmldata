# Change Log
This file contains all the notable changes done to the Ballerina XML Data package through the releases.

## [Unreleased]

### Fixed
- [[#9825] Return an `xmldata:Error` instead of panicking on malformed XML when the target has a union type](https://github.com/ballerina-platform/ballerina-library/issues/9825)
- [[#9643] Return an `xmldata:Error` instead of panicking on the element-depth limit when the target has a union type](https://github.com/ballerina-platform/ballerina-library/issues/9643)
- [[#9923] Fix the panic in `parseString` for a fixed-length array rest field with a simple member type](https://github.com/ballerina-platform/ballerina-library/issues/9923)
- [[#9503] Fix `parseString` ending a record early when a child element has the same name as the record's element](https://github.com/ballerina-platform/ballerina-library/issues/9503)
- [[#7310] Fix `parseString` failing when a nested record has fields with the same names as the outer record](https://github.com/ballerina-platform/ballerina-library/issues/7310)
- [[#7303] Fix the `ClassCastException` in `parseString` for array fields in a nested record](https://github.com/ballerina-platform/ballerina-library/issues/7303)
- [[#7305] Fix `parseString` dropping repeated children of a rest element when they share names with fields of the enclosing record](https://github.com/ballerina-platform/ballerina-library/issues/7305)
- [[#9505] Fix `parseString` binding the children of an unmapped element to the enclosing record when data projection is allowed](https://github.com/ballerina-platform/ballerina-library/issues/9505)
- [[#9928] Fix the error in `parseString` for a rest element that follows a record-typed field](https://github.com/ballerina-platform/ballerina-library/issues/9928)
- [[#9635] Fix `parseString` failing with `'null'` for a recursive record type](https://github.com/ballerina-platform/ballerina-library/issues/9635)
- [[#7896] Fix `parseAsType` and `parseString` for rest types that include nil](https://github.com/ballerina-platform/ballerina-library/issues/7896)
- [[#7897] Fix `parseAsType` for a record rest type declared with a type reference](https://github.com/ballerina-platform/ballerina-library/issues/7897)
- [[#6929] Fix `parseString` dropping the root element's text when the record has a rest type](https://github.com/ballerina-platform/ballerina-library/issues/6929)
- [[#6907] Reject a repeated element for a non-array record rest type, project elements with child elements out of simple rest types, keep the text of an element with attributes in a simple rest type, and reject an empty element for a non-nilable, non-array simple rest type](https://github.com/ballerina-platform/ballerina-library/issues/6907)
- [[#9431] Fix the `NullPointerException` in `parseAsType` when a fixed-length array field is absent](https://github.com/ballerina-platform/ballerina-library/issues/9431)
- [[#9977] Fix the `NullPointerException` in `parseAsType` for an array field with a default value](https://github.com/ballerina-platform/ballerina-library/issues/9977)
- [[#9828] Return an error when a fixed-length array field has fewer elements than its length and its member type has no filler value](https://github.com/ballerina-platform/ballerina-library/issues/9828)
- [[#9827] Fix `parseAsType` accepting an out-of-range `byte` value whose low 32 bits are in range, and support `byte` fields in `parseString`](https://github.com/ballerina-platform/ballerina-library/issues/9827)
- [[#9510] Support `int:` subtype fields, with range checks, for elements and attributes](https://github.com/ballerina-platform/ballerina-library/issues/9510)
- [[#9507] Bind the text of an element to an `xml:Text` field instead of the element itself](https://github.com/ballerina-platform/ballerina-library/issues/9507)
- [[#9508] Fix `parseAsType` storing a renamed `json` or `anydata` field under the element name](https://github.com/ballerina-platform/ballerina-library/issues/9508)
- [[#7477] Fix the namespace mismatch error when an `@Namespace` annotation uses a different prefix from the XML for the same URI](https://github.com/ballerina-platform/ballerina-library/issues/7477)
- [[#7547] Fix the namespace mismatch error for SOAP envelopes whose prefix differs from the record's `@Namespace` prefix](https://github.com/ballerina-platform/ballerina-library/issues/7547)
- [[#8457] Mark the package as GraalVM compatible](https://github.com/ballerina-platform/ballerina-library/issues/8457)
- [[#7781] Fix the compiler plugin missing `parseString`, `parseBytes`, `parseStream`, `parseAsType` and `transform` calls outside a top-level variable declaration](https://github.com/ballerina-platform/ballerina-library/issues/7781)
- [[#7781] Fix the compiler plugin reporting `invalid type: expected a record type` for parse targets that the type checker accepts, such as a union with a `map` member or a nested union alias, and validate the records of a `map` member](https://github.com/ballerina-platform/ballerina-library/issues/7781)

### Changed
- [[#9506] Return an error naming the attribute when the value of a required `@xmldata:Attribute` field does not convert to its type, instead of setting the field to a filler value. As before, a value that does not convert leaves an optional attribute field out, keeps a default value, and gives `()` for a nilable attribute field](https://github.com/ballerina-platform/ballerina-library/issues/9506)
- With `useSemanticEquality` (the default), an `@Namespace` annotation now matches any prefix bound to its URI. In `parseAsType`, and in `parseString` for targets it converts through an XML tree such as unions, the value is first converted with prefixes matched, as before, so a value that parsed before keeps the same result, and a union member that accepts any element, such as `map<anydata>`, is still chosen over a member whose prefix differs. Only if that conversion fails on a prefix is it repeated with URIs alone, and then each union takes its first member that converts with URIs alone.
- The compiler plugin now validates `parseString`, `parseBytes`, `parseStream`, `parseAsType` and `transform` calls in every context, such as call arguments, return statements, nested blocks and default values. Code that built with 1.7.x now fails to build if the expected type of such a call has invalid `@xmldata` annotations, such as duplicate element names, or is a `transform` target that XPath results cannot be projected to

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
