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

type SingletonUnionInner record {|
    string name;
|};

type SingletonUnionHolder record {|
    SingletonUnionInner|"none" p;
|};

enum SingletonMode {
    NONE = "none"
}

type EnumUnionHolder record {|
    SingletonUnionInner|SingletonMode p;
|};

@test:Config {groups: ["unionSingleton"]}
function testRecordAndSingletonUnionField() {
    SingletonUnionHolder|error a = parseString("<r><p>none</p></r>");
    test:assertEquals(a, {p: "none"});

    SingletonUnionHolder|error b = parseAsType(xml `<r><p>none</p></r>`);
    test:assertEquals(b, {p: "none"});

    EnumUnionHolder|error c = parseString("<r><p>none</p></r>");
    test:assertEquals(c, {p: NONE});

    SingletonUnionHolder|error d = parseString("<r><p><name>A</name></p></r>");
    test:assertEquals(d, {p: {name: "A"}});
}

type RecordOrStringArray record {|
    record {|int a;|}[]|string[] B;
|};

@test:Config {groups: ["unionSingleton"]}
function testRepeatedElementForUnionOfArrays() {
    RecordOrStringArray|error a = parseAsType(xml `<A><B>x</B><B>y</B></A>`);
    test:assertEquals(a, {B: ["x", "y"]});
}

type OtherUnionMember record {|
    int count;
|};

type ThreeMemberUnionHolder record {|
    SingletonUnionInner|OtherUnionMember|"none" p;
    int q;
|};

@test:Config {groups: ["unionSingleton"]}
function testThreeMemberUnionWithTwoFailingRecords() {
    ThreeMemberUnionHolder|error a = parseAsType(xml `<r><p>none</p><q>1</q></r>`);
    test:assertEquals(a, {p: "none", q: 1});

    ThreeMemberUnionHolder|error b = parseString("<r><p>none</p><q>1</q></r>");
    test:assertEquals(b, {p: "none", q: 1});
}

type ClosedInner record {|
    string name;
|};

type RecordOrJsonArray record {|
    ClosedInner[]|json[] B;
|};

type SingletonFirstHolder record {|
    "none"|ClosedInner p;
    int name;
|};

@test:Config {groups: ["unionSingleton"]}
function testFailedUnionMemberDoesNotLeakState() returns error? {
    // The second element fits only json[], so both elements are converted to json[], with no half-built ClosedInner.
    RecordOrJsonArray a = check parseAsType(xml `<A><B><name>a</name></B><B><x>1</x></B></A>`);
    test:assertEquals(a, {B: [{name: "a"}, {x: 1}]});

    SingletonFirstHolder b = check parseAsType(xml `<r><p><name>A</name></p><name>5</name></r>`);
    test:assertEquals(b, {p: {name: "A"}, name: 5});
}

type DefaultArrayUnionHolder record {|
    record {|int a;|}[]|string[] B = <string[]>[];
|};

type DefaultIntUnionHolder record {|
    int|string[] B = 0;
|};

@test:Config {groups: ["unionSingleton"]}
function testUnionFieldWithDefaultValue() {
    DefaultArrayUnionHolder|error a = parseAsType(xml `<R><B>x</B></R>`);
    test:assertEquals(a, {B: ["x"]});

    DefaultArrayUnionHolder|error b = parseString("<R><B>x</B></R>");
    test:assertEquals(b, {B: ["x"]});

    DefaultArrayUnionHolder|error c = parseAsType(xml `<R><B>x</B><B>y</B></R>`);
    test:assertEquals(c, {B: ["x", "y"]});

    DefaultIntUnionHolder|error d = parseAsType(xml `<R><B>x</B></R>`);
    test:assertEquals(d, {B: ["x"]});
}

type RequiredA record {|
    int a;
|};

type ClosedRecordOrIntArray record {|
    RequiredA[2]|int[2] f;
|};

type OpenRecordOrIntArray record {|
    RequiredA[]|int[] f;
|};

// An element with child elements cannot go to an int member, so no member holds the second element and the
// field fails instead of keeping an element or slot of a failed member.
@test:Config {groups: ["unionSingleton"]}
function testFailedUnionMemberDoesNotKeepArrayElement() returns error? {
    ClosedRecordOrIntArray|error a = parseAsType(xml `<r><f><a>1</a></f><f><b>2</b></f></r>`);
    test:assertTrue(a is Error);
    OpenRecordOrIntArray|error b = parseAsType(xml `<r><f><a>1</a></f><f><b>2</b></f></r>`);
    test:assertTrue(b is Error);
    OpenRecordOrIntArray c = check parseAsType(xml `<r><f><a>1</a></f><f><a>2</a></f></r>`);
    test:assertEquals(c, {f: [{a: 1}, {a: 2}]});
}

type RecursiveIntArray int|RecursiveIntArray[];

type RecursiveIntArrayField record {|
    RecursiveIntArray p;
|};

// Both parsers must return without overflowing the stack. The projected element is read as an empty element,
// on which the two parsers still disagree (ballerina-platform/ballerina-library#10064).
@test:Config {groups: ["unionSingleton"]}
function testRecursiveUnionMemberWithChildElements() returns error? {
    RecursiveIntArrayField a = check parseAsType(xml `<r><p><x>1</x></p></r>`);
    RecursiveIntArrayField b = check parseString("<r><p><x>1</x></p></r>");
    RecursiveIntArrayField emptyA = check parseAsType(xml `<r><p/></r>`);
    RecursiveIntArrayField emptyB = check parseString("<r><p/></r>");
    test:assertEquals(a, emptyA);
    test:assertEquals(b, emptyB);
}

type NamedOrText record {|
    record {|string name;|}|string p;
|};

// The record member cannot convert the element, so the string member still takes its text.
@test:Config {groups: ["unionSingleton"]}
function testTextMemberAfterFailedRecordMember() returns error? {
    NamedOrText a = check parseAsType(xml `<r><p>hello<b>x</b></p></r>`);
    test:assertEquals(a, {p: "hello"});
    NamedOrText b = check parseAsType(xml `<r><p>hello<name>x</name></p></r>`);
    test:assertEquals(b, {p: {name: "x"}});
}
