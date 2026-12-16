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
- Fix `parseString` failing with "xml root element is missing" for a document with a DOCTYPE declaration
- Fix `parseStream` treating a `0xFF` byte as the end of the input
- Fix `parseStream` failing on a source stream that yields many empty byte arrays
- [[#9426] Fix the `NullPointerException` when constraint validation fails in a program that does not import `ballerina/constraint`, and the conversion of a field that is a union of a record and a singleton or enum](https://github.com/ballerina-platform/ballerina-library/issues/9426)
- [[#9511] Fix `parseAsType` overwriting an earlier value of an array-or-scalar union field](https://github.com/ballerina-platform/ballerina-library/issues/9511)
- [[#9509] Fix `parseAsType` discarding earlier elements of a union-of-arrays field when a later element fits another member](https://github.com/ballerina-platform/ballerina-library/issues/9509)
- [[#9929] Fix `parseString` and `parseAsType` disagreeing on a zero-length array union member](https://github.com/ballerina-platform/ballerina-library/issues/9929)
- [[#9504] Fix `parseString` dropping text split by comments, processing instructions or CDATA sections](https://github.com/ballerina-platform/ballerina-library/issues/9504)
- [[#9910] Fix `parseString` leaving an `xml` field as `()` or failing when its element has content](https://github.com/ballerina-platform/ballerina-library/issues/9910)
- [[#9826] Fix `parseString` and `parseAsType` leaving a required field as `()` when its element is empty and its type cannot hold `()`](https://github.com/ballerina-platform/ballerina-library/issues/9826)
- [[#10002] Fix `parseAsType` returning escaped text for string fields](https://github.com/ballerina-platform/ballerina-library/issues/10002)
- [[#7389] Fix `toXml` dropping the namespace of an array field](https://github.com/ballerina-platform/ballerina-library/issues/7389)
- [[#6689] Fix `toXml` dropping the namespaces of record members of a union-typed array field](https://github.com/ballerina-platform/ballerina-library/issues/6689)
- Fix concurrent `toXml` calls with different `textFieldName` values writing each other's text field name
- [[#8457] Mark the package as GraalVM compatible](https://github.com/ballerina-platform/ballerina-library/issues/8457)
- [[#7781] Fix the compiler plugin missing `parseString`, `parseBytes`, `parseStream`, `parseAsType` and `transform` calls outside a top-level variable declaration](https://github.com/ballerina-platform/ballerina-library/issues/7781)
- [[#7781] Fix the compiler plugin reporting `invalid type: expected a record type` for parse targets that the type checker accepts, such as a union with a `map` member or a nested union alias, and validate the records of a `map` member](https://github.com/ballerina-platform/ballerina-library/issues/7781)
- [[#10003] Fix `parseAsType` failing for an `int` or `int[]` field whose element text contains a CDATA section](https://github.com/ballerina-platform/ballerina-library/issues/10003)
- [[#10030] Fix `parseAsType` matching record fields against elements nested in undeclared elements](https://github.com/ballerina-platform/ballerina-library/issues/10030)
- [[#10031] Fix `parseString` and `parseAsType` moving a child element of a simple-typed field to the enclosing record](https://github.com/ballerina-platform/ballerina-library/issues/10031)
- [[#10088] Fix `parseString` and `parseAsType` failing on an open or closed array of a scalar-or-record union, such as `(int|R)[]` or `(int|R)[2]`, when an element has child elements. A nilable closed array such as `(int|R)[2]?` still differs between the two APIs](https://github.com/ballerina-platform/ballerina-library/issues/10088)

### Changed
- [[#9506] Return an error naming the attribute when the value of a required `@xmldata:Attribute` field does not convert to its type, instead of setting the field to a filler value. As before, a value that does not convert leaves an optional attribute field out, keeps a default value, and gives `()` for a nilable attribute field](https://github.com/ballerina-platform/ballerina-library/issues/9506)
- With `useSemanticEquality` (the default), an `@Namespace` annotation now matches any prefix bound to its URI. In `parseAsType`, and in `parseString` for targets it converts through an XML tree such as unions, the value is first converted with prefixes matched, as before, so a value that parsed before keeps the same result, and a union member that accepts any element, such as `map<anydata>`, is still chosen over a member whose prefix differs. Only if that conversion fails on a prefix is it repeated with URIs alone, and then each union takes its first member that converts with URIs alone.
- [[#9909] Reject malformed UTF-8 in `parseBytes` and `parseStream` instead of replacing it with U+FFFD; input must be UTF-8 and a declared `encoding` is not used](https://github.com/ballerina-platform/ballerina-library/issues/9909)
- [[#9742] Reject the noncharacters U+FFFE and U+FFFF, which XML 1.0 excludes](https://github.com/ballerina-platform/ballerina-library/issues/9742)
- [[#9775] Limit the characters that entity references and attribute defaults add to a document to 10 million or ten times the input, whichever is larger](https://github.com/ballerina-platform/ballerina-library/issues/9775)
- [[#9643] Apply the element-depth limit of 1000 to `parseAsType`, as `parseString` does](https://github.com/ballerina-platform/ballerina-library/issues/9643)
- [[#9695] Return the source stream's error from `parseStream` instead of treating it as the end of the input](https://github.com/ballerina-platform/ballerina-library/issues/9695)
- Return an error for an entity reference that is not replaced, such as an external entity, instead of dropping it
- In `parseAsType`, and in `parseString` for union targets, a union member that fails for a declared field no longer discards the array read for earlier elements of that field, so repeated elements that the record member rejects now fill a following array member instead of failing. A failed member's write to that array is undone; an earlier value that is not an array, such as a record, is still cleared. An element with child elements does not go to a member of a union-typed field that cannot hold them when another member can. This does not yet apply to the element type of an array field, such as `(string|R)[]` (ballerina-platform/ballerina-library#10088). A union-typed rest field still clears its value when a later member fails
- The compiler plugin id is now `data.xmldata-compiler-plugin`. It was `constraint-compiler-plugin`, the same id as the plugin of `ballerina/constraint`, which this package now depends on
- All elements of a union-typed field now take the first member, in declared order, that holds every one of them, in both `parseString` and `parseAsType`; if none does, the conversion fails. A member that would drop elements, such as `int[0]` or a closed array shorter than the element count, is used only when no other member fits and data projection is allowed. `parseString` now reads a single element for `int[]|string` as `[100]`, not `"100"`, as `parseAsType` already did. To see every element of such a field, `parseString` and `parseStream` now read a record with a field whose type is a union of an array and another member other than `()`, or a union with a tuple member or a closed-array member other than `T[N]?`, into an XML tree before converting it, as they already did for unions with record members. A closed array member that ends with an empty slot its member type does not allow gives way to the next member that holds the elements read, so `T[2]|T` takes `T` for a single element, also in a field of an `@Sequence` or `@Choice` group
- [[#10002] `parseAsType` now returns unescaped text, so `a&lt;b` becomes `a<b` and a CDATA section keeps `<b>` instead of `&lt;b&gt;`](https://github.com/ballerina-platform/ballerina-library/issues/10002)
- [[#9504] `parseString` now drops blank text runs between markup, so `<a>a<!--c--> </a>` gives `"a"` instead of `"a "`](https://github.com/ballerina-platform/ballerina-library/issues/9504)
- [[#9826] An empty element such as `<a/>` for an `int|string` or `""|"A"` field now fails; before, the field was set to `()`, which its type does not allow](https://github.com/ballerina-platform/ballerina-library/issues/9826)
- `toXml` now applies the annotations of the member record type to each record in a union-typed array field, as it already did for a record-typed array field: `@Name` and `@Namespace` on the type, and `@Name`, `@Namespace` and `@Attribute` on its fields
- `toXml` now names each member of a record array field with `@Namespace` after the field, as it already did for a single record field, instead of the record type's `@Name`, and no longer adds the record type's namespace declarations to it
- The compiler plugin now validates `parseString`, `parseBytes`, `parseStream`, `parseAsType` and `transform` calls in every context, such as call arguments, return statements, nested blocks and default values. Code that built with 1.7.x now fails to build if the expected type of such a call has invalid `@xmldata` annotations, such as duplicate element names, or is a `transform` target that XPath results cannot be projected to
- In `parseAsType`, and in `parseString` for union targets, a union member that fails for a declared field no longer discards the array read for earlier elements of that field, so repeated elements that the record member rejects now fill a following array member instead of failing. A failed member's write to that array is undone; an earlier value that is not an array, such as a record, is still cleared. An element with child elements does not go to a member of a union-typed field that cannot hold them when another member can. A union-typed rest field still clears its value when a later member fails
- [[#10031] A simple-typed field now gets only its element's own text, so `<a>t<x/>u</a>` gives `"tu"` for a `string` field; a child element is an error when `allowDataProjection` is `false`](https://github.com/ballerina-platform/ballerina-library/issues/10031)
- [[#10031] Text split by a comment or child element now goes into the string member of a union, so `<a>1<!--c-->2</a>` gives `"12"` for an `int|string` field in both APIs](https://github.com/ballerina-platform/ballerina-library/issues/10031)
- [[#10031] When an element has child elements, `parseAsType`, and `parseString` for union targets, try the union members that can hold them, such as records, before simple members, also for the member type of an array or rest field. A simple member is tried only if the element has text, so a `string|R` field gets `R` instead of the projected text, and an `(int|R)[]` element with only child elements that `R` rejects is an error](https://github.com/ballerina-platform/ballerina-library/issues/10031)
- [[#9826] `parseString` now fails for a required `int`, `float`, `decimal` or `boolean` field without a default value whose element has no text, as `parseAsType` does; before, it kept the filler value `0`. A field with a default value keeps it, an optional field is left out and a nilable field is `()`, as before](https://github.com/ballerina-platform/ballerina-library/issues/9826)
- [[#10003] Indentation around a CDATA section, that is blank text with a line break at the start or end of the element's text, is dropped in `parseString`, as in `parseAsType`, so `<a>\n  <![CDATA[5]]>\n</a>` gives `5`. Other blank text is kept, so `<a> <![CDATA[5]]> </a>` gives `" 5 "` for a `string` field. A CDATA section with only line breaks at the start or end is dropped too, as `parseAsType` cannot tell it apart from indentation](https://github.com/ballerina-platform/ballerina-library/issues/10003)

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
