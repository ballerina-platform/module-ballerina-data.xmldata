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

function bothParsers(string input, typedesc<record {}> td) returns [string, string]|error {
    record {}|error a = parseString(input, {}, td);
    record {}|error b = parseAsType(check xml:fromString(input), {}, td);
    return [describeResult(a), describeResult(b)];
}

function describeResult(anydata|error value) returns string =>
    value is error ? "error: " + value.message() : value.toString();

function assertBoth(string input, typedesc<record {}> td, string expected) returns error? {
    [string, string] [a, b] = check bothParsers(input, td);
    test:assertEquals(a, expected, "parseString: " + input);
    test:assertEquals(b, expected, "parseAsType: " + input);
}

function assertBothFail(string input, typedesc<record {}> td) returns error? {
    [string, string] [a, b] = check bothParsers(input, td);
    test:assertTrue(a.startsWith("error: "), "parseString: " + input + " gave " + a);
    test:assertTrue(b.startsWith("error: "), "parseAsType: " + input + " gave " + b);
}

type ArrayOrString record {|
    int[]|string a;
|};

type IntsOrStrings record {|
    int[]|string[] v;
|};

@test:Config {groups: ["unionSemantics"]}
function testRepeatedElementsChooseOneMember() returns error? {
    check assertBothFail("<r><a>z</a><a>2</a></r>", ArrayOrString);
    check assertBoth("<r><a>1</a><a>2</a></r>", ArrayOrString, "{\"a\":[1,2]}");
    check assertBoth("<r><a>z</a></r>", ArrayOrString, "{\"a\":\"z\"}");
    check assertBoth("<r><a>1</a></r>", ArrayOrString, "{\"a\":[1]}");

    check assertBoth("<r><v>1</v><v>x</v></r>", IntsOrStrings, "{\"v\":[\"1\",\"x\"]}");
    check assertBoth("<r><v>x</v><v>1</v></r>", IntsOrStrings, "{\"v\":[\"x\",\"1\"]}");
    check assertBoth("<r><v>1</v><v>2</v></r>", IntsOrStrings, "{\"v\":[1,2]}");
}

type NilZero record {|
    int[0]? a;
|};

type ZeroOrInt record {|
    int[0]|int a;
|};

type ZeroOrBool record {|
    int[0]|boolean a;
|};

type OneOrTwo record {|
    int[1]|string[2] a;
|};

@test:Config {groups: ["unionSemantics"]}
function testZeroLengthAndClosedArrayMembers() returns error? {
    check assertBoth("<r><a>5</a></r>", NilZero, "{\"a\":[]}");
    check assertBoth("<r><a>5</a></r>", ZeroOrInt, "{\"a\":5}");
    check assertBoth("<r><a>x</a></r>", ZeroOrBool, "{\"a\":[]}");
    check assertBoth("<r><a>true</a></r>", ZeroOrBool, "{\"a\":true}");
    check assertBoth("<r><a>1</a><a>2</a></r>", OneOrTwo, "{\"a\":[\"1\",\"2\"]}");
    check assertBoth("<r><a>1</a></r>", OneOrTwo, "{\"a\":[1]}");
    check assertBoth("<r><a>1</a><a>2</a><a>3</a></r>", OneOrTwo, "{\"a\":[1]}");

    NilZero|error e = parseAsType(xml `<r><a>5</a></r>`, {allowDataProjection: false});
    test:assertTrue(e is Error);
    NilZero|error f = parseString("<r><a>5</a></r>", {allowDataProjection: false});
    test:assertTrue(f is Error);
}

type Inner record {|
    int b;
|};

type RecordOrInts record {|
    Inner|int[] a;
|};

type ScalarOrRecord record {|
    int|Inner a;
    int b?;
|};

@test:Config {groups: ["unionSemantics"]}
function testRecordAndScalarMembers() returns error? {
    check assertBoth("<r><a>1</a><a>2</a></r>", RecordOrInts, "{\"a\":[1,2]}");
    check assertBoth("<r><a><b>1</b></a></r>", RecordOrInts, "{\"a\":{\"b\":1}}");
    check assertBothFail("<r><a><b>1</b></a><a><b>2</b></a></r>", RecordOrInts);

    check assertBoth("<r><a><b>5</b></a></r>", ScalarOrRecord, "{\"a\":{\"b\":5}}");
    check assertBoth("<r><a>5</a><b>6</b></r>", ScalarOrRecord, "{\"a\":5,\"b\":6}");
}

type UnionRest record {|
    int|string...;
|};

@test:Config {groups: ["unionSemantics"]}
function testUnionRestKeepsEarlierValue() returns error? {
    check assertBoth("<r><a>1</a><b>x</b></r>", UnionRest, "{\"a\":1,\"b\":\"x\"}");
    check assertBothFail("<r><a>1</a><a>x</a></r>", UnionRest);
}

