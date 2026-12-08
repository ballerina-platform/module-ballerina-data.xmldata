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

@test:Config {groups: ["restProjection"]}
function testNilableRestType() {
    xml input = xml `<root><foo>5</foo><bar>10</bar><baz/></root>`;
    record {|int?...;|}|error a = parseAsType(input);
    test:assertEquals(a, {foo: 5, bar: 10, baz: ()});

    record {|int?...;|}|error b = parseString(input.toString());
    test:assertEquals(b, {foo: 5, bar: 10, baz: ()});
}

type RestMember record {|
    int foo;
    string bar;
|};

type RecordRest record {|
    RestMember...;
|};

@test:Config {groups: ["restProjection"]}
function testRecordRestType() {
    xml input = xml `<root><v1><foo>5</foo><bar>10</bar></v1></root>`;
    RecordRest|error a = parseAsType(input);
    test:assertEquals(a, {v1: {foo: 5, bar: "10"}});

    RecordRest|error b = parseString(input.toString());
    test:assertEquals(b, {v1: {foo: 5, bar: "10"}});
}

type SelfNamedRestItem record {|
    string item?;
    string name;
|};

type SelfNamedRestItems record {|
    SelfNamedRestItem...;
|};

@test:Config {groups: ["restProjection"]}
function testRecordRestTypeWithChildNamedAsElement() {
    SelfNamedRestItems|error a = parseAsType(xml `<r><item><item>text</item><name>x</name></item></r>`);
    test:assertEquals(a, {item: {item: "text", name: "x"}});
}

type ContentWithOpenRest record {
    string \#content;
    int|decimal a1;
};

type OpenBook record {
    string title;
};

// Undeclared attributes stay out of rest fields until ballerina-platform/ballerina-library#6925 is resolved.
@test:Config {groups: ["restProjection"]}
function testUndeclaredAttributesNotAddedToRest() returns error? {
    xml content = xml `<A a1="2024" a2="3.14">Sample Text</A>`;
    ContentWithOpenRest|error a = parseAsType(content);
    test:assertEquals(a, {"#content": "Sample Text", a1: 2024});
    ContentWithOpenRest|error b = parseString(content.toString());
    test:assertEquals(b, {"#content": "Sample Text", a1: 2024});

    string book = string `<book id="1"><title>x</title></book>`;
    OpenBook|error c = parseString(book);
    test:assertEquals(c, {title: "x"});
    OpenBook|error d = parseAsType(check xml:fromString(book));
    test:assertEquals(d, {title: "x"});

    string intRest = string `<A a="2"><b>1</b></A>`;
    record {|int...;|}|error e = parseString(intRest);
    test:assertEquals(e, {"b": 1});
    record {|int...;|}|error f = parseAsType(check xml:fromString(intRest));
    test:assertEquals(f, {"b": 1});

    string undeclaredMessage = "undefined field 'id' in record 'data.xmldata:OpenBook'";
    OpenBook|error g = parseString(book, {allowDataProjection: false});
    test:assertTrue(g is Error);
    test:assertEquals((<error>g).message(), undeclaredMessage);
    OpenBook|error h = parseAsType(check xml:fromString(book), {allowDataProjection: false});
    test:assertTrue(h is Error);
    test:assertEquals((<error>h).message(), undeclaredMessage);

    string undeclaredRootMessage = "undefined field 'a' in record 'data.xmldata:record {| int...; |}'";
    record {|int...;|}|error i = parseString(intRest, {allowDataProjection: false});
    test:assertTrue(i is Error);
    test:assertEquals((<error>i).message(), undeclaredRootMessage);
    record {|int...;|}|error j = parseAsType(check xml:fromString(intRest), {allowDataProjection: false});
    test:assertTrue(j is Error);
    test:assertEquals((<error>j).message(), undeclaredRootMessage);
}

