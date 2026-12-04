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

@test:Config {groups: ["restProjection"]}
function testUndeclaredAttributeInOpenRecord() {
    xml input = xml `<A a1="2024" a2="3.14">Sample Text</A>`;
    ContentWithOpenRest|error a = parseAsType(input);
    test:assertEquals(a, {"#content": "Sample Text", a1: 2024, "a2": 3.14});

    ContentWithOpenRest|error b = parseString(input.toString());
    test:assertEquals(b, {"#content": "Sample Text", a1: 2024, "a2": 3.14});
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
    test:assertEquals(c, {"name": {"b": 10, "#content": 1}});
}

@test:Config {groups: ["restProjection"]}
function testAttributesOfRecordArrayRestMembers() {
    record {|record {}[]...;|}|error a = parseAsType(repeatedWithAttributes);
    test:assertEquals(a, {"name": [{"a": 10, "#content": 1}, {"a": 10, "#content": 2}]});

    record {|record {}[]...;|}|error b = parseString(repeatedWithAttributes.toString());
    test:assertEquals(b, {"name": [{"a": 10, "#content": 1}, {"a": 10, "#content": 2}]});

    record {|record {}[]...;|}|error c = parseString(singleWithAttribute.toString());
    test:assertEquals(c, {"name": [{"b": 10, "#content": 1}]});
}

@test:Config {groups: ["restProjection"]}
function testStructuredElementsProjectedFromSimpleRest() {
    foreach xml input in [repeatedWithAttributes, singleWithAttribute, repeatedWithText] {
        record {|int...;|}|error a = parseAsType(input);
        test:assertEquals(a, {"a": 2});

        record {|int...;|}|error b = parseString(input.toString());
        test:assertEquals(b, {"a": 2});
    }

    record {|int...;|}|error c = parseAsType(xml `<A><n><m>1</m></n><k>3</k></A>`);
    test:assertEquals(c, {"k": 3});

    record {|int...;|}|error c2 = parseString("<A><n><m>1</m></n><k>3</k></A>");
    test:assertEquals(c2, {"k": 3});

    record {|int?...;|}|error c3 = parseString("<r><foo><x>1</x></foo><k>3</k></r>");
    test:assertEquals(c3, {"k": 3});

    record {|int...;|}|error c4 = parseString("<A><n><m>1</m></n></A>", {allowDataProjection: false});
    test:assertTrue(c4 is Error);

    record {|int...;|}|error d = parseAsType(singleWithAttribute, {allowDataProjection: false});
    test:assertTrue(d is Error);

    record {|int...;|}|error e = parseString(singleWithAttribute.toString(), {allowDataProjection: false});
    test:assertTrue(e is Error);

    record {|int...;|}|error f = parseString(string `<A xmlns:x="urn:x"><n xmlns:y="urn:y">1</n></A>`);
    test:assertEquals(f, {"n": 1});

    record {|int...;|}|error g = parseAsType(xml `<A xmlns:x="urn:x"><n xmlns:y="urn:y">1</n></A>`);
    test:assertEquals(g, {"n": 1});
}

@test:Config {groups: ["restProjection"]}
function testAttributeAndContentForArrayRestType() {
    record {|string[]...;|}|error a = parseString("<R a=\"x\"><b>1</b></R>");
    test:assertEquals(a, {"a": ["x"], "b": ["1"]});

    record {|string[]...;|}|error b = parseAsType(xml `<R a="x"><b>1</b></R>`);
    test:assertEquals(b, {"a": ["x"], "b": ["1"]});

    record {|string[]...;|}|error c = parseString("<R>text</R>");
    test:assertEquals(c, {"#content": ["text"]});
}

type OpenBook record {
    string title;
};

@test:Config {groups: ["restProjection"]}
function testSchemaInstanceAttributesNotAddedToRest() returns error? {
    string input = string `<Book xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:noNamespaceSchemaLocation="b.xsd"><title>t</title></Book>`;
    OpenBook|error a = parseString(input);
    test:assertEquals(a, {title: "t"});

    OpenBook|error b = parseAsType(check xml:fromString(input));
    test:assertEquals(b, {title: "t"});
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

@test:Config {groups: ["restProjection"]}
function testSameNamedAttributesFromDifferentNamespaces() returns error? {
    string input = string `<A xmlns:p="u1" xmlns:q="u2" p:id="1" q:id="2"/>`;
    record {}|error a = parseString(input);
    test:assertEquals(a, {"id": 1});
    record {}|error b = parseAsType(check xml:fromString(input));
    test:assertEquals(b, {"id": 1});

    record {string id;}|error c = parseString(input);
    test:assertEquals(c, {id: "1"});
    record {string id;}|error d = parseAsType(check xml:fromString(input));
    test:assertEquals(d, {id: "1"});

    record {}|error e = parseString(input, {allowDataProjection: false});
    test:assertTrue(e is Error);
    record {}|error f = parseAsType(check xml:fromString(input), {allowDataProjection: false});
    test:assertTrue(f is Error);
}