type ClosedOrOpen record {|
    int[2]|string[] a;
|};

type NilableClosed record {|
    int[2]? a;
|};

type JsonOrRecord record {|
    json|Inner a;
|};

type NilableStringP record {|
    string? p;
|};

type PlainText record {|
    string p;
|};

type OptionalUnionBeforeField record {|
    int[]|string[] a?;
    int b;
|};

@test:Config {groups: ["unionSemantics"]}
function testChosenMemberKeptForLaterElements() returns error? {
    check assertBoth("<r><a>1</a><a>2</a></r>", ClosedOrOpen, "{\"a\":[1,2]}");
    check assertBoth("<r><a>1</a><a>2</a><a>3</a></r>", ClosedOrOpen, "{\"a\":[\"1\",\"2\",\"3\"]}");
    check assertBoth("<r><a>1</a><a>2</a></r>", NilableClosed, "{\"a\":[1,2]}");
    check assertBoth("<r><a>5</a><a>6</a></r>", NilZero, "{\"a\":[]}");
    check assertBoth("<r><a>1</a><a>2</a><a>3</a><a>4</a></r>", OneOrTwo, "{\"a\":[1]}");
    check assertBoth("<r><a>1</a><a>2</a></r>", JsonOrRecord, "{\"a\":[1,2]}");
    check assertBoth("<r><a>1</a><b>2</b><a>x</a></r>", OptionalUnionBeforeField, "{\"a\":[\"1\",\"x\"],\"b\":2}");
}

@test:Config {groups: ["unionSemantics"]}
function testNilableScalarWithChildElements() returns error? {
    string input = "<r><p>hello <b>x</b></p></r>";
    [string, string] [plainString, plainTree] = check bothParsers(input, PlainText);
    [string, string] [nilableString, nilableTree] = check bothParsers(input, NilableStringP);
    test:assertEquals(nilableString, plainString);
    test:assertEquals(nilableTree, plainTree);
}

@test:Config {groups: ["unionSemantics"]}
function testEmptyElementForRecordOrSingletonUnion() returns error? {
    check assertBothFail("<r><p/></r>", SingletonUnionHolder);
    check assertBoth("<r><p>none</p></r>", SingletonUnionHolder, "{\"p\":\"none\"}");
}

type OptionalScalarUnion record {|
    int|string a?;
|};

type OptionalNilableInt record {|
    int? a?;
|};

@test:Config {groups: ["unionSemantics"]}
function testEmptyElementForOptionalScalarUnion() returns error? {
    check assertBoth("<r><a/></r>", OptionalScalarUnion, "{}");
    check assertBoth("<r><a/></r>", OptionalNilableInt, "{}");
    check assertBoth("<r><a>x</a></r>", OptionalScalarUnion, "{\"a\":\"x\"}");
    check assertBoth("<r><a>5</a></r>", OptionalNilableInt, "{\"a\":5}");
}

type ArrayOrStringRest record {|
    int[]|string...;
|};

type ArrayOrStringMap record {|
    map<int[]|string> m;
|};

@test:Config {groups: ["unionSemantics"]}
function testArrayOrScalarRestAndMapUnionsKeepStreaming() returns error? {
    ArrayOrStringRest|error a = parseString("<r><a>1</a></r>");
    test:assertEquals(a, {a: "1"});
    ArrayOrStringRest|error b = parseString("<r><a>z</a><a>2</a></r>");
    test:assertTrue(b is Error);
    ArrayOrStringMap|error c = parseString("<r><m><a>1</a></m></r>");
    test:assertEquals(c, {m: {a: "1"}});
}

type ScalarUnionArrayOrRecord record {|
    (int|string)[]|Inner a;
    int b?;
|};

@test:Config {groups: ["unionSemantics"]}
function testArrayOfScalarUnionDoesNotTakeChildElements() returns error? {
    check assertBoth("<r><a><b>5</b></a></r>", ScalarUnionArrayOrRecord, "{\"a\":{\"b\":5}}");
    check assertBoth("<r><a>1</a><a>x</a></r>", ScalarUnionArrayOrRecord, "{\"a\":[1,\"x\"]}");
}

type ArraysWithTextField record {|
    int[]|string[] a;
    string b?;
|};

@test:Config {groups: ["unionSemantics"]}
function testChildElementsOfSimpleMembersDropped() returns error? {
    check assertBoth("<r><a>1<b>y</b></a><a>x</a></r>", ArraysWithTextField, "{\"a\":[\"1\",\"x\"]}");
    check assertBoth("<r><a>1<b>y</b></a><a>2</a></r>", ArraysWithTextField, "{\"a\":[1,2]}");
    check assertBoth("<r><a>1<b>y</b></a><a>x<b>z</b></a></r>", ArraysWithTextField, "{\"a\":[\"1\",\"x\"]}");
}