@test:Config {groups: ["restProjection"]}
function testRootContentWithRestType() {
    record {|int...;|}|error a = parseString("<A>42</A>");
    test:assertEquals(a, {"#content": 42});

    record {|int...;|}|error b = parseAsType(xml `<A>42</A>`);
    test:assertEquals(b, {"#content": 42});
}

xml repeatedWithAttributes = xml `<A a="2"><name a="10">1</name><name a="10">2</name></A>`;
xml singleWithAttribute = xml `<A a="2"><name b="10">1</name></A>`;
xml repeatedWithText = xml `<A a="2"><name a="10">a</name><name a="10">2</name></A>`;

@test:Config {groups: ["restProjection"]}
function testRepeatedElementForNonArrayRecordRest() {
    string expectedSuffix = "value for the field 'name' found 'array' value";
    foreach xml input in [repeatedWithAttributes, repeatedWithText] {
        record {|record {}...;|}|error a = parseAsType(input);
        test:assertTrue(a is Error);
        test:assertTrue((<error>a).message().endsWith(expectedSuffix), (<error>a).message());

        record {|record {}...;|}|error b = parseString(input.toString());
        test:assertTrue(b is Error);
        test:assertTrue((<error>b).message().endsWith(expectedSuffix), (<error>b).message());
    }

    record {|record {}...;|}|error c = parseString(singleWithAttribute.toString());
    test:assertEquals(c, {"name": {"#content": 1}});
    record {|record {}...;|}|error d = parseAsType(singleWithAttribute);
    test:assertEquals(d, {"name": {"#content": 1}});
}

@test:Config {groups: ["restProjection"]}
function testContentOfRecordArrayRestMembers() {
    record {|record {}[]...;|}|error a = parseAsType(repeatedWithAttributes);
    test:assertEquals(a, {"name": [{"#content": 1}, {"#content": 2}]});

    record {|record {}[]...;|}|error b = parseString(repeatedWithAttributes.toString());
    test:assertEquals(b, {"name": [{"#content": 1}, {"#content": 2}]});

    record {|record {}[]...;|}|error c = parseString(singleWithAttribute.toString());
    test:assertEquals(c, {"name": [{"#content": 1}]});
    record {|record {}[]...;|}|error d = parseAsType(singleWithAttribute);
    test:assertEquals(d, {"name": [{"#content": 1}]});
}

@test:Config {groups: ["restProjection"]}
function testChildElementsProjectedFromSimpleRest() {
    record {|int...;|}|error a = parseAsType(xml `<A><n><m>1</m></n><k>3</k></A>`);
    test:assertEquals(a, {"k": 3});

    record {|int...;|}|error b = parseString("<A><n><m>1</m></n><k>3</k></A>");
    test:assertEquals(b, {"k": 3});

    record {|int?...;|}|error c = parseString("<r><foo><x>1</x></foo><k>3</k></r>");
    test:assertEquals(c, {"k": 3});

    record {|int...;|}|error d = parseString("<A><n><m>1</m></n></A>", {allowDataProjection: false});
    test:assertTrue(d is Error);

    record {|int...;|}|error e = parseAsType(xml `<A><n><m>1</m></n></A>`, {allowDataProjection: false});
    test:assertTrue(e is Error);

    record {|int...;|}|error f = parseString(string `<A xmlns:x="urn:x"><n xmlns:y="urn:y">1</n></A>`);
    test:assertEquals(f, {"n": 1});

    record {|int...;|}|error g = parseAsType(xml `<A xmlns:x="urn:x"><n xmlns:y="urn:y">1</n></A>`);
    test:assertEquals(g, {"n": 1});
}

type DeclaredNameAndAge record {|
    string name;
    string age;
|};

