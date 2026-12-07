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
- [[#7389] Fix `toXml` dropping the namespace of an array field](https://github.com/ballerina-platform/ballerina-library/issues/7389)
- [[#6689] Fix `toXml` dropping the namespaces of record members of a union-typed array field](https://github.com/ballerina-platform/ballerina-library/issues/6689)
- [[#7390] Fix `toXml` ignoring the field annotations of an anonymous record and of the record types in it](https://github.com/ballerina-platform/ballerina-library/issues/7390)
- Fix concurrent `toXml` calls with different `textFieldName` values writing each other's text field name

### Changed
- [[#9506] Return an error naming the attribute when the value of a required `@xmldata:Attribute` field does not convert to its type, instead of setting the field to a filler value. As before, a value that does not convert leaves an optional attribute field out, keeps a default value, and gives `()` for a nilable attribute field](https://github.com/ballerina-platform/ballerina-library/issues/9506)
- With `useSemanticEquality` (the default), an `@Namespace` annotation now matches any prefix bound to its URI. In `parseAsType`, and in `parseString` for targets it converts through an XML tree such as unions, the value is first converted with prefixes matched, as before, so a value that parsed before keeps the same result, and a union member that accepts any element, such as `map<anydata>`, is still chosen over a member whose prefix differs. Only if that conversion fails on a prefix is it repeated with URIs alone, and then each union takes its first member that converts with URIs alone.
- `toXml` now applies the annotations of the member record type to each record in a union-typed array field, as it already did for a record-typed array field: `@Name` and `@Namespace` on the type, and `@Name`, `@Namespace` and `@Attribute` on its fields
- `toXml` now names each member of a record array field with `@Namespace` after the field, as it already did for a single record field, instead of the record type's `@Name`, and no longer adds the record type's namespace declarations to it
- `toXml` now applies `@Name`, `@Namespace` and `@Attribute` to the fields of an anonymous record, as for a named record. The root element is still named as before: a single member becomes the root, otherwise `root`. Attribute fields of the anonymous record go on that root element, so `record {| @Attribute string id; string q; |}` gives `<root id="1"><q>Q</q></root>` instead of `<root><id>1</id><q>Q</q></root>`. Nil fields of an anonymous record are dropped, as for a named record, instead of written as empty elements
- `toXml` now writes a record whose only field is an `@Attribute` field as an empty element with that attribute, such as `<R id="1"/>`, instead of failing with `Invalid xml provided`, and no longer drops the attribute name's first character when `attributePrefix` is set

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
