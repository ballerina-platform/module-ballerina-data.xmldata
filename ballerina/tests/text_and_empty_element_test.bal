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

type SplitText record {|
    string t;
|};

type SplitInt record {|
    int t;
|};

@test:Config {groups: ["textAndEmpty"]}
function testTextSplitByCommentsAndCdata() returns error? {
    [string, string][] cases = [
        ["<r><t>x<!--a--><!--b-->y</t></r>", "xy"],
        ["<r><t>x<![CDATA[y]]>z</t></r>", "xyz"],
        ["<r><t><![CDATA[a]]><![CDATA[b]]></t></r>", "ab"],
        ["<r><t>x<?p d?>y</t></r>", "xy"],
        ["<r><t>x<!--a-->y<!--b-->z</t></r>", "xyz"],
        ["<r><t><![CDATA[<b>]]></t></r>", "<b>"],
        ["<r><t>a&lt;b&amp;c</t></r>", "a<b&c"],
        ["<r><t>a<![CDATA[&]]><!--c-->&gt;</t></r>", "a&>"]
    ];
    foreach [string, string] [input, expected] in cases {
        SplitText a = check parseString(input);
        test:assertEquals(a, {t: expected}, input);
        SplitText b = check parseAsType(check xml:fromString(input));
        test:assertEquals(b, {t: expected}, input);
    }

    record {|string...;|} c = check parseString("<r><t>x<!--a--><!--b-->y</t><u>p<![CDATA[q]]></u></r>");
    test:assertEquals(c, {t: "xy", u: "pq"});
}

@test:Config {groups: ["textAndEmpty"]}
function testCommentsAroundNonStringText() returns error? {
    foreach string input in ["<r><t>1<!--c--></t></r>", "<r><t><!--c-->1</t></r>", "<r><t> <!--c-->1</t></r>",
            "<r><t>1<!--c-->\n</t></r>"] {
        SplitInt a = check parseString(input);
        SplitInt b = check parseAsType(check xml:fromString(input));
        test:assertEquals(a, b, input);
    }

    SplitInt e = check parseString("<r><t>1<![CDATA[2]]></t></r>");
    test:assertEquals(e, {t: 12});

    SplitInt|error c = parseString("<r><t>1<!--c-->2</t></r>");
    test:assertTrue(c is Error);
    SplitInt|error d = parseAsType(xml `<r><t>1<!--c-->2</t></r>`);
    test:assertTrue(d is Error);
}

type UnionField record {|
    int|string a;
|};

type OptionalUnionField record {|
    int|string a?;
|};

type NilableUnionField record {|
    int|string? a;
|};

type SingletonField record {|
    "x"|"y" a;
|};

type SingletonAndXmlFields record {|
    "x"|"y" a;
    xml x;
|};

type TextField record {|
    xml:Text t;
|};

@test:Config {groups: ["textAndEmpty"]}
function testEmptyElementForNonNilableField() returns error? {
    foreach string input in ["<r><a></a></r>", "<r><a/></r>"] {
        UnionField|error a = parseString(input);
        test:assertTrue(a is Error, input);
        test:assertEquals((<error>a).message(), "field 'a' cannot be converted into the type '(int|string)'");

        UnionField|error b = parseAsType(check xml:fromString(input));
        test:assertTrue(b is Error, input);
        test:assertEquals((<error>b).message(), "field 'a' cannot be converted into the type '(int|string)'");

        SingletonField|error c = parseString(input);
        test:assertTrue(c is Error, input);
        test:assertEquals((<error>c).message(), "field 'a' cannot be converted into the type '(\"x\"|\"y\")'");

        SingletonField|error c2 = parseAsType(check xml:fromString(input));
        test:assertTrue(c2 is Error, input);
        test:assertEquals((<error>c2).message(), "field 'a' cannot be converted into the type '(\"x\"|\"y\")'");
    }

    record {|EnumA a;|}|error i = parseString("<r><a/></r>");
    test:assertTrue(i is Error);
    record {|EnumA a;|}|error i2 = parseAsType(xml `<r><a/></r>`);
    test:assertTrue(i2 is Error);

    SingletonAndXmlFields|error g = parseString("<r><a/><x/></r>");
    test:assertTrue(g is Error);
    test:assertEquals((<error>g).message(), "field 'a' cannot be converted into the type '(\"x\"|\"y\")'");

    OptionalUnionField d = check parseString("<r><a/></r>");
    test:assertEquals(d, {});
    NilableUnionField e = check parseString("<r><a/></r>");
    test:assertEquals(e, {a: ()});
    UnionField f = check parseString("<r><a>1</a></r>");
    test:assertEquals(f, {a: 1});

    TextField|error h = parseString("<r><t/></r>");
    test:assertFalse(h is error);
}

type XmlField record {|
    xml x;
|};