@test:Config {groups: ["restProjection"]}
function testSimpleRestElementWithAttributes() returns error? {
    string named = string `<A><name lang="en">Bob</name><age>3</age></A>`;
    foreach boolean allowDataProjection in [true, false] {
        SourceOptions options = {allowDataProjection};
        DeclaredNameAndAge|error declared = parseString(named, options);
        test:assertEquals(declared, {name: "Bob", age: "3"});

        record {|string...;|}|error a = parseString(named, options);
        test:assertEquals(a, {"name": "Bob", "age": "3"});
        record {|string...;|}|error b = parseAsType(check xml:fromString(named), options);
        test:assertEquals(b, {"name": "Bob", "age": "3"});

        record {|int...;|}|error c = parseString(string `<A><b x="1">5</b></A>`, options);
        test:assertEquals(c, {"b": 5});
        record {|int...;|}|error d = parseAsType(xml `<A><b x="1">5</b></A>`, options);
        test:assertEquals(d, {"b": 5});

        record {|int[]...;|}|error e = parseString(string `<A><b x="1">5</b><b y="2">6</b></A>`, options);
        test:assertEquals(e, {"b": [5, 6]});
        record {|int[]...;|}|error f = parseAsType(xml `<A><b x="1">5</b><b y="2">6</b></A>`, options);
        test:assertEquals(f, {"b": [5, 6]});

        record {|int?...;|}|error g = parseString(string `<A><k a="1"/></A>`, options);
        test:assertEquals(g, {"k": ()});
        record {|int?...;|}|error h = parseAsType(xml `<A><k a="1"/></A>`, options);
        test:assertEquals(h, {"k": ()});
    } on fail error err {
        test:assertFail(err.message());
    }

    string repeatedSuffix = "value for the field 'name' found 'array' value";
    record {|int...;|}|error i = parseString(repeatedWithAttributes.toString());
    test:assertTrue(i is Error);
    test:assertTrue((<error>i).message().endsWith(repeatedSuffix), (<error>i).message());
    record {|int...;|}|error j = parseAsType(repeatedWithAttributes);
    test:assertTrue(j is Error);
    test:assertTrue((<error>j).message().endsWith(repeatedSuffix), (<error>j).message());
}

type DeclaredStringK record {|
    string k;
|};

@test:Config {groups: ["restProjection"]}
function testEmptyElementInSimpleRest() returns error? {
    foreach boolean allowDataProjection in [true, false] {
        SourceOptions options = {allowDataProjection};
        foreach string input in ["<A><k/></A>", "<A><k> </k></A>", "<A><k a=\"1\"/></A>", "<A><k/><j>1</j></A>"] {
            DeclaredStringK|error declared = parseString(input, options);
            test:assertTrue(declared is Error, input);
            test:assertEquals((<error>declared).message(), "field 'k' cannot be converted into the type 'string'");

            record {|string...;|}|error a = parseString(input, options);
            test:assertTrue(a is Error, input);
            test:assertEquals((<error>a).message(), "field 'k' cannot be converted into the type 'string'");
            record {|string...;|}|error b = parseAsType(check xml:fromString(input), options);
            test:assertTrue(b is Error, input);
            test:assertEquals((<error>b).message(), "field 'k' cannot be converted into the type 'string'");
        }

        record {|int...;|}|error c = parseString("<A><k/></A>", options);
        test:assertTrue(c is Error);
        test:assertEquals((<error>c).message(), "field 'k' cannot be converted into the type 'int'");
        record {|int...;|}|error d = parseAsType(xml `<A><k/></A>`, options);
        test:assertTrue(d is Error);
        test:assertEquals((<error>d).message(), "field 'k' cannot be converted into the type 'int'");

        string unionMessage = "field 'k' cannot be converted into the type '(int|string)'";
        record {|int|string...;|}|error e = parseString("<A><k/></A>", options);
        test:assertTrue(e is Error);
        test:assertEquals((<error>e).message(), unionMessage);
        record {|int|string...;|}|error f = parseAsType(xml `<A><k/></A>`, options);
        test:assertTrue(f is Error);
        test:assertEquals((<error>f).message(), unionMessage);
    } on fail error err {
        test:assertFail(err.message());
    }
}

