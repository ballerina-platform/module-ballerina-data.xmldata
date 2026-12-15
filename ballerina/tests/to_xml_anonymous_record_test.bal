// Copyright (c) 2026, WSO2 LLC. (https://www.wso2.com).
//
// WSO2 LLC. licenses this file to you under the Apache License,
// Version 2.0 (the "License"); you may not use this file except
// in compliance with the License.
// You may obtain a copy of the License at
//
//    http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing,
// software distributed under the License is distributed on an
// "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
// KIND, either express or implied. See the License for the
// specific language governing permissions and limitations
// under the License.

import ballerina/test;

type AnonNamespacedInner record {
    @Namespace {uri: "http://example3.com/", prefix: "c"}
    string c;
    @Namespace {uri: "http://example1.com/", prefix: "a"}
    string a;
};

@test:Config {groups: ["toXmlAnonymous"]}
function testAnonymousRecordKeepsFieldNamespaces() returns error? {
    record {
        record {
            @Namespace {uri: "http://example3.com/", prefix: "c"}
            string c;
            @Namespace {uri: "http://example1.com/", prefix: "a"}
            string a;
        } name;
    } anon = {name: {c: "C", a: "A"}};
    xml expected = xml `<name><c:c xmlns:c="http://example3.com/">C</c:c><a:a xmlns:a="http://example1.com/">A</a:a></name>`;
    test:assertEquals(check toXml(anon), expected);

    record {| AnonNamespacedInner name; |} withNamedField = {name: {c: "C", a: "A"}};
    test:assertEquals(check toXml(withNamedField), expected);
}

@test:Config {groups: ["toXmlAnonymous"]}
function testAnonymousRecordWithSeveralFieldsUsesRoot() returns error? {
    record {|
        @Namespace {uri: "http://x/", prefix: "x"}
        string p;
        string q;
    |} anon = {p: "P", q: "Q"};
    test:assertEquals(check toXml(anon), xml `<root><x:p xmlns:x="http://x/">P</x:p><q>Q</q></root>`);
}

@test:Config {groups: ["toXmlAnonymous"]}
function testAnonymousRecordFieldName() returns error? {
    record {|
        @Name {value: "pp"}
        string p;
    |} anon = {p: "P"};
    test:assertEquals(check toXml(anon), xml `<pp>P</pp>`);
}

@test:Config {groups: ["toXmlAnonymous"]}
function testAnonymousRecordAttributesGoOnTheRoot() returns error? {
    record {|
        @Attribute
        string id;
        string q;
    |} withElement = {id: "1", q: "Q"};
    test:assertEquals(check toXml(withElement), xml `<root id="1"><q>Q</q></root>`);

    record {|
        @Attribute
        string id;
    |} attributeOnly = {id: "1"};
    test:assertEquals(check toXml(attributeOnly), xml `<root id="1"/>`);

    record {|
        record {|
            @Attribute
            string id;
            string v;
        |} item;
    |} nested = {item: {id: "1", v: "V"}};
    test:assertEquals(check toXml(nested), xml `<item id="1"><v>V</v></item>`);
}

@test:Config {groups: ["toXmlAnonymous"]}
function testAnonymousRecordWithArrayOfNamespacedRecords() returns error? {
    record {|
        AnonNamespacedInner[] item;
    |} anon = {item: [{c: "C1", a: "A1"}, {c: "C2", a: "A2"}]};
    test:assertEquals(check toXml(anon), xml `<root><item><c:c xmlns:c="http://example3.com/">C1</c:c><a:a xmlns:a="http://example1.com/">A1</a:a></item><item><c:c xmlns:c="http://example3.com/">C2</c:c><a:a xmlns:a="http://example1.com/">A2</a:a></item></root>`);
}

type AnonNamedAttributeOnly record {|
    @Attribute
    string id;
|};

@test:Config {groups: ["toXmlAnonymous"]}
function testAttributeOnlyNamedRecord() returns error? {
    AnonNamedAttributeOnly value = {id: "1"};
    test:assertEquals(check toXml(value), xml `<AnonNamedAttributeOnly id="1"/>`);
}

type AnonNamedNilable record {|
    string? n;
    string q;
|};

