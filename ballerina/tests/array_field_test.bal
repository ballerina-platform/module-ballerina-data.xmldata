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

type TeamMember record {|
    string name;
|};

type OptionalFixedTeam record {|
    string title;
    TeamMember[2] members?;
|};

type RequiredFixedTeam record {|
    string title;
    TeamMember[2] members;
|};

@test:Config {groups: ["arrayFields"]}
function testAbsentOptionalFixedLengthArrayField() {
    OptionalFixedTeam|error a = parseAsType(xml `<team><title>A</title></team>`);
    test:assertEquals(a, {title: "A"});

    OptionalFixedTeam|error b = parseString("<team><title>A</title></team>");
    test:assertEquals(b, {title: "A"});
}

@test:Config {groups: ["arrayFields"]}
function testAbsentRequiredFixedLengthArrayField() {
    RequiredFixedTeam|error a = parseAsType(xml `<team><title>A</title></team>`);
    test:assertTrue(a is Error);
    test:assertEquals((<error>a).message(), "required field 'members' not present in XML");

    RequiredFixedTeam|error b = parseString("<team><title>A</title></team>");
    test:assertTrue(b is Error);
    test:assertEquals((<error>b).message(), "required field 'members' not present in XML");
}

type OrderItem record {|
    string id;
|};

type OrderWithDefaultItems record {|
    string number;
    OrderItem[] item = [];
|};

type OrderWithDefaultCodes record {|
    string number;
    int[] code = [7];
|};

@test:Config {groups: ["arrayFields"]}
function testArrayFieldWithDefaultValue() {
    xml data = xml `<Order><number>A1</number><item><id>1</id></item><item><id>2</id></item></Order>`;
    OrderWithDefaultItems|error a = parseAsType(data);
    test:assertEquals(a, {number: "A1", item: [{id: "1"}, {id: "2"}]});

    OrderWithDefaultItems|error b = parseString(data.toString());
    test:assertEquals(b, {number: "A1", item: [{id: "1"}, {id: "2"}]});

    OrderWithDefaultItems|error c = parseAsType(xml `<Order><number>A1</number></Order>`);
    test:assertEquals(c, {number: "A1", item: []});

    OrderWithDefaultItems|error c2 = parseString("<Order><number>A1</number></Order>");
    test:assertEquals(c2, {number: "A1", item: []});

    OrderWithDefaultCodes|error d = parseAsType(xml `<Order><number>A1</number><code>1</code><code>2</code></Order>`);
    test:assertEquals(d, {number: "A1", code: [1, 2]});

    OrderWithDefaultCodes|error e = parseString("<Order><number>A1</number><code>1</code><code>2</code></Order>");
    test:assertEquals(e, {number: "A1", code: [1, 2]});

    OrderWithDefaultCodes|error f = parseAsType(xml `<Order><number>A1</number></Order>`);
    test:assertEquals(f, {number: "A1", code: [7]});

    OrderWithDefaultCodes|error f2 = parseString("<Order><number>A1</number></Order>");
    test:assertEquals(f2, {number: "A1", code: [7]});
}

type FixedPair record {|
    TeamMember[2] p;
|};

@test:Config {groups: ["arrayFields"]}
function testFixedLengthArrayFieldWithTooFewElements() {
    string input = "<r><p><name>x</name></p></r>";
    string expected = "array size is not compatible with the expected size";

    FixedPair|error a = parseString(input);
    test:assertTrue(a is Error);
    test:assertEquals((<error>a).message(), expected);

    FixedPair|error b = parseAsType(xml `<r><p><name>x</name></p></r>`);
    test:assertTrue(b is Error);
    test:assertEquals((<error>b).message(), expected);

    FixedPair|error c = parseString(input, {enableConstraintValidation: false});
    test:assertTrue(c is Error);
    test:assertEquals((<error>c).message(), expected);

    FixedPair|error d = parseAsType(xml `<r><p><name>x</name></p></r>`, {enableConstraintValidation: false});
    test:assertTrue(d is Error);
    test:assertEquals((<error>d).message(), expected);
}

type FixedIntPair record {|
    int[2] p;
|};