@test:Config {groups: ["restProjection"]}
function testEmptyElementSkippedInSimpleArrayRest() returns error? {
    map<[anydata, anydata]> cases = {
        "<A><b/></A>": [{"b": []}, {"b": []}],
        "<A><b x=\"1\"/></A>": [{"b": []}, {"b": []}],
        "<A><b>1</b><b x=\"1\"/></A>": [{"b": ["1"]}, {"b": [1]}],
        "<A><b/><b>2</b></A>": [{"b": ["2"]}, {"b": [2]}],
        "<A><b x=\"1\"/><b>2</b></A>": [{"b": ["2"]}, {"b": [2]}],
        "<A><b> </b><b>2</b><b/><b>3</b></A>": [{"b": ["2", "3"]}, {"b": [2, 3]}]
    };
    foreach boolean allowDataProjection in [true, false] {
        SourceOptions options = {allowDataProjection};
        foreach [string, [anydata, anydata]] [input, [expectedStrings, expectedInts]] in cases.entries() {
            xml xmlInput = check xml:fromString(input);
            record {|string[]...;|}|error a = parseString(input, options);
            test:assertEquals(a, expectedStrings, input);
            record {|string[]...;|}|error b = parseAsType(xmlInput, options);
            test:assertEquals(b, expectedStrings, input);

            record {|int[]...;|}|error c = parseString(input, options);
            test:assertEquals(c, expectedInts, input);
            record {|int[]...;|}|error d = parseAsType(xmlInput, options);
            test:assertEquals(d, expectedInts, input);
        }
    } on fail error err {
        test:assertFail(err.message());
    }
}

@test:Config {groups: ["restProjection"]}
function testEmptyElementInNilableArrayRest() returns error? {
    map<anydata> cases = {
        "<A><b/></A>": {"b": [()]},
        "<A><b x=\"1\"/><b>2</b></A>": {"b": [(), 2]},
        "<A><b>1</b><b x=\"1\"/></A>": {"b": [1, ()]},
        "<A><b> </b><b>2</b></A>": {"b": [(), 2]}
    };
    foreach boolean allowDataProjection in [true, false] {
        SourceOptions options = {allowDataProjection};
        foreach [string, anydata] [input, expected] in cases.entries() {
            record {|int?[]...;|}|error a = parseString(input, options);
            test:assertEquals(a, expected, input);
            record {|int?[]...;|}|error b = parseAsType(check xml:fromString(input), options);
            test:assertEquals(b, expected, input);
        }
    } on fail error err {
        test:assertFail(err.message());
    }
}

// The rules for a union of a simple type and a record are left to ballerina-platform/ballerina-library#6925.
@test:Config {groups: ["restProjection"]}
function testUnionOfSimpleAndRecordRestTypeAsOnMain() returns error? {
    map<anydata> stringOrRecord = {
        "<A><k a=\"1\">x</k></A>": {"k": {"a": "1", "#content": "x"}},
        "<A><k>x</k></A>": {"k": "x"},
        "<A><k>x</k><k>y</k></A>": {"k": {"#content": "y"}}
    };
    map<anydata> intOrRecord = {
        "<A><k a=\"1\">x</k></A>": {"k": {"#content": "x"}},
        "<A><k a=\"1\">5</k></A>": {"k": {"a": 1, "#content": 5}},
        "<A><k>x</k><k>y</k></A>": {"k": {"#content": "y"}}
    };
    map<anydata> arrayOfStringOrRecord = {
        "<A><k a=\"1\">x</k><k>y</k></A>": {"k": [{"#content": "x"}, "y"]},
        "<A><k a=\"1\"/></A>": {"k": [{"a": "1"}]}
    };
    foreach [string, anydata] [input, expected] in stringOrRecord.entries() {
        record {|string|record {}...;|}|error a = parseString(input);
        test:assertEquals(a, expected, input);
        record {|string|record {}...;|}|error b = parseAsType(check xml:fromString(input));
        test:assertEquals(b, expected, input);
    }
    foreach [string, anydata] [input, expected] in intOrRecord.entries() {
        record {|int|record {}...;|}|error a = parseString(input);
        test:assertEquals(a, expected, input);
        record {|int|record {}...;|}|error b = parseAsType(check xml:fromString(input));
        test:assertEquals(b, expected, input);
    }
    foreach [string, anydata] [input, expected] in arrayOfStringOrRecord.entries() {
        record {|(string|record {})[]...;|}|error a = parseString(input);
        test:assertEquals(a, expected, input);
        record {|(string|record {})[]...;|}|error b = parseAsType(check xml:fromString(input));
        test:assertEquals(b, expected, input);
    }
}