type FitInner record {|
    int b;
|};

type ClosedOrSingleFit record {|
    FitInner[2]|FitInner a;
|};

type ClosedOrOpenFit record {|
    FitInner[2]|FitInner[] a;
|};

// A closed array member that ends with an empty slot gives way to the next member that holds the elements read.
@test:Config {groups: ["unionSemantics"]}
function testShortClosedArrayMemberGivesWayToMemberThatFits() returns error? {
    string one = "<R><a><b>1</b></a></R>";
    ClosedOrSingleFit a = check parseString(one);
    test:assertEquals(a, {a: {b: 1}});
    ClosedOrSingleFit b = check parseAsType(check xml:fromString(one));
    test:assertEquals(b, {a: {b: 1}});
    ClosedOrOpenFit c = check parseString(one);
    test:assertEquals(c, {a: [{b: 1}]});
    ClosedOrOpenFit d = check parseAsType(check xml:fromString(one));
    test:assertEquals(d, {a: [{b: 1}]});

    ClosedOrOpenFit e = check parseString("<R><a><b>1</b></a><a><b>2</b></a></R>");
    test:assertEquals(e, {a: [{b: 1}, {b: 2}]});
    test:assertTrue((<any>e.a) is FitInner[2]);
}

type FitWithSibling record {|
    (int|string)[2]|int a;
    string[] b?;
|};

type FitNilableSingleton record {|
    ("x"|"y"|())[2]|string a;
|};

@test:Config {groups: ["unionSemantics"]}
function testMemberThatFitsDropsChildElements() returns error? {
    // A simple member reads only the element's own text, so <b> stays out of the record.
    FitWithSibling a = check parseAsType(xml `<r><a>1<b>y</b></a></r>`);
    test:assertEquals(a, {a: 1});

    // () is a valid member of the closed array, so the first member is kept.
    FitNilableSingleton b = check parseAsType(xml `<R><a>x</a></R>`);
    test:assertEquals(b.a, ["x", ()]);
}

type NilableClosedOfUnion record {|
    (int|FitInner)[2]? a;
|};

// T[N]? streams in parseString; both parsers give the same values.
@test:Config {groups: ["unionSemantics"]}
function testNilableClosedArrayInBothParsers() returns error? {
    check assertBoth("<r><a>1</a></r>", NilableClosed, "{\"a\":[1,0]}");
    check assertBoth("<r><a>1</a><a>2</a><a>3</a></r>", NilableClosed, "{\"a\":[1,2]}");
    NilableClosedOfUnion|error c = parseString("<r><a><b>1</b></a></r>");
    test:assertEquals((<error>c).message(), "array size is not compatible with the expected size");
    NilableClosedOfUnion|error d = parseAsType(xml `<r><a><b>1</b></a></r>`);
    test:assertEquals((<error>d).message(), "array size is not compatible with the expected size");
    NilableClosed|error a = parseString("<r><a>1</a><a>2</a><a>3</a></r>", {allowDataProjection: false});
    test:assertTrue(a is Error);
    NilableClosed|error b = parseAsType(xml `<r><a>1</a><a>2</a><a>3</a></r>`, {allowDataProjection: false});
    test:assertTrue(b is Error);
}

type TextFallbackInner record {|
    string c;
|};

type TextFallbackSibling record {|
    TextFallbackInner|string a;
    string b?;
|};

type TextFallbackArray record {|
    TextFallbackInner[]|string[] a;
|};

// The string member is a last resort for an element with text, and the dropped child elements stay out of the
// enclosing record.
@test:Config {groups: ["unionSemantics"]}
function testTextMemberFallbackDropsChildElements() returns error? {
    TextFallbackSibling a = check parseAsType(xml `<r><a>hello<b>x</b></a></r>`);
    test:assertEquals(a, {a: "hello"});
    TextFallbackSibling b = check parseAsType(xml `<r><a>hello<b>x</b></a><b>y</b></r>`);
    test:assertEquals(b, {a: "hello", b: "y"});
    TextFallbackArray c = check parseAsType(xml `<r><a>t1<x/></a><a>t2<y/></a></r>`);
    test:assertEquals(c, {a: ["t1", "t2"]});
    // No member holds both: the first element has no c, and the second has no text.
    TextFallbackArray|error d = parseAsType(xml `<r><a>t1<x/></a><a><c>v</c></a></r>`);
    test:assertTrue(d is Error);
}

