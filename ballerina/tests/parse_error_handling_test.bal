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
