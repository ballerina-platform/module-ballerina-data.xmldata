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

type XmlFieldWithRequiredInt record {
    int b;
    xml note?;
};

type XmlFieldWithAnydataRest record {|
    int id;
    xml note?;
    anydata...;
|};

@test:Config {groups: ["textAndEmpty"]}
function testXmlFieldKeepsStreamingSemantics() returns error? {
    XmlFieldWithRequiredInt|error a = parseString("<R><x><b>1</b></x></R>");
    test:assertTrue(a is Error);
    test:assertEquals((<error>a).message(), "required field 'b' not present in XML");

    XmlFieldWithAnydataRest b = check parseString("<R><x><y><id>5</id></y></x><id>1</id></R>");
    test:assertEquals(b, {id: 1, x: {y: {id: 5}}});

    XmlFieldWithRequiredInt c = check parseString("<R><b>1</b><note><b>2</b></note></R>");
    test:assertEquals(c, {b: 1, note: xml `<note><b>2</b></note>`});
}

type XmlAndIntFields record {|
    xml x;
    int i;
|};

@test:Config {groups: ["textAndEmpty"]}
function testXmlFieldContentInParseString() returns error? {
    string[] inputs = [
        "<r><x>a<b>1</b>c</x><i>1</i></r>",
        "<r><x><!--c--><?p d?><a/>t<!--e--></x><i>1</i></r>",
        "<r><x><![CDATA[<b>]]>&amp;<a at=\"1&lt;&#10;2\"/></x><i>1</i></r>",
        "<r xmlns:p=\"urn:p\"><x><p:a p:at=\"1\">t</p:a></x><i>1</i></r>",
        "<r xmlns:p=\"urn:p\"><x xmlns:q=\"urn:q\"><q:a><p:b/></q:a></x><i>1</i></r>",
        "<r xmlns=\"urn:d\"><x><a/></x><i>1</i></r>",
        "<r>\n  <x>\n    <a>1</a>\n  </x>\n  <i>1</i>\n</r>"
    ];
    foreach string input in inputs {
        XmlAndIntFields a = check parseString(input);
        XmlAndIntFields b = check parseAsType(check xml:fromString(input));
        test:assertEquals(a, b, input);
        test:assertEquals(a.i, 1, input);
    }

    XmlAndIntFields c = check parseString("<r><x>a<b>1</b>c</x><i>1</i></r>");
    test:assertEquals(c, {x: xml `<x>a<b>1</b>c</x>`, i: 1});

    XmlAndIntFields d = check parseString("<r><x><!--c--><?p d?><a/></x><i>1</i></r>");
    test:assertEquals(d.x, xml `<x><!--c--><?p d?><a/></x>`);

    record {|xml \#content;|} f = check parseString("<r>a&lt;b</r>");
    test:assertEquals(f, {"#content": xml:createText("a<b")});

    XmlAndIntFields e = check parseString("<r xmlns:p=\"urn:p\"><x><p:a>t</p:a></x><i>1</i></r>");
    xml:Element pa = <xml:Element>(<xml:Element>e.x).children().elements()[0];
    test:assertEquals(pa.getName(), "{urn:p}a");
}

type RepeatedXmlField record {|
    xml x;
|};

type ElementArrayField record {|
    xml:Element[] x;
    int i;
|};

@test:Config {groups: ["textAndEmpty"]}
function testRepeatedElementForXmlField() returns error? {
    string input = "<r><x>1</x><i>1</i><x><a/></x></r>";
    RepeatedXmlField|error a = parseString(input);
    RepeatedXmlField|error a2 = parseAsType(check xml:fromString(input));
    test:assertEquals(describe(a), describe(a2));
    test:assertTrue(a is Error);

    ElementArrayField b = check parseString(input);
    test:assertEquals(b, {x: [xml `<x>1</x>`, xml `<x><a/></x>`], i: 1});
    ElementArrayField b2 = check parseAsType(check xml:fromString(input));
    test:assertEquals(b, b2);

    NilableElementArray c = check parseString("<r><x>1</x><x/></r>");
    test:assertEquals(c.x, [xml `<x>1</x>`, xml `<x/>`]);
    NilableElementArray c2 = check parseAsType(xml `<r><x>1</x><x/></r>`);
    test:assertEquals(c, c2);
}

type XmlItem record {|
    xml x;
    int id;
|};

type NestedXmlField record {|
    XmlItem n;
    int id;
|};

type XmlItemRest record {|
    XmlItem[]...;
|};

@test:Config {groups: ["textAndEmpty"]}
function testXmlFieldInNestedRecords() returns error? {
    string input = "<r><n><x><id>9</id></x><id>2</id></n><id>1</id></r>";
    NestedXmlField a = check parseString(input);
    test:assertEquals(a, {n: {x: xml `<x><id>9</id></x>`, id: 2}, id: 1});
    NestedXmlField a2 = check parseAsType(check xml:fromString(input));
    test:assertEquals(a, a2);

    string restInput = "<r><item><x><id>9</id></x><id>1</id></item><item><x/><id>2</id></item></r>";
    XmlItemRest b = check parseString(restInput);
    test:assertEquals(b, {item: [{x: xml `<x><id>9</id></x>`, id: 1}, {x: xml `<x/>`, id: 2}]});

    record {|XmlItem...;|} c = check parseString("<r><item><x>t</x><id>1</id></item></r>");
    test:assertEquals(c, {item: {x: xml `<x>t</x>`, id: 1}});
}

type CommentField record {|
    xml:Comment x;
|};

@test:Config {groups: ["textAndEmpty"]}
function testElementForNonElementXmlField() {
    CommentField|error a = parseString("<r><x>1</x></r>");
    test:assertTrue(a is Error);
    test:assertEquals((<error>a).message(), "unsupported input type");
    CommentField|error b = parseAsType(xml `<r><x>1</x></r>`);
    test:assertEquals(describe(a), describe(b));
}

type NilableXmlFieldWithRequiredInt record {
    int b;
    xml? note;
};

type OptionalNilableXmlFieldWithRequiredInt record {
    int b;
    xml? note?;
};

type NilableXmlFieldWithAnydataRest record {|
    int id;
    xml? note;
    anydata...;
|};

type XmlOrElementField record {|
    xml|xml:Element x;
    int i;
|};

type NilableXmlArrayField record {|
    xml[]? x;
    int i;
|};

@test:Config {groups: ["textAndEmpty"]}
function testXmlUnionFieldKeepsStreamingSemantics() returns error? {
    OptionalNilableXmlFieldWithRequiredInt|error a = parseString("<R><x><b>1</b></x></R>");
    test:assertTrue(a is Error);
    test:assertEquals((<error>a).message(), "required field 'b' not present in XML");

    NilableXmlFieldWithRequiredInt|error a2 = parseString("<R><x><b>1</b></x></R>");
    test:assertTrue(a2 is Error);
    test:assertTrue((<error>a2).message().startsWith("required field '"));

    NilableXmlFieldWithAnydataRest b = check parseString("<R><note/><x><y><id>5</id></y></x><id>1</id></R>");
    test:assertEquals(b, {id: 1, note: xml `<note/>`, x: {y: {id: 5}}});

    XmlOrElementField c = check parseString("<r><x><a/></x><i>1</i></r>");
    test:assertEquals(c, {x: xml `<x><a/></x>`, i: 1});
    XmlOrElementField c2 = check parseAsType(xml `<r><x><a/></x><i>1</i></r>`);
    test:assertEquals(c, c2);

    NilableXmlArrayField d = check parseString("<r><x>1</x><i>1</i><x/></r>");
    test:assertEquals(d, {x: [xml `<x>1</x>`, xml `<x/>`], i: 1});
    NilableXmlArrayField d2 = check parseAsType(xml `<r><x>1</x><i>1</i><x/></r>`);
    test:assertEquals(d, d2);
}

type RecursiveUnion ()|int|RecursiveUnion[];

type RecursiveUnionField record {|
    RecursiveUnion data;
|};

type ElementContent record {|
    xml<xml:Element> \#content;
|};

type XmlTupleField record {|
    [xml:Element, int] t;
|};

type DefaultElementArray record {|
    xml:Element[] x = [];
|};

type DefaultIntArray record {|
    int[] x = [];
|};

type NonEmptyDefaultElementArray record {|
    xml:Element[] x = [xml `<d1/>`, xml `<d2/>`];
|};

type NonEmptyDefaultIntArray record {|
    int[] x = [7, 8, 9];
|};

@test:Config {groups: ["textAndEmpty"]}
function testXmlFieldTypeEdgeCases() returns error? {
    RecursiveUnionField a = check parseString("<R><data>1</data></R>");
    test:assertEquals(a, {data: 1});

    ElementContent|error b = parseString("<r>abc</r>");
    test:assertTrue(b is Error);
    test:assertEquals((<error>b).message(), "field '#content' cannot be converted into the type 'xml<lang.xml:Element>'");
    ElementContent|error b2 = parseAsType(xml `<r>abc</r>`);
    test:assertTrue(b2 is Error);

    XmlTupleField|error c = parseString("<r><t/></r>");
    XmlTupleField|error c2 = parseAsType(xml `<r><t/></r>`);
    test:assertTrue(c is Error);
    test:assertEquals(describe(c), describe(c2));

    DefaultElementArray d = check parseString("<r><x/><x>1</x></r>");
    test:assertEquals(d, {x: [xml `<x/>`, xml `<x>1</x>`]});

    DefaultIntArray e = check parseString("<r><x>1</x><x>2</x></r>");
    test:assertEquals(e, {x: [1, 2]});

    NonEmptyDefaultElementArray f = check parseString("<r><x/></r>");
    test:assertEquals(f, {x: [xml `<x/>`]});
    NonEmptyDefaultIntArray g = check parseString("<r><x>1</x></r>");
    test:assertEquals(g, {x: [1]});
    NonEmptyDefaultIntArray h = check parseString("<r></r>");
    test:assertEquals(h, {x: [7, 8, 9]});
}

type XmlNode xml:Element|xml:Comment;

type NamedXmlUnionField record {
    int b;
    XmlNode|XmlNode[] note?;
};

type NilableXmlContent record {|
    xml? \#content;
|};

type XmlArrayContent record {|
    xml[] \#content;
|};

type NilableXmlArrayContent record {|
    xml[]? \#content;
|};

type XmlOrXmlArrayContent record {|
    xml|xml[] \#content;
|};

function assertSameResult(anydata|error actual, anydata|error expected, string label) {
    if expected is error {
        test:assertTrue(actual is Error, label + ": " + describe(actual));
    } else {
        test:assertEquals(actual, expected, label);
    }
}

@test:Config {groups: ["textAndEmpty"]}
function testXmlUnionTypesAndContentFields() returns error? {
    NamedXmlUnionField|error a = parseString("<R><x><b>1</b></x></R>");
    test:assertTrue(a is Error);
    test:assertEquals((<error>a).message(), "required field 'b' not present in XML");

    NamedXmlUnionField b = check parseString("<R><b>1</b><note><a/></note></R>");
    test:assertEquals(b, {b: 1, note: xml `<note><a/></note>`});
    assertSameResult(b, parseAsType(xml `<R><b>1</b><note><a/></note></R>`, {}, NamedXmlUnionField), "named");
    string repeated = "<R><b>1</b><note><a/></note><note/></R>";
    assertSameResult(parseString(repeated, {}, NamedXmlUnionField),
            parseAsType(check xml:fromString(repeated), {}, NamedXmlUnionField), "named repeated");

    NilableXmlContent c = check parseString("<r>a&lt;b</r>");
    test:assertEquals(c, {"#content": xml:createText("a<b")});
    assertSameResult(c, parseAsType(xml `<r>a&lt;b</r>`, {}, NilableXmlContent), "xml?");

    XmlOrXmlArrayContent d = check parseString("<r>abc</r>");
    test:assertEquals(d, {"#content": xml `abc`});
    assertSameResult(d, parseAsType(xml `<r>abc</r>`, {}, XmlOrXmlArrayContent), "xml|xml[]");

    assertSameResult(parseString("<r>abc</r>", {}, XmlArrayContent),
            parseAsType(xml `<r>abc</r>`, {}, XmlArrayContent), "xml[]");
    assertSameResult(parseString("<r>abc</r>", {}, NilableXmlArrayContent),
            parseAsType(xml `<r>abc</r>`, {}, NilableXmlArrayContent), "xml[]?");
}

type XmlContentField record {|
    xml \#content?;
|};

type DefaultSingletonField record {|
    "A" a = "A";
|};

type DefaultIntField record {|
    int a = 5;
|};

@test:Config {groups: ["textAndEmpty"]}
function testXmlTextKeepsEntityText() returns error? {
    XmlContentField a = check parseString("<r>&amp;lt;</r>");
    test:assertEquals((<xml>a.'\#content).toString(), "&amp;lt;");
    XmlContentField b = check parseAsType(check xml:fromString("<r>&amp;lt;</r>"));
    test:assertEquals((<xml>b.'\#content).toString(), "&amp;lt;");
}

@test:Config {groups: ["textAndEmpty"]}
function testEmptyElementKeepsDefaultValue() returns error? {
    DefaultSingletonField a = check parseString("<r><a/></r>");
    test:assertEquals(a, {a: "A"});
    DefaultSingletonField b = check parseAsType(xml `<r><a/></r>`);
    test:assertEquals(b, {a: "A"});
    DefaultIntField c = check parseString("<r><a/></r>");
    test:assertEquals(c, {a: 5});
    DefaultIntField d = check parseAsType(xml `<r><a/></r>`);
    test:assertEquals(d, {a: 5});
}

type XmlFieldWithAny record {|
    xml? note = ();
    @Any
    anydata other;
|};

@test:Config {groups: ["textAndEmpty"]}
function testXmlFieldWithAnyFieldUsesTree() returns error? {
    XmlFieldWithAny a = check parseString("<r><y>1</y></r>");
    test:assertEquals(a, {note: (), other: {other: 1}});
    XmlFieldWithAny b = check parseAsType(xml `<r><y>1</y></r>`);
    test:assertEquals(b, a);
}

type InnerWithAny record {|
    @Any
    anydata other;
|};

type XmlFieldWithNestedAny record {|
    xml? note = ();
    InnerWithAny inner;
|};

@test:Config {groups: ["textAndEmpty"]}
function testXmlFieldWithNestedAnyFieldUsesTree() returns error? {
    XmlFieldWithNestedAny a = check parseString("<r><inner><y>1</y></inner></r>");
    test:assertEquals(a, {note: (), inner: {other: {other: 1}}});
    XmlFieldWithNestedAny b = check parseAsType(xml `<r><inner><y>1</y></inner></r>`);
    test:assertEquals(b, a);
}

type NestedNilableXmlArrayField record {|
    (xml[]?)[] x;
|};

@test:Config {groups: ["textAndEmpty"]}
function testArrayOfNilableXmlArraysUsesTree() returns error? {
    NestedNilableXmlArrayField a = check parseString("<r><x><a/></x></r>");
    NestedNilableXmlArrayField b = check parseAsType(xml `<r><x><a/></x></r>`);
    test:assertEquals(a, b);
}

type NilableXmlElementArray record {
    xml:Element?[] note;
};

type ElementOrStringArray record {
    (xml:Element|string)[] item;
};

type TextOrCommentArray record {
    (xml:Text|xml:Comment)[] n;
};

function assertBothXml(string input, typedesc<record {}> t, anydata expected = (), string? errorMessage = ())
        returns error? {
    record {}|error a = parseString(input, {}, t);
    record {}|error b = parseAsType(check xml:fromString(input), {}, t);
    foreach [string, record {}|error] [api, result] in [["parseString", a], ["parseAsType", b]] {
        if errorMessage is string {
            test:assertTrue(result is error, api + ": " + describe(result));
            test:assertEquals((<error>result).message(), errorMessage, api);
        } else {
            test:assertEquals(result, expected, api);
        }
    }
}

type TextOrXmlArray record {
    (xml:Text|xml)[] n;
};

type PiOrElementArray record {
    (xml:ProcessingInstruction|xml:Element)[] n;
};

// An array whose member type is a union of xml types takes each element with the first member that holds it, in
// both parsers.
@test:Config {groups: ["textAndEmpty"]}
function testArrayOfXmlUnion() returns error? {
    check assertBothXml("<R><b>1</b><note><a/></note><note/></R>", NamedXmlUnionField,
            {b: 1, note: [xml `<note><a/></note>`, xml `<note/>`]});
    check assertBothXml("<R><note><a/></note><note/></R>", NilableXmlElementArray,
            {note: [xml `<note><a/></note>`, xml `<note/>`]});
    check assertBothXml("<R><item><a/></item></R>", ElementOrStringArray, {item: [xml `<item><a/></item>`]});
    check assertBothXml("<R><n>t</n></R>", TextOrCommentArray, {n: [xml `t`]});
    check assertBothXml("<R><n><a/></n></R>", TextOrCommentArray,
            errorMessage = "field 'n' cannot be converted into the type '(lang.xml:Text|lang.xml:Comment)[]'");
    check assertBothXml("<R><n>t</n></R>", TextOrXmlArray, {n: [xml `t`]});
    check assertBothXml("<R><n><a/></n></R>", TextOrXmlArray, {n: [xml `<n><a/></n>`]});
    check assertBothXml("<R><n><a/></n></R>", PiOrElementArray, {n: [xml `<n><a/></n>`]});
}

type XmlTextField record {
    xml:Text n;
};

type XmlTextArrayField record {
    xml:Text[] n;
};

type XmlTextRest record {|
    xml:Text...;
|};

// The text of an element is decoded once, so an escaped entity reference stays literal in an xml:Text value.
@test:Config {groups: ["textAndEmpty"]}
function testXmlTextKeepsEscapedEntityLiteral() returns error? {
    string input = "<R><n>&amp;lt;</n></R>";
    xml:Text text = <xml:Text>xml `&amp;lt;`;
    test:assertEquals(text.data(), "&lt;");
    check assertBothXml(input, XmlTextField, {n: text});
    check assertBothXml(input, XmlTextArrayField, {n: [text]});
    check assertBothXml(input, XmlTextRest, {n: text});
    check assertBothXml(input, TextOrCommentArray, {n: [text]});
}
