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
function testChildWithSameNameAsEnclosingRecordElement() {
    string input = "<r><item><item>text</item><name>x</name></item></r>";
    map<anydata> expected = {item: {item: "text", name: "x"}};

    SelfNamedItems|error a = parseString(input);
    test:assertEquals(a, expected);

    SelfNamedItemHolder|error b = parseString(input);
    test:assertEquals(b, expected);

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
function testSameFieldNamesInOuterAndNestedRecords() {
    string input = string `<User>
            <id>1</id>
            <age>23</age>
            <nestedXml>
                <id>2</id>
                <age>24</age>
            </nestedXml>
        </User>`;
    UserWithNestedRecord|error a = parseString(input);
    test:assertEquals(a, {id: 1, age: 23, nestedXml: {id: 2, age: 24}});

    string reordered = "<User><nestedXml><id>2</id><age>24</age></nestedXml><id>1</id><age>23</age></User>";
    UserWithNestedRecord|error b = parseString(reordered);
    test:assertEquals(b, {id: 1, age: 23, nestedXml: {id: 2, age: 24}});
}

type ProjectedName record {|
    string name?;
|};

@test:Config {groups: ["elementTracking"]}
function testChildrenOfUnmappedElementWithProjection() {
    ProjectedName|error a = parseString("<r><ignored><name>bad</name></ignored></r>", {allowDataProjection: true});
    test:assertEquals(a, {});

    ProjectedName|error b = parseAsType(xml `<r><ignored><name>bad</name></ignored></r>`, {allowDataProjection: true});
    test:assertEquals(b, {});

    ProjectedName|error c = parseString("<r><ignored><name>bad</name></ignored><name>good</name></r>",
            {allowDataProjection: true});
    test:assertEquals(c, {name: "good"});

    ProjectedName|error d = parseString("<r><ignored><x><name>bad</name></x></ignored><name>good</name></r>",
            {allowDataProjection: true});
    test:assertEquals(d, {name: "good"});
}

type ClosedSingleField record {|
    string a;
|};

type OpenWithRecordField record {
    ClosedSingleField i;
};

@test:Config {groups: ["elementTracking"]}
function testRestElementAfterNestedRecordField() {
    OpenWithRecordField|error a = parseString("<r><i><a>1</a></i><z>9</z></r>");
    test:assertEquals(a, {i: {a: "1"}, "z": 9});

    OpenWithRecordField|error b = parseAsType(xml `<r><i><a>1</a></i><z>9</z></r>`);
    test:assertEquals(b, {i: {a: "1"}, "z": 9});
}

type RecursiveNode record {
    RecursiveNode a?;
};

@test:Config {groups: ["elementTracking"]}
function testRecursiveRecordTarget() {
    RecursiveNode|error a = parseString("<a><a></a></a>");
    test:assertEquals(a, {a: {}});

    RecursiveNode|error b = parseString("<a><a><a></a></a></a>");
    test:assertEquals(b, {a: {a: {}}});

    RecursiveNode|error c = parseAsType(xml `<a><a></a></a>`);
    test:assertEquals(c, {a: {}});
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
function testArraysInNestedRecordWithSameNamesAsOuterFields() {
    string input = "<A><name>John</name><age>23</age><user><id>1</id><name>John</name><id>1</id>" +
            "<name>John</name></user></A>";
    NestedArrayHolder|error a = parseString(input);
    test:assertEquals(a, {name: "John", age: 23, user: {name: ["John", "John"], id: [1, 1]}});
}

type ArraysWithRest record {
    string[] name;
    int[] id;
};

@test:Config {groups: ["elementTracking"]}
function testRestElementWithChildrenNamedAsOuterArrayFields() returns error? {
    string input = "<A><id>1</id><name>John</name><id>1</id><name>John</name>" +
            "<user><id>1</id><name>John</name><id>2</id><name>John2</name></user></A>";
    ArraysWithRest|error a = parseString(input);
    ArraysWithRest|error b = parseAsType(check xml:fromString(input));
    test:assertEquals(a, {name: ["John", "John"], id: [1, 1], "user": {id: [1, 2], name: ["John", "John2"]}});
    test:assertEquals(a, check b);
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
function testDeclaredFieldsAfterRecordRestElement() {
    FieldsAfterRecordRest|error a = parseString("<R><x><b>1</b></x><a>1</a><c>2</c></R>");
    test:assertEquals(a, {a: 1, c: 2, "x": {b: 1}});

    FieldsAfterRecordRest|error b = parseString("<R><x><b>1</b></x><y><b>2</b></y><a>1</a><c>2</c></R>");
    test:assertEquals(b, {a: 1, c: 2, "x": {b: 1}, "y": {b: 2}});

    FieldsAfterRecordRest|error c = parseString("<R><x><b>1</b></x><a>1</a><y><b>2</b></y><c>2</c></R>");
    test:assertEquals(c, {a: 1, c: 2, "x": {b: 1}, "y": {b: 2}});

    FieldsAfterRecordArrayRest|error d = parseString("<R><x><b>1</b></x><x><b>2</b></x><a>1</a><c>2</c></R>");
    test:assertEquals(d, {a: 1, c: 2, "x": [{b: 1}, {b: 2}]});
}

type NestedRecordWithRecordRest record {|
    record {|
        RecordRestMember...;
    |} n;
    int d;
|};

@test:Config {groups: ["elementTracking"]}
function testNestedRecordWithRecordRestField() {
    NestedRecordWithRecordRest|error a = parseString("<r><n><x><b>1</b></x></n><d>1</d></r>");
    test:assertEquals(a, {n: {"x": {b: 1}}, d: 1});
}

type SelfNamedRestMember record {|
    int x;
|};

type SelfNamedRecordRest record {|
    SelfNamedRestMember...;
|};

@test:Config {groups: ["elementTracking"]}
function testRecordRestMemberWithChildOfSameName() {
    SelfNamedRecordRest|error a = parseString("<R><x><x>1</x></x><y><x>2</x></y></R>");
    test:assertEquals(a, {"x": {x: 1}, "y": {x: 2}});

    SelfNamedRecordRest|error b = parseAsType(xml `<R><x><x>1</x></x><y><x>2</x></y></R>`);
    test:assertEquals(b, {"x": {x: 1}, "y": {x: 2}});
}

type OpenWithStringField record {
    string a;
};

@test:Config {groups: ["elementTracking"]}
function testDeclaredFieldAfterRestElementWithChildren() {
    OpenWithStringField|error a = parseString("<R><z><q>5</q></z><a>1</a></R>");
    test:assertEquals(a, {"z": {"q": 5}, a: "1"});

    OpenWithStringField|error b = parseString("<R><z><z>5</z></z><a>1</a></R>");
    test:assertEquals(b, {"z": {"z": 5}, a: "1"});
}

@test:Config {groups: ["elementTracking"]}
function testChildrenOfUnmappedElementInXsdSequence() {
    XSDSequenceRecord|error a = parseString(
            "<Root><ignored><age>1</age></ignored><age>13</age><salary>11.1</salary></Root>");
    test:assertEquals(a, {seq_XSDSequenceRecord: {age: 13, salary: 11.1}});
}

type OpenWithStringAndIntFields record {
    string a;
    int b;
};

@test:Config {groups: ["elementTracking"]}
function testRestElementInsideSimpleField() {
    OpenWithStringAndIntFields|error a = parseString("<R><a>t<x/></a></R>");
    test:assertTrue(a is error);
    test:assertEquals((<error>a).message(), "required field 'b' not present in XML");

    OpenWithStringAndIntFields|error b = parseString("<R><a>t<x/></a><b>1</b></R>");
    test:assertEquals(b, {a: "t", b: 1, "x": {}});

    OpenWithStringAndIntFields|error c = parseAsType(xml `<R><a>t<x/></a><b>1</b></R>`);
    test:assertEquals(c, {a: "t", b: 1, "x": {}});
}

@test:Config {groups: ["elementTracking"]}
function testRepeatedRestElementAfterAnotherElement() returns error? {
    string input = "<R><z><q>1</q></z><a>x</a><z><q>2</q></z></R>";
    OpenWithStringField|error a = parseString(input);
    test:assertEquals(a, {"z": [{"q": 1}, {"q": 2}], a: "x"});
    OpenWithStringField|error b = parseAsType(check xml:fromString(input));
    test:assertEquals(b, {"z": [{"q": 1}, {"q": 2}], a: "x"});

    input = "<R><z><a>1</a><b>2</b><a><c>3</c></a></z></R>";
    record {}|error c = parseString(input);
    test:assertEquals(c, {"z": {"a": [1, {"c": 3}], "b": 2}});
    record {}|error d = parseAsType(check xml:fromString(input));
    test:assertEquals(d, {"z": {"a": [1, {"c": 3}], "b": 2}});
}
