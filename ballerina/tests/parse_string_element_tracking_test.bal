// Copyright (c) 2026, WSO2 LLC. (https://www.wso2.com).
//
// WSO2 LLC. licenses this file to you under the Apache License,
// Version 2.0 (the "License"); you may not use this file except
// in compliance with the License.
// You may obtain a copy of the License at
//
// http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing,
// software distributed under the License is distributed on an
// "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
// KIND, either express or implied. See the License for the
// specific language governing permissions and limitations
// under the License.

import ballerina/test;

// A record type reference as the rest type, alone or as an array member, fails in parseAsType until
// https://github.com/ballerina-platform/ballerina-library/issues/7897 is fixed.
const REST_TYPE_REFERENCE_ERROR = "incompatible type expected anydata or json";
const REST_ARRAY_TYPE_REFERENCE_ERROR = "{ballerina/lang.array}InherentTypeViolation";

function assertBothParsers(string input, typedesc<record {}> t, anydata|string expected,
        string? parseAsTypeExpected = (), SourceOptions options = {}) returns error? {
    record {}|error a = parseString(input, options, t);
    record {}|error b = parseAsType(check xml:fromString(input), options, t);
    foreach [string, record {}|error, anydata|string] [api, result, want] in
            [["parseString", a, expected], ["parseAsType", b, parseAsTypeExpected ?: expected]] {
        if result is error {
            test:assertEquals(result.message(), want, api);
        } else {
            test:assertEquals(result, want, api);
        }
    }
}

type SelfNamedItem record {|
    string item?;
    string name;
|};

type SelfNamedItems record {|
    SelfNamedItem...;
|};

type SelfNamedItemHolder record {|
    SelfNamedItem item;
|};

@test:Config {groups: ["elementTracking"]}
function testChildWithSameNameAsEnclosingRecordElement() returns error? {
    string input = "<r><item><item>text</item><name>x</name></item></r>";
    map<anydata> expected = {item: {item: "text", name: "x"}};
    check assertBothParsers(input, SelfNamedItems, expected, REST_TYPE_REFERENCE_ERROR);
    check assertBothParsers(input, SelfNamedItemHolder, expected);
}

type UserWithNestedRecord record {
    int id;
    int age;
    record {
        int id;
        int age;
    } nestedXml;
};

@test:Config {groups: ["elementTracking"]}
function testSameFieldNamesInOuterAndNestedRecords() returns error? {
    string input = string `<User>
            <id>1</id>
            <age>23</age>
            <nestedXml>
                <id>2</id>
                <age>24</age>
            </nestedXml>
        </User>`;
    check assertBothParsers(input, UserWithNestedRecord, {id: 1, age: 23, nestedXml: {id: 2, age: 24}});

    string reordered = "<User><nestedXml><id>2</id><age>24</age></nestedXml><id>1</id><age>23</age></User>";
    check assertBothParsers(reordered, UserWithNestedRecord, {id: 1, age: 23, nestedXml: {id: 2, age: 24}});
}

type ProjectedName record {|
    string name?;
|};

@test:Config {groups: ["elementTracking"]}
function testChildrenOfUnmappedElementWithProjection() returns error? {
    SourceOptions projection = {allowDataProjection: true};
    check assertBothParsers("<r><ignored><name>bad</name></ignored></r>", ProjectedName, {}, (), projection);
    check assertBothParsers("<r><ignored><name>bad</name></ignored><name>good</name></r>", ProjectedName,
            {name: "good"}, (), projection);
    check assertBothParsers("<r><ignored><x><name>bad</name></x></ignored><name>good</name></r>", ProjectedName,
            {name: "good"}, (), projection);
}

type ClosedSingleField record {|
    string a;
|};

type OpenWithRecordField record {
    ClosedSingleField i;
};

@test:Config {groups: ["elementTracking"]}
function testRestElementAfterNestedRecordField() returns error? {
    check assertBothParsers("<r><i><a>1</a></i><z>9</z></r>", OpenWithRecordField, {i: {a: "1"}, "z": 9});
}

type RecursiveNode record {
    RecursiveNode a?;
};

@test:Config {groups: ["elementTracking"]}
function testRecursiveRecordTarget() returns error? {
    check assertBothParsers("<a><a></a></a>", RecursiveNode, {a: {}});
    check assertBothParsers("<a><a><a></a></a></a>", RecursiveNode, {a: {a: {}}});
}

type NestedArrayHolder record {
    string name;
    int age;
    record {
        string[] name;
        int[] id;
    } user;
};

@test:Config {groups: ["elementTracking"]}
function testArraysInNestedRecordWithSameNamesAsOuterFields() returns error? {
    string input = "<A><name>John</name><age>23</age><user><id>1</id><name>John</name><id>1</id>" +
            "<name>John</name></user></A>";
    check assertBothParsers(input, NestedArrayHolder, {name: "John", age: 23, user: {name: ["John", "John"], id: [1, 1]}});
}

type ArraysWithRest record {
    string[] name;
    int[] id;
};

@test:Config {groups: ["elementTracking"]}
function testRestElementWithChildrenNamedAsOuterArrayFields() returns error? {
    string input = "<A><id>1</id><name>John</name><id>1</id><name>John</name>" +
            "<user><id>1</id><name>John</name><id>2</id><name>John2</name></user></A>";
    check assertBothParsers(input, ArraysWithRest,
            {name: ["John", "John"], id: [1, 1], "user": {id: [1, 2], name: ["John", "John2"]}});
}

type RecordRestMember record {|
    int b;
|};

type FieldsAfterRecordRest record {|
    int a?;
    int c?;
    RecordRestMember...;
|};

type FieldsAfterRecordArrayRest record {|
    int a?;
    int c?;
    RecordRestMember[]...;
|};

