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

type NilableText record {|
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
    [string, string] [nilableString, nilableTree] = check bothParsers(input, NilableText);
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
function testMixedContentKeptWhenLaterMemberChosen() returns error? {
    check assertBoth("<r><a>1<b>y</b></a><a>x</a></r>", ArraysWithTextField, "{\"a\":[\"1\",\"x\"],\"b\":\"y\"}");
    check assertBoth("<r><a>1<b>y</b></a><a>2</a></r>", ArraysWithTextField, "{\"a\":[1,2],\"b\":\"y\"}");
    check assertBothFail("<r><a>1<b>y</b></a><a>x<b>z</b></a></r>", ArraysWithTextField);
}