type AnonNamedLoneNilable record {|
    string? n;
|};

type AnonNamedNilableAttribute record {|
    @Attribute
    string? id;
    string q;
|};

@test:Config {groups: ["toXmlAnonymous"]}
function testAnonymousRecordRootDoesNotDependOnNilFields() returns error? {
    record {| string? n; string q; |} nil = {n: (), q: "Q"};
    test:assertEquals(check toXml(nil), xml `<root><q>Q</q></root>`);
    record {| string? n; string q; |} notNil = {n: "N", q: "Q"};
    test:assertEquals(check toXml(notNil), xml `<root><n>N</n><q>Q</q></root>`);
    record {| string? n; |} loneNil = {n: ()};
    test:assertEquals(check toXml(loneNil), xml `<n/>`);
    record {| @Name {value: "m"} string? n; |} renamedLoneNil = {n: ()};
    test:assertEquals(check toXml(renamedLoneNil), xml `<n/>`);
    record {| @Attribute string? id; string q; |} nilAttribute = {id: (), q: "Q"};
    test:assertEquals(check toXml(nilAttribute), xml `<root><q>Q</q></root>`);
    record {| @Attribute string? id; string q; |} attribute = {id: "1", q: "Q"};
    test:assertEquals(check toXml(attribute), xml `<root id="1"><q>Q</q></root>`);
    record {| @Attribute string? id; |} loneNilAttribute = {id: ()};
    test:assertEquals(check toXml(loneNilAttribute), xml `<root/>`);
    record {| @Attribute string id?; string? n; |} loneNilWithAttributeField = {n: ()};
    test:assertEquals(check toXml(loneNilWithAttributeField), xml `<root/>`);
    record {| string? n?; string q; |} absentOptional = {q: "Q"};
    test:assertEquals(check toXml(absentOptional), xml `<q>Q</q>`);
    record {| record {| string? n; string q; |} inner; |} nestedNil = {inner: {n: (), q: "Q"}};
    test:assertEquals(check toXml(nestedNil), xml `<inner><q>Q</q></inner>`);
}

type AnonNamedWithNilableRenamedRecord record {|
    AnonRenamedFirst? r;
    string z;
|};