@test:Config {groups: ["arrayFields"]}
function testFixedLengthArrayFieldWithFillerMemberAndTooFewElements() {
    FixedIntPair|error a = parseString("<r><p>1</p></r>");
    test:assertEquals(a, {p: [1, 0]});

    FixedIntPair|error b = parseAsType(xml `<r><p>1</p></r>`);
    test:assertEquals(b, {p: [1, 0]});
}

type OptionalName record {|
    string name?;
|};

type FixedOptionalNamePair record {|
    OptionalName[2] p;
|};

type FixedMapPair record {|
    map<string>[2] p;
|};

@test:Config {groups: ["arrayFields"]}
function testFixedLengthReferenceArrayFieldWithFillerMemberAndTooFewElements() {
    FixedOptionalNamePair|error a = parseString("<r><p><name>x</name></p></r>");
    test:assertEquals(a, {p: [{name: "x"}, {}]});

    FixedOptionalNamePair|error b = parseAsType(xml `<r><p><name>x</name></p></r>`);
    test:assertEquals(b, {p: [{name: "x"}, {}]});

    FixedMapPair|error c = parseString("<r><p><name>x</name></p></r>");
    test:assertEquals(c, {p: [{name: "x"}, {}]});

    FixedMapPair|error d = parseAsType(xml `<r><p><name>x</name></p></r>`);
    test:assertEquals(d, {p: [{name: "x"}, {}]});
}

type FixedNilablePair record {|
    TeamMember?[2] p;
|};

@test:Config {groups: ["arrayFields"]}
function testFixedLengthNilableArrayFieldWithTooFewElements() {
    FixedNilablePair|error a = parseString("<r><p><name>x</name></p></r>");
    test:assertEquals(a, {p: [{name: "x"}, ()]});

    FixedNilablePair|error b = parseAsType(xml `<r><p><name>x</name></p></r>`);
    test:assertEquals(b, {p: [{name: "x"}, ()]});
}

type FixedPairWithDefault record {|
    TeamMember[2] p = [{name: "a"}, {name: "b"}];
|};

@test:Config {groups: ["arrayFields"]}
function testFixedLengthArrayFieldWithDefaultAndTooFewElements() {
    string expected = "array size is not compatible with the expected size";

    FixedPairWithDefault|error a = parseString("<r><p><name>x</name></p></r>");
    test:assertTrue(a is Error);
    test:assertEquals((<error>a).message(), expected);

    FixedPairWithDefault|error b = parseAsType(xml `<r><p><name>x</name></p></r>`);
    test:assertTrue(b is Error);
    test:assertEquals((<error>b).message(), expected);

    FixedPairWithDefault|error c = parseAsType(xml `<r></r>`);
    test:assertEquals(c, {p: [{name: "a"}, {name: "b"}]});

    FixedPairWithDefault|error d = parseString("<r></r>");
    test:assertEquals(d, {p: [{name: "a"}, {name: "b"}]});
}

type FixedUnionPair record {|
    (int|boolean)[2] p;
|};

@test:Config {groups: ["arrayFields"]}
function testFixedLengthArrayFieldWithEmptyElementBeforeLastElement() {
    string expected = "array size is not compatible with the expected size";

    FixedUnionPair|error a = parseString("<r><p/><p>1</p></r>", {enableConstraintValidation: false});
    test:assertTrue(a is Error);
    test:assertEquals((<error>a).message(), expected);

    FixedUnionPair|error b = parseAsType(xml `<r><p/><p>1</p></r>`, {enableConstraintValidation: false});
    test:assertTrue(b is Error);
    test:assertEquals((<error>b).message(), expected);
}

type SequenceWithFixedPair record {|
    @Sequence {minOccurs: 1, maxOccurs: 1}
    FixedPairSequence seq;
    string tail;
|};

type FixedPairSequence record {|
    @SequenceOrder {value: 1}
    TeamMember[2] p;
    @SequenceOrder {value: 2}
    string q;
|};

type ChoiceWithFixedPair record {|
    @Choice {minOccurs: 1, maxOccurs: 1}
    FixedPairChoice choice;
    string tail;
|};

type FixedPairChoice record {|
    TeamMember[2] p?;
    string q?;
|};

