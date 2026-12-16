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

type PersonWithName record {|
    string name;
|};

type UnionOfRecordsField record {|
    record {|int a;|}|record {|string b;|} r;
|};

@test:Config {groups: ["parseErrors"]}
function testMalformedXmlWithUnionTarget() {
    UnionOfRecordsField|error plain = trap parseString("<r><r><a>1</a></r>");
    assertParseError(plain);

    UnionOfRecordsField|error bytes = trap parseBytes("<r><r><a>1</a></r>".toBytes());
    assertParseError(bytes);

    UnionOfRecordsField|error streamed = trap parseStream(["<r><r>".toBytes(), "<a>1</a></r>".toBytes()].toStream());
    assertParseError(streamed);
}

function assertParseError(anydata|error result) {
    test:assertTrue(result is Error);
    string message = (<error>result).message();
    test:assertTrue(message.startsWith("failed to parse xml: "), message);
    test:assertFalse(message.startsWith("failed to parse xml: failed to parse xml"), message);
}

@test:Config {groups: ["parseErrors"]}
function testMalformedXmlWithoutUnionTarget() {
    PersonWithName|error p = trap parseString("<p><name>x</p>");
    assertParseError(p);
}

function nestedElements(int depth) returns string {
    string open = "";
    string close = "";
    foreach int _ in 0 ..< depth {
        open += "<a>";
        close += "</a>";
    }
    return open + close;
}

@test:Config {groups: ["parseErrors"]}
function testElementDepthLimitWithUnionTarget() {
    record {|int|string|record {} a?;|}|error result = trap parseString(nestedElements(1001));
    assertParseError(result);
    test:assertTrue((<error>result).message().includes("Maximum Element Depth limit (1000) Exceeded"),
            (<error>result).message());
}

type ZeroLengthRest record {|
    int x;
    int[0]...;
|};

type FixedLengthRest record {|
    int x;
    int[1]...;
|};

@test:Config {groups: ["parseErrors"]}
function testFixedLengthArrayRestFieldWithExtraElements() {
    ZeroLengthRest|error r1 = trap parseString("<r><x>1</x><y>2</y></r>");
    test:assertEquals(r1, {x: 1, "y": []});

    FixedLengthRest|error r2 = trap parseString("<r><x>1</x><y>2</y><y>3</y></r>");
    test:assertEquals(r2, {x: 1, "y": [2]});

    ZeroLengthRest|error r3 = trap parseString("<r><x>1</x><y>2</y></r>", {allowDataProjection: false});
    test:assertTrue(r3 is Error);
    test:assertEquals((<error>r3).message(), "array size is not compatible with the expected size");

    FixedLengthRest|error r4 = trap parseString("<r><x>1</x><y>2</y><y>3</y></r>", {allowDataProjection: false});
    test:assertTrue(r4 is Error);
    test:assertEquals((<error>r4).message(), "array size is not compatible with the expected size");
}

@test:Config {groups: ["parseErrors"]}
function testFixedLengthArrayRestFieldDoesNotConvertExtraElements() {
    FixedLengthRest|error r1 = trap parseString("<r><x>1</x><y>2</y><y>bad</y></r>");
    test:assertEquals(r1, {x: 1, "y": [2]});

    ZeroLengthRest|error r2 = trap parseString("<r><x>1</x><y>bad</y></r>");
    test:assertEquals(r2, {x: 1, "y": []});

    FixedLengthRest|error r3 = trap parseString("<r><x>1</x><y>2</y><y>bad</y></r>", {allowDataProjection: false});
    test:assertTrue(r3 is Error);
    test:assertEquals((<error>r3).message(), "array size is not compatible with the expected size");
}

type JsonFixedLengthRest record {|
    int x;
    json[1]...;
|};

// https://github.com/ballerina-platform/ballerina-library/issues/10027
@test:Config {groups: ["parseErrors"], enable: false}
function testFixedLengthJsonRestField() {
    JsonFixedLengthRest|error result = parseString("<r><x>1</x><y><a>1</a></y></r>");
    test:assertEquals(result, {x: 1, "y": [{a: 1}]});
}

@test:Config {groups: ["parseErrors"]}
function testModuleErrorIsNotWrapped() {
    PersonWithName|error result = parseString("<p><name>x</name><age>1</age></p>", {allowDataProjection: false});
    test:assertTrue(result is Error);
    test:assertEquals((<error>result).message(), "undefined field 'age' in record 'data.xmldata:PersonWithName'");
    test:assertTrue((<error>result).cause() is ());
}

type AnydataFieldThenStrict record {|
    anydata x;
|};

type JsonFieldThenStrict record {|
    json x;
|};

type MapFieldThenStrict record {|
    map<anydata> x;
|};

// https://github.com/ballerina-platform/ballerina-library/issues/10048
@test:Config {groups: ["parseErrors"]}
function testRecordNameInErrorAfterMappingField() {
    AnydataFieldThenStrict|error r1 = parseString("<R><x>1</x><bad/></R>", {allowDataProjection: false});
    test:assertTrue(r1 is Error);
    test:assertEquals((<error>r1).message(),
            "undefined field 'bad' in record 'data.xmldata:AnydataFieldThenStrict'");

    JsonFieldThenStrict|error r2 = parseString("<R><x>1</x><bad/></R>", {allowDataProjection: false});
    test:assertTrue(r2 is Error);
    test:assertEquals((<error>r2).message(),
            "undefined field 'bad' in record 'data.xmldata:JsonFieldThenStrict'");

    MapFieldThenStrict|error r3 = parseString("<R><x><a>1</a></x><bad/></R>", {allowDataProjection: false});
    test:assertTrue(r3 is Error);
    test:assertEquals((<error>r3).message(),
            "undefined field 'bad' in record 'data.xmldata:MapFieldThenStrict'");

    AnydataFieldThenStrict|error r4 = parseAsType(xml `<R><x>1</x><bad/></R>`, {allowDataProjection: false});
    test:assertTrue(r4 is Error);
    test:assertEquals((<error>r4).message(),
            "undefined field 'bad' in record 'data.xmldata:AnydataFieldThenStrict'");
}