@test:Config {groups: ["toXmlAnonymous"]}
function testLoneNilFieldIsAnEmptyElementNamedAfterTheField() returns error? {
    record {| @Namespace {uri: "http://x", prefix: "p"} string? n; |} namespaced = {n: ()};
    test:assertEquals(check toXml(namespaced), xml `<n/>`);
    record {| xml? x; |} xmlField = {x: ()};
    test:assertEquals(check toXml(xmlField), xml `<x/>`);
    record {| string? \#content; |} text = {\#content: ()};
    test:assertEquals(check toXml(text), xml ``);
}

@Name {value: "Limited"}
type AnonRenamedWithElementLimit record {|
    @Element {maxOccurs: 1}
    string[] v;
|};

type AnonRenamedUnion AnonRenamedFirst|AnonRenamedSecond;

@Name {value: "Limited"}
type AnonRenamedWithoutElementLimit record {|
    string[] v;
|};

@test:Config {groups: ["toXmlAnonymous"]}
function testNilableFieldOfARenamedRecordType() returns error? {
    record {| AnonRenamedFirst? r; |} anon = {r: {a: "x"}};
    test:assertEquals(check toXml(anon), xml `<First><a>x</a></First>`);
    AnonNamedWithNilableRenamedRecord named = {r: {a: "x"}, z: "Z"};
    test:assertEquals(check toXml(named),
            xml `<AnonNamedWithNilableRenamedRecord><First><a>x</a></First><z>Z</z></AnonNamedWithNilableRenamedRecord>`);
    record {| AnonRenamedUnion? r; string z; |} nestedUnion = {r: {a: "x"}, z: "Z"};
    test:assertEquals(check toXml(nestedUnion), xml `<root><First><a>x</a></First><z>Z</z></root>`);
    record {| AnonRenamedWithElementLimit? r; |} limited = {r: {v: ["a", "b"]}};
    xml|Error tooMany = toXml(limited);
    test:assertTrue(tooMany is Error, "Expected the @Element limit of the record type to apply");
    record {| (AnonRenamedWithElementLimit|AnonRenamedWithoutElementLimit)? r; |} sharedName =
            {r: <AnonRenamedWithoutElementLimit>{v: ["a", "b"]}};
    test:assertEquals(check toXml(sharedName), xml `<Limited><v>a</v><v>b</v></Limited>`);
    record {| AnonRenamedWithElementLimit? x; AnonRenamedWithoutElementLimit...; |} restEntry =
            {x: (), "Limited": {v: ["a", "b"]}};
    test:assertEquals(check toXml(restEntry), xml `<root><Limited><v>a</v><v>b</v></Limited></root>`);
    record {| AnonRenamedWithElementLimit? x; AnonRenamedWithoutElementLimit y; |} sameNameInTwoFields =
            {x: (), y: {v: ["a", "b"]}};
    test:assertEquals(check toXml(sameNameInTwoFields), xml `<root><Limited><v>a</v><v>b</v></Limited></root>`);
}

@test:Config {groups: ["toXmlAnonymous"]}
function testNamedRecordDropsNilFields() returns error? {
    AnonNamedNilable nil = {n: (), q: "Q"};
    test:assertEquals(check toXml(nil), xml `<AnonNamedNilable><q>Q</q></AnonNamedNilable>`);
    AnonNamedNilable notNil = {n: "N", q: "Q"};
    test:assertEquals(check toXml(notNil), xml `<AnonNamedNilable><n>N</n><q>Q</q></AnonNamedNilable>`);
    AnonNamedLoneNilable loneNil = {n: ()};
    test:assertEquals(check toXml(loneNil), xml ``);
    AnonNamedNilableAttribute nilAttribute = {id: (), q: "Q"};
    test:assertEquals(check toXml(nilAttribute), xml `<AnonNamedNilableAttribute><q>Q</q></AnonNamedNilableAttribute>`);
    AnonNamedNilableAttribute attribute = {id: "1", q: "Q"};
    test:assertEquals(check toXml(attribute), xml `<AnonNamedNilableAttribute id="1"><q>Q</q></AnonNamedNilableAttribute>`);
}

@test:Config {groups: ["toXmlAnonymous"]}
function testAnonymousRecordOfXmlValues() returns error? {
    record {| xml a; |} single = {a: xml `<b/>`};
    test:assertEquals(check toXml(single), xml `<root><a><b/></a></root>`);
    record {| xml[] a; |} array = {a: [xml `<b/>`, xml `<c/>`]};
    test:assertEquals(check toXml(array), xml `<root><a><b/></a><a><c/></a></root>`);
}

@test:Config {groups: ["toXmlAnonymous"]}
function testAnonymousRecordWithTableAndRestFields() returns error? {
    record {| table<map<string>> t; |} tableField = {t: table [{a: "1"}, {a: "2"}]};
    test:assertEquals(check toXml(tableField), xml `<root><t><a>1</a></t><t><a>2</a></t></root>`);
    record {| string q; anydata...; |} rest = {q: "Q", "r": {s: "S"}};
    test:assertEquals(check toXml(rest), xml `<root><q>Q</q><r><s>S</s></r></root>`);
}

@test:Config {groups: ["toXmlAnonymous"]}
function testAnonymousRecordAttributeWithUserAttributePrefix() returns error? {
    record {| @Attribute string id; string q; |} value = {id: "1", q: "Q"};
    test:assertEquals(check toXml(value, {attributePrefix: "@"}), xml `<root id="1"><q>Q</q></root>`);
}

@test:Config {groups: ["toXmlAnonymous"]}
function testAnonymousRecordEdgeValues() returns error? {
    record {| table<map<string>>[] ts; |} tableArray = {ts: [table [{a: "1"}]]};
    map<anydata> sameAsMap = {ts: [table [{a: "1"}]]};
    test:assertEquals(check toXml(tableArray), check toXml(sameAsMap));
    record {| xml:Element[] a; |} elements = {a: [xml `<b/>`, xml `<c/>`]};
    test:assertEquals(check toXml(elements), xml `<root><a><b/></a><a><c/></a></root>`);
    record {| @Attribute string id; xml x; |} attributeAndXml = {id: "1", x: xml `<b/>`};
    test:assertEquals(check toXml(attributeAndXml), xml `<root id="1"><x>&lt;b/&gt;</x></root>`);
    record {} open = {"attribute_x": "v"};
    map<anydata> openAsMap = {"attribute_x": "v"};
    xml|Error openResult = toXml(open);
    xml|Error mapResult = toXml(openAsMap);
    test:assertEquals(openResult is error ? openResult.message() : openResult,
            mapResult is error ? mapResult.message() : mapResult);
    record {| @Attribute string max; |} prefixInName = {max: "1"};
    test:assertEquals(check toXml(prefixInName, {attributePrefix: "a"}), xml `<root max="1"/>`);
}

@Name {value: "First"}
type AnonRenamedFirst record {|
    string a;
|};

@Name {value: "Second"}
type AnonRenamedSecond record {|
    int b;
|};

type AnonNamedWithRenamedArray record {|
    AnonRenamedFirst[] item;
    string z;
|};

@test:Config {groups: ["toXmlAnonymous"]}
function testArrayMembersTakeTheirRecordTypeName() returns error? {
    record {| (AnonRenamedFirst|AnonRenamedSecond)[] item; |} union = {item: [{a: "x"}, {b: 1}]};
    test:assertEquals(check toXml(union), xml `<root><First><a>x</a></First><Second><b>1</b></Second></root>`);
    record {| AnonRenamedFirst[] item; string z; |} single = {item: [{a: "x"}, {a: "y"}], z: "Z"};
    test:assertEquals(check toXml(single), xml `<root><First><a>x</a></First><First><a>y</a></First><z>Z</z></root>`);
    AnonNamedWithRenamedArray named = {item: [{a: "x"}], z: "Z"};
    test:assertEquals(check toXml(named),
            xml `<AnonNamedWithRenamedArray><First><a>x</a></First><z>Z</z></AnonNamedWithRenamedArray>`);
}

type AnonUnionArrayHolder record {|
    (AnonRenamedFirst|AnonRenamedSecond)[] item;
|};

@test:Config {groups: ["toXmlAnonymous"]}
function testArrayMembersInAMapOfRecordArraysTakeTheirRecordTypeName() returns error? {
    map<AnonNamedWithRenamedArray[]> single = {k: [{item: [{a: "x"}], z: "Z"}]};
    test:assertEquals(check toXml(single), xml `<root><k><First><a>x</a></First><z>Z</z></k></root>`);
    map<AnonUnionArrayHolder[]> union = {k: [{item: [{a: "x"}, {b: 1}]}]};
    test:assertEquals(check toXml(union), xml `<root><k><First><a>x</a></First><Second><b>1</b></Second></k></root>`);
}

type AnonNamedAttributeWithSameNamedField record {|
    @Attribute
    string id;
    string attribute_id?;
|};

@test:Config {groups: ["toXmlAnonymous"]}
function testAttributeOnlyRecordWithFieldNamedLikeTheAttribute() returns error? {
    record {| @Attribute string id; string attribute_id?; |} anon = {id: "1"};
    test:assertEquals(check toXml(anon), xml `<root id="1"/>`);
    AnonNamedAttributeWithSameNamedField named = {id: "1"};
    test:assertEquals(check toXml(named), xml `<AnonNamedAttributeWithSameNamedField id="1"/>`);
    record {| @Attribute @Name {value: "key"} string id; |} renamed = {id: "1"};
    test:assertEquals(check toXml(renamed), xml `<root key="1"/>`);
    record {| @Attribute string id?; string...; |} rest = {"attribute_foo": "x"};
    test:assertEquals(check toXml(rest), xml `<root foo="x"/>`);
}

type AnonNamedAttributeThenField record {|
    @Attribute
    string id;
    string attribute_id?;
|};

type AnonNamedFieldThenAttribute record {|
    string attribute_id?;
    @Attribute
    string id;
|};

type AnonNamedTwoAttributesWithOneName record {|
    @Attribute
    string id;
    @Attribute
    @Name {value: "id"}
    string other;
|};

@test:Config {groups: ["toXmlAnonymous"]}
function testFieldsGivingTheSameAttribute() returns error? {
    string message = "more than one field gives the attribute 'id'";
    AnonNamedAttributeThenField namedAttributeFirst = {id: "1", attribute_id: "z"};
    assertToXmlError(namedAttributeFirst, message);
    AnonNamedFieldThenAttribute namedFieldFirst = {attribute_id: "z", id: "1"};
    assertToXmlError(namedFieldFirst, message);
    AnonNamedTwoAttributesWithOneName namedTwoAttributes = {id: "1", other: "2"};
    assertToXmlError(namedTwoAttributes, message);
    record {| @Attribute string id; string attribute_id?; |} anonAttributeFirst = {id: "1", attribute_id: "z"};
    assertToXmlError(anonAttributeFirst, message);
    record {| string attribute_id?; @Attribute string id; |} anonFieldFirst = {attribute_id: "z", id: "1"};
    assertToXmlError(anonFieldFirst, message);
    record {| @Attribute string id; string...; |} anonRestKey = {id: "1", "attribute_id": "z"};
    assertToXmlError(anonRestKey, message);
    record {| @Attribute string id; @Namespace {uri: "http://x"} string attribute_id; |} namespacedField =
        {id: "1", attribute_id: "z"};
    assertToXmlError(namespacedField, message);
    record {| @Attribute string id; @Name {value: "attribute_id"} record {| int b; |} r; |} recordField =
        {id: "1", r: {b: 1}};
    assertToXmlError(recordField, message);
    record {| string attribute_id?; @Attribute string[] id; |} arrayAttribute = {attribute_id: "z", id: ["1"]};
    assertToXmlError(arrayAttribute, message);
    record {| @Attribute @Namespace {uri: "http://x"} string id; @Attribute @Namespace {uri: "http://x"} string b; |}
        sameNamespace = {id: "1", b: "2"};
    test:assertEquals(check toXml(sameNamespace), xml `<root xmlns="http://x" id="1" b="2"/>`);
    string textFieldMessage = "more than one field gives the attribute 'id'";
    record {| @Attribute string id; @Attribute @Name {value: "id"} string name; |} textFieldName = {id: "1", name: "2"};
    xml|Error textFieldResult = toXml(textFieldName, {textFieldName: "name"});
    test:assertTrue(textFieldResult is Error && textFieldResult.message() == textFieldMessage);
}

@test:Config {groups: ["toXmlAnonymous"]}
function testFieldsGivingTheSameElementKeepTheLaterValue() returns error? {
    record {| @Name {value: "x"} string a; string x; |} renamedFirst = {a: "A", x: "X"};
    test:assertEquals(check toXml(renamedFirst), xml `<root><x>X</x></root>`);
    record {| string x; @Name {value: "x"} string a; |} renamedLast = {x: "X", a: "A"};
    test:assertEquals(check toXml(renamedLast), xml `<root><x>A</x></root>`);
    record {| @Name {value: "b"} string a; @Name {value: "c"} string b; |} swapped = {a: "A", b: "B"};
    test:assertEquals(check toXml(swapped), xml `<root><b>A</b><c>B</c></root>`);
    record {| @Name {value: "id"} string a; @Attribute string id; |} elementAndAttribute = {a: "A", id: "1"};
    test:assertEquals(check toXml(elementAndAttribute), xml `<root id="1"><id>A</id></root>`);
    record {| @Name {value: "id"} map<string> a; @Attribute string id; |} mapAndAttribute = {a: {f: "F"}, id: "1"};
    test:assertEquals(check toXml(mapAndAttribute), xml `<root id="1"><id><f>F</f></id></root>`);
    record {| @Namespace {uri: "http://x", prefix: "p"} string x; |} namespaced = {x: "X"};
    test:assertEquals(check toXml(namespaced), xml `<p:x xmlns:p="http://x">X</p:x>`);
}

function assertToXmlError(map<anydata> value, string message) {
    xml|Error result = toXml(value);
    if result is xml {
        test:assertFail(string `Expected an error, found ${result.toString()}`);
    }
    test:assertEquals(result.message(), message);
}