@test:Config {groups: ["unionSemantics"]}
function testTextMemberFallbackNeedsProjection() {
    TextFallbackSibling|error a = parseAsType(xml `<r><a>hello<b>x</b></a></r>`, {allowDataProjection: false});
    test:assertTrue(a is Error);
}

type SequenceWithUnionPair record {|
    @Sequence {minOccurs: 1, maxOccurs: 1}
    UnionPairSequence seq;
    string tail;
|};

type UnionPairSequence record {|
    @SequenceOrder {value: 1}
    TeamMember[2]|TeamMember p;
    @SequenceOrder {value: 2}
    string q;
|};

// A model group settles its union fields before it closes, as a record does.
@test:Config {groups: ["unionSemantics"]}
function testUnionFieldInModelGroupGoesToMemberThatFits() returns error? {
    string input = "<r><p><name>x</name></p><q>a</q><tail>t</tail></r>";
    SequenceWithUnionPair a = check parseString(input);
    SequenceWithUnionPair b = check parseAsType(check xml:fromString(input));
    test:assertEquals(a, {seq: {p: {name: "x"}, q: "a"}, tail: "t"});
    test:assertEquals(b, a);
}

type ProjectedPairOrFlag record {|
    TeamMember[1]|boolean a;
|};

// An element past a full closed array member is read as for a closed array field: an invalid record fails wherever
// it is, and a simple value or an element with child elements past a full `int[1]` is dropped.
@test:Config {groups: ["unionSemantics"]}
function testElementsPastProjectedMemberAreConverted() returns error? {
    ProjectedPairOrFlag a = check parseAsType(xml `<r><a><name>x</name></a><a><name>y</name></a></r>`);
    test:assertEquals(a, {a: [{name: "x"}]});
    foreach xml input in [xml `<r><a><name>x</name></a><a><c/></a></r>`,
            xml `<r><a><name>x</name></a><a><name>y</name></a><a><c/></a></r>`] {
        ProjectedPairOrFlag|error b = parseAsType(input);
        test:assertTrue(b is Error);
        ProjectedPairOrFlag|error c = parseString(input.toString());
        test:assertTrue(c is Error);
    }
}

type ProjectedIntsOrRecord record {|
    int[1]|TeamMember a;
|};

@test:Config {groups: ["unionSemantics"]}
function testElementsPastProjectedSimpleArrayAreDropped() returns error? {
    foreach string input in ["<r><a>1</a><a>2</a><a><x/></a></r>", "<r><a>1</a><a>2</a><a>x</a></r>"] {
        ProjectedIntsOrRecord a = check parseAsType(check xml:fromString(input));
        test:assertEquals(a, {a: [1]});
        ProjectedIntsOrRecord b = check parseString(input);
        test:assertEquals(b, {a: [1]});
    }
}

type ProjectedIntsWithSibling record {|
    int[1]|TeamMember a;
    string b?;
|};

type ChoiceWithUnionPair record {|
    @Choice {minOccurs: 1, maxOccurs: 1}
    UnionPairChoice choice;
    string tail;
|};

type UnionPairChoice record {|
    TeamMember[2]|TeamMember p?;
    string q?;
|};

type RepeatedSequenceWithUnionPair record {|
    @Sequence {minOccurs: 1, maxOccurs: 2}
    UnionPairSequence[] seq;
    string tail;
|};

@test:Config {groups: ["unionSemantics"]}
function testChildElementsPastProjectedSimpleArrayStayOut() returns error? {
    string input = "<r><a>1</a><a>2</a><a><b>v</b></a></r>";
    ProjectedIntsWithSibling a = check parseAsType(check xml:fromString(input));
    test:assertEquals(a, {a: [1]});
    ProjectedIntsWithSibling b = check parseString(input);
    test:assertEquals(b, {a: [1]});
}

@test:Config {groups: ["unionSemantics"]}
function testUnionFieldInChoiceAndRepeatedSequence() returns error? {
    string choiceInput = "<r><p><name>x</name></p><tail>t</tail></r>";
    ChoiceWithUnionPair a = check parseString(choiceInput);
    test:assertEquals(a, {choice: {p: {name: "x"}}, tail: "t"});
    ChoiceWithUnionPair b = check parseAsType(check xml:fromString(choiceInput));
    test:assertEquals(b, a);

    string sequenceInput = "<r><p><name>x</name></p><q>a</q><p><name>y</name></p><q>b</q><tail>t</tail></r>";
    RepeatedSequenceWithUnionPair c = check parseString(sequenceInput);
    test:assertEquals(c, {seq: [{p: {name: "x"}, q: "a"}, {p: {name: "y"}, q: "b"}], tail: "t"});
    RepeatedSequenceWithUnionPair d = check parseAsType(check xml:fromString(sequenceInput));
    test:assertEquals(d, c);
}