@test:Config {groups: ["elementTracking"]}
function testDeclaredFieldsAfterRecordRestElement() returns error? {
    check assertBothParsers("<R><x><b>1</b></x><a>1</a><c>2</c></R>", FieldsAfterRecordRest,
            {a: 1, c: 2, "x": {b: 1}}, REST_TYPE_REFERENCE_ERROR);
    check assertBothParsers("<R><x><b>1</b></x><y><b>2</b></y><a>1</a><c>2</c></R>", FieldsAfterRecordRest,
            {a: 1, c: 2, "x": {b: 1}, "y": {b: 2}}, REST_TYPE_REFERENCE_ERROR);
    check assertBothParsers("<R><x><b>1</b></x><a>1</a><y><b>2</b></y><c>2</c></R>", FieldsAfterRecordRest,
            {a: 1, c: 2, "x": {b: 1}, "y": {b: 2}}, REST_TYPE_REFERENCE_ERROR);
    check assertBothParsers("<R><x><b>1</b></x><x><b>2</b></x><a>1</a><c>2</c></R>", FieldsAfterRecordArrayRest,
            {a: 1, c: 2, "x": [{b: 1}, {b: 2}]}, REST_ARRAY_TYPE_REFERENCE_ERROR);
}

type NestedRecordWithRecordRest record {|
    record {|
        RecordRestMember...;
    |} n;
    int d;
|};

@test:Config {groups: ["elementTracking"]}
function testNestedRecordWithRecordRestField() returns error? {
    check assertBothParsers("<r><n><x><b>1</b></x></n><d>1</d></r>", NestedRecordWithRecordRest,
            {n: {"x": {b: 1}}, d: 1}, REST_TYPE_REFERENCE_ERROR);
}

type SelfNamedRestMember record {|
    int x;
|};

type SelfNamedRecordRest record {|
    SelfNamedRestMember...;
|};

@test:Config {groups: ["elementTracking"]}
function testRecordRestMemberWithChildOfSameName() returns error? {
    check assertBothParsers("<R><x><x>1</x></x><y><x>2</x></y></R>", SelfNamedRecordRest,
            {"x": {x: 1}, "y": {x: 2}}, REST_TYPE_REFERENCE_ERROR);
}

type OpenWithStringField record {
    string a;
};

@test:Config {groups: ["elementTracking"]}
function testDeclaredFieldAfterRestElementWithChildren() returns error? {
    check assertBothParsers("<R><z><q>5</q></z><a>1</a></R>", OpenWithStringField, {"z": {"q": 5}, a: "1"});
    check assertBothParsers("<R><z><z>5</z></z><a>1</a></R>", OpenWithStringField, {"z": {"z": 5}, a: "1"});
}

@test:Config {groups: ["elementTracking"]}
function testChildrenOfUnmappedElementInXsdSequence() returns error? {
    check assertBothParsers("<Root><ignored><age>1</age></ignored><age>13</age><salary>11.1</salary></Root>",
            XSDSequenceRecord, {seq_XSDSequenceRecord: {age: 13, salary: 11.1}});
}

type AnyOpenRecord record {};

type OpenWithStringAndIntFields record {
    string a;
    int b;
};

@test:Config {groups: ["elementTracking"]}
function testRestElementInsideSimpleField() returns error? {
    OpenWithStringAndIntFields|error a = parseString("<R><a>t<x/></a></R>");
    test:assertTrue(a is error);
    test:assertEquals((<error>a).message(), "required field 'b' not present in XML");

    // Where <x> should go is https://github.com/ballerina-platform/ballerina-library/issues/10031;
    // this only checks that the declared fields are read.
    OpenWithStringAndIntFields b = check parseString("<R><a>t<x/></a><b>1</b></R>");
    test:assertEquals(b.a, "t");
    test:assertEquals(b.b, 1);
    OpenWithStringAndIntFields c = check parseAsType(xml `<R><a>t<x/></a><b>1</b></R>`);
    test:assertEquals(c.a, "t");
    test:assertEquals(c.b, 1);
}

@test:Config {groups: ["elementTracking"]}
function testRepeatedRestElementAfterAnotherElement() returns error? {
    check assertBothParsers("<R><z><q>1</q></z><a>x</a><z><q>2</q></z></R>", OpenWithStringField,
            {"z": [{"q": 1}, {"q": 2}], a: "x"});
    check assertBothParsers("<R><z><a>1</a><b>2</b><a><c>3</c></a></z></R>", AnyOpenRecord,
            {"z": {"a": [1, {"c": 3}], "b": 2}});
}

type MixedContentMember record {|
    string seed;
    anydata \#content;
|};

type MixedContentRest record {|
    string a?;
    MixedContentMember...;
|};

// parseAsType does not read #content text after a child element, so only parseString is checked here.
@test:Config {groups: ["elementTracking"]}
function testContentTextInRecordRestMember() returns error? {
    MixedContentRest a = check parseString("<R><x><seed>s</seed>1</x><y><seed>t</seed>2</y><a>A</a></R>");
    test:assertEquals(a, {"x": {seed: "s", "#content": 1}, "y": {seed: "t", "#content": 2}, a: "A"});

    MixedContentRest b = check parseString("<R><x>1<seed>s</seed></x><a>A</a></R>");
    test:assertEquals(b, {"x": {seed: "s", "#content": 1}, a: "A"});
}

type AnydataNamedLikeTextField record {|
    anydata value;
|};

@test:Config {groups: ["elementTracking"]}
function testAnydataFieldNamedLikeTextField() returns error? {
    check assertBothParsers("<R><value>5</value></R>", AnydataNamedLikeTextField, {value: 5},
            options = {textFieldName: "value"});
}
