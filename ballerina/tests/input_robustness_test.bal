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
type EmptyRecord record {};

type SingleValue record {|
    string v;
|};

@test:Config {groups: ["inputRobustness"]}
function testMalformedUtf8() {
    byte[][] inputs = [
        [...("<r><v>".toBytes()), 0xE9, ...("</v></r>".toBytes())],
        [...("<r><!--".toBytes()), 0xE9, ...("--><v>x</v></r>".toBytes())],
        [...("<r><?p ".toBytes()), 0xE9, ...("?><v>x</v></r>".toBytes())],
        [...("<r><v>x</v>".toBytes()), 0xFF, ...("</r>".toBytes())]
    ];
    foreach byte[] input in inputs {
        SingleValue|error a = parseBytes(input);
        test:assertTrue(a is Error, a is error ? a.message() : a.toString());
        test:assertTrue((<error>a).message().startsWith("failed to parse xml"));

        stream<byte[], error?> s = [input].toStream();
        SingleValue|error b = parseStream(s);
        test:assertTrue(b is Error, b is error ? b.message() : b.toString());
    }

    SingleValue|error c = parseBytes("<r><v>é</v></r>".toBytes());
    test:assertEquals(c, {v: "é"});
}

type NonCharItem record {|
    string id;
    string a?;
|};

type NonCharDoc record {|
    NonCharItem r;
|};

@test:Config {groups: ["inputRobustness"]}
function testNoncharactersRejected() {
    string[] inputs = [
        "<t><r><id>x\u{FFFE}</id></r></t>",
        "<t><r a='\u{FFFF}'><id>x</id></r></t>",
        "<!--\u{FFFE}--><t><r><id>x</id></r></t>",
        "<?p \u{FFFF}?><t><r><id>x</id></r></t>"
    ];
    foreach string input in inputs {
        NonCharDoc|error d = parseString(input);
        test:assertTrue(d is Error, d is error ? d.message() : d.toString());
        test:assertTrue((<error>d).message().startsWith("failed to parse xml"));
    }
}

function entityExpansionDocument() returns string {
    string a0 = "";
    foreach int _ in 0 ..< 1000 {
        a0 += "a";
    }
    string doc = "<!DOCTYPE t [<!ENTITY a0 \"" + a0 + "\">";
    foreach int i in 1 ... 4 {
        string refs = "";
        foreach int _ in 0 ..< 10 {
            refs += "&a" + (i - 1).toString() + ";";
        }
        doc += "<!ENTITY a" + i.toString() + " \"" + refs + "\">";
    }
    doc += "<!ATTLIST r a CDATA \"&a4;\">]><t>";
    foreach int _ in 0 ..< 2000 {
        doc += "<r/>";
    }
    return doc + "</t>";
}

type ExpandedRecords record {|
    record {|string a?;|}[] r;
|};

type ExpandedUnion record {|
    record {|string a?;|}[]|record {|int n;|} r;
|};

@test:Config {groups: ["inputRobustness"]}
function testEntityExpansionLimit() {
    string doc = entityExpansionDocument();
    ExpandedRecords|error a = trap parseString(doc);
    test:assertTrue(a is Error, a is error ? a.message() : "converted");
    test:assertTrue((<error>a).message().includes("expansion limit"), (<error>a).message());

    ExpandedUnion|error b = trap parseString(doc);
    test:assertTrue(b is Error, b is error ? b.message() : "converted");
    test:assertTrue((<error>b).message().includes("expansion limit"), (<error>b).message());

    string small = "<!DOCTYPE t [<!ENTITY e \"hello\">]><t><r a=\"&e;\"/></t>";
    ExpandedRecords|error c = parseString(small);
    test:assertEquals(c, {r: [{a: "hello"}]});
}

function nestedXmlValue(int depth) returns xml {
    xml element = xml:createElement("a");
    foreach int _ in 1 ..< depth {
        element = xml:createElement("a", {}, element);
    }
    return element;
}

@test:Config {groups: ["inputRobustness"]}
function testParseAsTypeDepthLimit() {
    record {}|error a = parseAsType(nestedXmlValue(1001));
    test:assertTrue(a is Error);
    test:assertEquals((<error>a).message(), "failed to parse xml: Maximum Element Depth limit (1000) Exceeded");

    record {}|error b = parseAsType(nestedXmlValue(5000));
    test:assertTrue(b is Error);
    test:assertEquals((<error>b).message(), "failed to parse xml: Maximum Element Depth limit (1000) Exceeded");

    record {}|error c = parseAsType(nestedXmlValue(100));
    test:assertFalse(c is error, c is error ? c.message() : "");
}