type XmlAndStringFields record {|
    xml x;
    string s;
|};

type NilableXmlField record {|
    xml? x;
|};

type ElementField record {|
    xml:Element x;
|};

type XmlArrayField record {|
    xml[] x;
|};

type NilableElementArray record {|
    xml:Element[]? x;
|};

type XmlRest record {|
    xml...;
|};

@test:Config {groups: ["textAndEmpty"]}
function testXmlFieldInParseString() returns error? {
    foreach string input in ["<r><x><a>1</a></x></r>", "<r><x>t</x></r>", "<r><x/></r>", "<r><x a=\"1\">t<b/></x></r>"] {
        xml element = check xml:fromString(input);
        xml expected = check xml:fromString(input.substring(3, input.length() - 4));

        XmlField a = check parseString(input);
        test:assertEquals(a.x, expected, input);
        XmlField a2 = check parseAsType(element);
        test:assertEquals(a2.x, expected, input);

        NilableXmlField b = check parseString(input);
        test:assertEquals(b.x, expected, input);
        NilableXmlField b2 = check parseAsType(element);
        test:assertEquals(b2.x, expected, input);

        ElementField c = check parseString(input);
        test:assertEquals(c.x, expected, input);
        ElementField c2 = check parseAsType(element);
        test:assertEquals(c2.x, expected, input);

        XmlRest|error d = parseString(input);
        XmlRest|error d2 = parseAsType(element);
        test:assertEquals(describe(d), describe(d2), input);
    }

    XmlRest e = check parseString("<r><x>t</x></r>");
    test:assertEquals(e, {x: xml `t`});

    XmlField a = check parseString("<r><x><a>1</a></x></r>");
    test:assertEquals(a.x, xml `<x><a>1</a></x>`);

    XmlArrayField b = check parseString("<r><x>1</x><x><a/></x></r>");
    test:assertEquals(b.x, [xml `<x>1</x>`, xml `<x><a/></x>`]);

    NilableElementArray d = check parseString("<r><x><a>1</a></x></r>");
    test:assertEquals(d.x, [xml `<x><a>1</a></x>`]);

    XmlAndStringFields c = check parseString("<r><x><a>&lt;</a></x><s>a&lt;b</s></r>");
    test:assertEquals(c.s, "a<b");
    test:assertEquals(c.x, xml `<x><a>&lt;</a></x>`);
}

type TextInUnionRest record {|
    (int|xml)...;
|};

@test:Config {groups: ["textAndEmpty"]}
function testEscapedTextInXmlRest() returns error? {
    foreach string input in ["<r>a &lt; b &amp; c</r>", "<r><![CDATA[<b>x</b>]]></r>"] {
        xml expected = xml:createText((check xml:fromString(input)).data());

        XmlRest a = check parseString(input);
        test:assertEquals(a, {"#content": expected}, input);
        XmlRest b = check parseAsType(check xml:fromString(input));
        test:assertEquals(b, {"#content": expected}, input);

        TextInUnionRest c = check parseString(input);
        test:assertEquals(c, {"#content": expected}, input);
        TextInUnionRest d = check parseAsType(check xml:fromString(input));
        test:assertEquals(d, {"#content": expected}, input);
    }

    XmlRest e = check parseString("<r>a &lt; b<x>1</x></r>");
    test:assertEquals(e, {"#content": xml:createText("a < b"), x: xml `1`});
}

type NilableStringField record {|
    string? s;
|};

type IntOrStringField record {|
    int|string s;
|};

@test:Config {groups: ["textAndEmpty"]}
function testTextSplitByCommentInStringUnion() returns error? {
    NilableStringField a = check parseString("<r><s>a<!--c-->b</s></r>");
    test:assertEquals(a, {s: "ab"});
    NilableStringField b = check parseAsType(xml `<r><s>a<!--c-->b</s></r>`);
    test:assertEquals(b, {s: "ab"});

    record {|string?...;|} c = check parseString("<r><s>a<!--c-->b</s></r>");
    test:assertEquals(c, {s: "ab"});

    IntOrStringField d = check parseString("<r><s>1<!--c-->2</s></r>");
    IntOrStringField d2 = check parseAsType(xml `<r><s>1<!--c-->2</s></r>`);
    test:assertEquals(d, d2);
}

function describe(anydata|error value) returns string => value is error ? "error: " + value.message() : value.toString();

@test:Config {groups: ["textAndEmpty"]}
function testRestElementRepeatedAfterAnotherSibling() returns error? {
    string input = "<R><x><q>1</q></x><y>2</y><x><q>3</q></x><y>4</y><x><q>5</q></x></R>";
    record {} a = check parseString(input);
    test:assertEquals(a, {x: [{q: 1}, {q: 3}, {q: 5}], y: [2, 4]});
    record {} b = check parseAsType(check xml:fromString(input));
    test:assertEquals(a, b);
}