@test:Config {groups: ["restProjection"]}
function testSameNamedAttributesForDeclaredField() returns error? {
    string input = string `<A xmlns:p="u1" xmlns:q="u2" p:id="1" q:id="2"/>`;
    record {string id;}|error a = parseString(input);
    test:assertEquals(a, {id: "1"});
    record {string id;}|error b = parseAsType(check xml:fromString(input));
    test:assertEquals(b, {id: "1"});
}

@test:Config {groups: ["restProjection"]}
function testContentForArrayRestType() {
    record {|string[]...;|}|error a = parseString("<R a=\"x\"><b>1</b></R>");
    test:assertEquals(a, {"b": ["1"]});

    record {|string[]...;|}|error b = parseAsType(xml `<R a="x"><b>1</b></R>`);
    test:assertEquals(b, {"b": ["1"]});

    record {|string[]...;|}|error c = parseString("<R>text</R>");
    test:assertEquals(c, {"#content": ["text"]});
}

type RecursiveSimple int|RecursiveSimple[];

@test:Config {groups: ["restProjection"]}
function testRecursiveSimpleRestType() {
    record {|RecursiveSimple...;|}|error a = parseString("<R><a>1</a></R>");
    test:assertEquals(a, {"a": 1});
}

type DeclaredFieldWithStringRest record {|
    string description;
    string...;
|};

@test:Config {groups: ["restProjection"]}
function testRestReviewRegressions() returns error? {
    record {|int[]...;|}|error a = parseString("<A><n><m>1</m></n><k>3</k></A>");
    test:assertEquals(a, {"k": [3]});
    record {|int[]...;|}|error b = parseAsType(xml `<A><n><m>1</m></n><k>3</k></A>`);
    test:assertEquals(b, {"k": [3]});

    record {|int?[]...;|}|error c = parseAsType(xml `<r><a>1</a><a/></r>`);
    test:assertEquals(c, {"a": [1, ()]});

    record {int b;}|error d = parseString("<A>first<b>1</b>second</A>");
    test:assertEquals(d, {b: 1, "#content": "first"});

    string xsiInput = string `<Book xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:noNamespaceSchemaLocation="b.xsd"><title>t</title></Book>`;
    record {|string title;|}|error e = parseString(xsiInput, {allowDataProjection: false});
    test:assertTrue(e is Error);
    record {|string title;|}|error f = parseAsType(check xml:fromString(xsiInput), {allowDataProjection: false});
    test:assertTrue(f is Error);

    DeclaredFieldWithStringRest|error g = parseString("<R><description>Hello</description><x>1</x></R>");
    test:assertEquals(g, {description: "Hello", "x": "1"});
}