class Blocks {
    string[] blocks;
    int i = 0;

    isolated function init(string[] blocks) {
        self.blocks = blocks.clone();
    }

    public isolated function next() returns record {|byte[] value;|}|error? {
        lock {
            if self.i == self.blocks.length() {
                return ();
            }
            string block = self.blocks[self.i];
            self.i += 1;
            if block == "FAIL" {
                return error("source failed");
            }
            return {value: block.toBytes()};
        }
    }
}

type StreamPerson record {|
    string name;
    int age;
|};

function parseBlocks(string[] blocks) returns StreamPerson|error {
    stream<byte[], error?> s = new (new Blocks(blocks));
    return parseStream(s);
}

@test:Config {groups: ["inputRobustness"]}
function testParseStreamSourceError() {
    foreach string[] blocks in [["<p><name>A</name><age>1</age></p>", "FAIL"], ["<p><name>A</name>", "FAIL"],
            ["FAIL"]] {
        StreamPerson|error p = parseBlocks(blocks);
        test:assertTrue(p is Error, p is error ? p.message() : p.toString());
        error e = <error>p;
        test:assertEquals(e.message(), "failed to read the source stream: source failed");
        error? cause = e.cause();
        test:assertTrue(cause is error);
        test:assertEquals((<error>cause).message(), "source failed");
    }

    StreamPerson|error ok = parseBlocks(["<p><name>A</name>", "<age>1</age></p>"]);
    test:assertEquals(ok, {name: "A", age: 1});
}

@test:Config {groups: ["inputRobustness"]}
function testUnresolvedEntityReference() {
    string doc = "<!DOCTYPE x [<!ENTITY e SYSTEM 'file:///etc/passwd'>]><x><v>abc&e;def</v></x>";
    SingleValue|error a = parseString(doc);
    test:assertTrue(a is Error, a is error ? a.message() : a.toString());

    record {|string v;|}|record {|int w;|}|error b = parseString(doc);
    test:assertTrue(b is Error, b is error ? b.message() : b.toString());
}

@test:Config {groups: ["inputRobustness"]}
function testDtdWithElementOnlyContent() {
    string doc = "<!DOCTYPE r [<!ELEMENT r (v)><!ELEMENT v (#PCDATA)>]><r>\n  <v>x</v>\n</r>";
    SingleValue|error a = parseString(doc);
    test:assertEquals(a, {v: "x"});
}

@test:Config {groups: ["inputRobustness"]}
function testManyAttributeDefaultsWithinLimit() {
    string doc = "<!DOCTYPE t [<!ATTLIST r a CDATA \"available-for-purchase\">]><t>";
    string items = "";
    foreach int _ in 0 ..< 1000 {
        items += "<r/>";
    }
    record {|record {|string a;|}[] r;|}|error a = parseString(doc + items + "</t>");
    test:assertFalse(a is error, a is error ? a.message() : "");
}

@test:Config {groups: ["inputRobustness"]}
function testUtf8ByteOrderMark() {
    byte[] input = [0xEF, 0xBB, 0xBF, ...("<r><v>x</v></r>".toBytes())];
    SingleValue|error a = parseBytes(input);
    test:assertEquals(a, {v: "x"});

    SingleValue|error b = parseStream([input].toStream());
    test:assertEquals(b, {v: "x"});

    SingleValue|error c = parseString("\u{FEFF}<r><v>x</v></r>");
    test:assertEquals(c, {v: "x"});

    record {|string v;|}|record {|int w;|}|error d = parseBytes(input);
    test:assertEquals(d, {v: "x"});
}

@test:Config {groups: ["inputRobustness"]}
function testParseStreamManyEmptyBlocks() {
    byte[][] blocks = [];
    foreach int _ in 0 ..< 100000 {
        blocks.push([]);
    }
    blocks.push("<r><v>x</v></r>".toBytes());
    SingleValue|error a = parseStream(blocks.toStream());
    test:assertEquals(a, {v: "x"});
}

@test:Config {groups: ["inputRobustness"]}
function testValidateDepthLimit() {
    Error? a = validate(nestedXmlValue(1001), EmptyRecord);
    test:assertTrue(a is Error);
    test:assertTrue((<Error>a).message().includes("Maximum Element Depth limit (1000) Exceeded"));

    Error? b = validate(nestedXmlValue(2000), EmptyRecord);
    test:assertTrue(b is Error);
    test:assertTrue((<Error>b).message().includes("Maximum Element Depth limit (1000) Exceeded"));
}
