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

type CharsetName record {|
    string n;
|};

function declared(string encoding, string quote = "\"") returns byte[] =>
        string `<?xml version="1.0" encoding=${quote}${encoding}${quote}?>`.toBytes();

function utf16(string s, boolean littleEndian) returns byte[] {
    byte[] out = [];
    foreach int codePoint in s.toCodePointInts() {
        byte high = <byte>(codePoint >> 8);
        byte low = <byte>(codePoint & 0xFF);
        if littleEndian {
            out.push(low, high);
        } else {
            out.push(high, low);
        }
    }
    return out;
}

function assertParsedFromBytes(byte[] input, string expected) {
    CharsetName|error a = parseBytes(input);
    test:assertEquals(a, {n: expected}, a is error ? a.message() : "");

    // Split the input so that the prolog and the text span several blocks.
    byte[][] blocks = [];
    int i = 0;
    while i < input.length() {
        int end = i + 3 < input.length() ? i + 3 : input.length();
        blocks.push(input.slice(i, end));
        i = end;
    }
    CharsetName|error b = parseStream(blocks.toStream());
    test:assertEquals(b, {n: expected}, b is error ? b.message() : "");
}

function assertBytesParseError(byte[] input, string message) {
    CharsetName|error a = parseBytes(input);
    test:assertTrue(a is Error, a is error ? a.message() : a.toString());
    test:assertTrue((<error>a).message().includes(message), (<error>a).message());

    CharsetName|error b = parseStream([input].toStream());
    test:assertTrue(b is Error, b is error ? b.message() : b.toString());
    test:assertTrue((<error>b).message().includes(message), (<error>b).message());
}

@test:Config {groups: ["charset"]}
function testDeclaredSingleByteEncodings() {
    assertParsedFromBytes([...declared("ISO-8859-1"), ...("<r><n>M".toBytes()), 0xFC, ...("ller</n></r>".toBytes())],
            "Müller");
    assertParsedFromBytes([...declared("iso-8859-1", "'"), ...("<r><n>".toBytes()), 0xE9, ...("</n></r>".toBytes())],
            "é");
    assertParsedFromBytes([...declared("windows-1252"), ...("<r><n>".toBytes()), 0x80, ...("5</n></r>".toBytes())],
            "€5");
    assertParsedFromBytes([...declared("US-ASCII"), ...("<r><n>plain</n></r>".toBytes())], "plain");
}

@test:Config {groups: ["charset"]}
function testUtf16Detection() {
    string doc = "<r><n>Müller €</n></r>";
    assertParsedFromBytes([0xFF, 0xFE, ...utf16(doc, true)], "Müller €");
    assertParsedFromBytes([0xFE, 0xFF, ...utf16(doc, false)], "Müller €");
    string withDeclaration = "<?xml version=\"1.0\" encoding=\"UTF-16\"?>" + doc;
    assertParsedFromBytes(utf16(withDeclaration, true), "Müller €");
    assertParsedFromBytes(utf16(withDeclaration, false), "Müller €");
}

@test:Config {groups: ["charset"]}
function testUtf8IsTheDefault() {
    assertParsedFromBytes("<r><n>Müller</n></r>".toBytes(), "Müller");
    assertParsedFromBytes([...declared("UTF-8"), ...("<r><n>Müller</n></r>".toBytes())], "Müller");
    assertParsedFromBytes([0xEF, 0xBB, 0xBF, ...declared("UTF-8"), ...("<r><n>Müller</n></r>".toBytes())], "Müller");
    // A declared 16-bit encoding cannot apply to bytes that read as ASCII, so they are read as UTF-8.
    assertParsedFromBytes([...declared("UTF-16"), ...("<r><n>Müller</n></r>".toBytes())], "Müller");
    // The encoding of a string is already decoded, so a declaration in it is not used.
    CharsetName|error s = parseString(string `<?xml version="1.0" encoding="ISO-8859-1"?><r><n>Müller</n></r>`);
    test:assertEquals(s, {n: "Müller"});
}

@test:Config {groups: ["charset"]}
function testInvalidBytesForTheDetectedEncoding() {
    assertBytesParseError([...("<r><n>".toBytes()), 0xFC, ...("</n></r>".toBytes())],
            "Invalid byte sequence for the UTF-8 encoding");
    assertBytesParseError([...declared("UTF-8"), ...("<r><n>".toBytes()), 0xFC, ...("</n></r>".toBytes())],
            "Invalid byte sequence for the UTF-8 encoding");
    assertBytesParseError([...declared("windows-1252"), ...("<r><n>".toBytes()), 0x81, ...("</n></r>".toBytes())],
            "Invalid byte sequence for the windows-1252 encoding");
    assertBytesParseError([...declared("US-ASCII"), ...("<r><n>".toBytes()), 0xE9, ...("</n></r>".toBytes())],
            "Invalid byte sequence for the US-ASCII encoding");
}

@test:Config {groups: ["charset"]}
function testUnsupportedEncoding() {
    assertBytesParseError([...declared("X-NO-SUCH-CHARSET"), ...("<r><n>x</n></r>".toBytes())],
            "Unsupported encoding 'X-NO-SUCH-CHARSET'");
}

function utf32(string s, boolean littleEndian) returns byte[] {
    byte[] out = [];
    foreach int codePoint in s.toCodePointInts() {
        byte[] bigEndian = [<byte>(codePoint >> 24), <byte>((codePoint >> 16) & 0xFF),
            <byte>((codePoint >> 8) & 0xFF), <byte>(codePoint & 0xFF)];
        if littleEndian {
            out.push(...bigEndian.reverse());
        } else {
            out.push(...bigEndian);
        }
    }
    return out;
}

@test:Config {groups: ["charset"]}
function testUtf32Detection() {
    string doc = "<r><n>Müller €</n></r>";
    assertParsedFromBytes([0xFF, 0xFE, 0x00, 0x00, ...utf32(doc, true)], "Müller €");
    assertParsedFromBytes([0x00, 0x00, 0xFE, 0xFF, ...utf32(doc, false)], "Müller €");
    assertParsedFromBytes(utf32(doc, true), "Müller €");
    assertParsedFromBytes(utf32(doc, false), "Müller €");
}

@test:Config {groups: ["charset"]}
function testDecodeOnlyDeclaredEncoding() {
    assertParsedFromBytes([...declared("ISO-2022-CN"), ...("<r><n>x</n></r>".toBytes())], "x");
}

@test:Config {groups: ["charset"]}
function testSourceErrorWinsOverEncodingError() {
    stream<byte[], error?> s = new stream<byte[], error?>(new FailingAfterProlog());
    CharsetName|error a = parseStream(s);
    test:assertTrue(a is Error, a is error ? a.message() : a.toString());
    test:assertTrue((<error>a).message().includes("connection reset"), (<error>a).message());
}

isolated class FailingAfterProlog {
    private boolean sent = false;

    public isolated function next() returns record {|byte[] value;|}|error? {
        lock {
            if self.sent {
                return error("connection reset");
            }
            self.sent = true;
        }
        return {value: string `<?xml version="1.0" encoding="X-NO-SUCH-CHARSET"?>`.toBytes()};
    }
}

@test:Config {groups: ["charset"]}
function testDeclaredEncodingWinsOverUtf8Bytes() {
    assertParsedFromBytes([...declared("ISO-8859-1"), ...("<r><n>Müller</n></r>".toBytes())], "MÃ¼ller");
}