@test:Config {groups: ["restProjection"]}
function testProjectedElementWithRepeatedName() {
    record {|int...;|}|error a = parseString("<A><n><m>1</m></n><n>2</n></A>");
    test:assertEquals(a, {"n": 2});
    record {|int...;|}|error b = parseAsType(xml `<A><n><m>1</m></n><n>2</n></A>`);
    test:assertEquals(b, {"n": 2});

    record {|int[]...;|}|error c = parseString("<A><n><m>1</m></n><n>2</n></A>");
    test:assertEquals(c, {"n": [2]});
    record {|int[]...;|}|error d = parseAsType(xml `<A><n><m>1</m></n><n>2</n></A>`);
    test:assertEquals(d, {"n": [2]});

    record {|int...;|}|error e = parseString("<A><n>1</n><n><m>1</m></n></A>");
    test:assertEquals(e, {"n": 1});
    record {|int...;|}|error f = parseAsType(xml `<A><n>1</n><n><m>1</m></n></A>`);
    test:assertEquals(f, {"n": 1});

    record {|int...;|}|error g = parseString("<A><n>1</n><n>5<m>1</m></n></A>");
    test:assertEquals(g, {"n": 1});
    record {|int...;|}|error h = parseAsType(xml `<A><n>1</n><n>5<m>1</m></n></A>`);
    test:assertEquals(h, {"n": 1});

    record {|int...;|}|error i = parseString("<A><n><m>1</m></n><k>3</k><n>2</n></A>");
    test:assertEquals(i, {"k": 3, "n": 2});
    record {|int...;|}|error j = parseAsType(xml `<A><n><m>1</m></n><k>3</k><n>2</n></A>`);
    test:assertEquals(j, {"k": 3, "n": 2});
}

@test:Config {groups: ["restProjection"]}
function testRepeatedSimpleRestElementStillFails() {
    string expectedSuffix = "value for the field 'n' found 'array' value";
    foreach string input in ["<A><n>1</n><n>2</n></A>", "<A><n>1</n><n/></A>", "<A><n>1</n><n>x</n></A>"] {
        record {|int...;|}|error a = parseString(input);
        test:assertTrue(a is Error, input);
        test:assertTrue((<error>a).message().endsWith(expectedSuffix), (<error>a).message());

        record {|int...;|}|error b = parseString(input, {allowDataProjection: false});
        test:assertTrue(b is Error, input);
    }
}

@test:Config {groups: ["restProjection"]}
function testTextOfProjectedElementInArrayRest() {
    record {|int[]...;|}|error a = parseString("<A><n>5<m>1</m></n></A>");
    test:assertEquals(a, {});
    record {|int[]...;|}|error b = parseAsType(xml `<A><n>5<m>1</m></n></A>`);
    test:assertEquals(b, {});

    record {|int[]...;|}|error c = parseString("<A><n>1</n><n>2<m/></n></A>");
    test:assertEquals(c, {"n": [1]});
    record {|int[]...;|}|error d = parseAsType(xml `<A><n>1</n><n>2<m/></n></A>`);
    test:assertEquals(d, {"n": [1]});

    record {|int[]...;|}|error e = parseString("<A><n>1</n><n>2<m/></n><n>3</n></A>");
    test:assertEquals(e, {"n": [1, 3]});
    record {|int[]...;|}|error f = parseAsType(xml `<A><n>1</n><n>2<m/></n><n>3</n></A>`);
    test:assertEquals(f, {"n": [1, 3]});
}

@test:Config {groups: ["restProjection"]}
function testRepeatedEmptyElementInNilableRest() {
    string expectedSuffix = "value for the field 'a' found 'array' value";
    foreach string input in ["<A><a>1</a><a/></A>", "<A><a/><a/></A>", "<A><a/><a>1</a></A>"] {
        record {|int?...;|}|error a = parseAsType(check xml:fromString(input));
        test:assertTrue(a is Error, input);

        record {|int?...;|}|error b = parseString(input);
        test:assertTrue(b is Error, input);
        test:assertTrue((<error>b).message().endsWith(expectedSuffix), (<error>b).message());
    } on fail error e {
        test:assertFail(e.message());
    }
}

@test:Config {groups: ["restProjection"]}
function testRootTextSegmentsInStrictMode() {
    record {int b;}|error a = parseString("<A>first<b>1</b>second</A>", {allowDataProjection: false});
    test:assertTrue(a is Error);
    record {int b;}|error b = parseAsType(xml `<A>first<b>1</b>second</A>`, {allowDataProjection: false});
    test:assertTrue(b is Error);
}