@test:Config {groups: ["arrayFields"]}
function testFixedLengthArrayFieldInModelGroupWithTooFewElements() {
    string expected = "array size is not compatible with the expected size";

    SequenceWithFixedPair|error a = parseString("<r><p><name>x</name></p><q>a</q><tail>t</tail></r>",
            {enableConstraintValidation: false});
    test:assertTrue(a is Error);
    test:assertEquals((<error>a).message(), expected);

    SequenceWithFixedPair|error b = parseAsType(xml `<r><p><name>x</name></p><q>a</q><tail>t</tail></r>`,
            {enableConstraintValidation: false});
    test:assertTrue(b is Error);
    test:assertEquals((<error>b).message(), expected);

    ChoiceWithFixedPair|error c = parseString("<r><p><name>x</name></p><tail>t</tail></r>",
            {enableConstraintValidation: false});
    test:assertTrue(c is Error);
    test:assertEquals((<error>c).message(), expected);

    ChoiceWithFixedPair|error d = parseAsType(xml `<r><p><name>x</name></p><tail>t</tail></r>`,
            {enableConstraintValidation: false});
    test:assertTrue(d is Error);
    test:assertEquals((<error>d).message(), expected);

    SequenceWithFixedPair|error e = parseString(
            "<r><p><name>x</name></p><p><name>y</name></p><q>a</q><tail>t</tail></r>");
    test:assertEquals(e, {seq: {p: [{name: "x"}, {name: "y"}], q: "a"}, tail: "t"});

    SequenceWithFixedPair|error f = parseAsType(
            xml `<r><p><name>x</name></p><p><name>y</name></p><q>a</q><tail>t</tail></r>`);
    test:assertEquals(f, {seq: {p: [{name: "x"}, {name: "y"}], q: "a"}, tail: "t"});
}

type UnionClosedAndSingle record {|
    TeamMember[2]|TeamMember member;
|};

type UnionClosedAndOpen record {|
    TeamMember[2]|TeamMember[] member;
|};

// The member of a union field is chosen before the number of elements is known, so a too-short closed array
// member keeps its () slot, as before.
@test:Config {groups: ["arrayFields"]}
function testTooFewElementsInUnionField() returns error? {
    string input = "<R><member><name>a</name></member></R>";
    // TeamMember[2] cannot be filled from one element, so the next member that fits is chosen.
    UnionClosedAndSingle a = check parseString(input);
    test:assertEquals(a.member, {name: "a"});
    UnionClosedAndSingle b = check parseAsType(check xml:fromString(input));
    test:assertEquals(b.member, {name: "a"});
    UnionClosedAndOpen c = check parseString(input);
    test:assertEquals(c.member, [{name: "a"}]);
    UnionClosedAndOpen d = check parseAsType(check xml:fromString(input));
    test:assertEquals(d.member, [{name: "a"}]);
}

type NilableClosedArray record {|
    TeamMember[2]? member;
|};

@test:Config {groups: ["arrayFields"]}
function testTooFewElementsInNilableClosedArrayField() returns error? {
    string input = "<R><member><name>a</name></member></R>";
    NilableClosedArray|error a = parseString(input);
    test:assertTrue(a is Error);
    test:assertEquals((<error>a).message(), "array size is not compatible with the expected size");
    NilableClosedArray|error b = parseAsType(check xml:fromString(input));
    test:assertTrue(b is Error);
    test:assertEquals((<error>b).message(), "array size is not compatible with the expected size");
}
type ClosedIntArray record {|
    int[1] a;
|};

@test:Config {groups: ["arrayFields"]}
function testEmptyElementPastClosedArraySize() returns error? {
    string input = "<r><a>1</a><a/></r>";
    string expected = "array size is not compatible with the expected size";

    ClosedIntArray|error a = parseString(input, {allowDataProjection: false});
    test:assertTrue(a is Error);
    test:assertEquals((<error>a).message(), expected);

    ClosedIntArray|error b = parseAsType(xml `<r><a>1</a><a/></r>`,
            {allowDataProjection: false});
    test:assertTrue(b is Error);
    test:assertEquals((<error>b).message(), expected);

    ClosedIntArray c = check parseString("<r><a>1</a></r>");
    test:assertEquals(c.a, [1]);

    ClosedIntArray d = check parseAsType(xml `<r><a>1</a></r>`);
    test:assertEquals(d.a, [1]);
}
