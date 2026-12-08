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

type ByteField record {|
    byte y;
|};

@test:Config {groups: ["scalarConversion"]}
function testByteOutOfRange() {
    ByteField|error a = parseAsType(xml `<r><y>4294967297</y></r>`);
    test:assertTrue(a is Error);
    test:assertEquals((<error>a).message(), "'string' value '4294967297' cannot be converted to 'byte'");

    ByteField|error b = parseString("<r><y>4294967297</y></r>");
    test:assertTrue(b is Error);
    test:assertEquals((<error>b).message(), "'string' value '4294967297' cannot be converted to 'byte'");

    ByteField|error c = parseAsType(xml `<r><y>255</y></r>`);
    test:assertEquals(c, {y: 255});

    ByteField|error d = parseString("<r><y>255</y></r>");
    test:assertEquals(d, {y: 255});
}

type Signed8Element record {|
    int:Signed8 s;
|};

type Signed8Attribute record {|
    @Attribute
    int:Signed8 s;
|};

type IntSubtypes record {|
    int:Unsigned16 u;
    int:Signed32 s32;
    @Attribute
    int:Unsigned8 a;
|};

@test:Config {groups: ["scalarConversion"]}
function testIntSubtypeFields() {
    Signed8Element|error a = parseString("<r><s>-8</s></r>");
    test:assertEquals(a, {s: -8});

    Signed8Element|error b = parseAsType(xml `<r><s>-8</s></r>`);
    test:assertEquals(b, {s: -8});

    Signed8Attribute|error c = parseString("<r s=\"-8\"/>");
    test:assertEquals(c, {s: -8});

    Signed8Attribute|error d = parseAsType(xml `<r s="-8"/>`);
    test:assertEquals(d, {s: -8});

    Signed8Attribute|error e = parseString("<r s=\"200\"/>");
    test:assertTrue(e is Error);

    Signed8Element|error f = parseAsType(xml `<r><s>200</s></r>`);
    test:assertTrue(f is Error);

    IntSubtypes|error g = parseString("<r a=\"7\"><u>65535</u><s32>-5</s32></r>");
    test:assertEquals(g, {u: 65535, s32: -5, a: 7});

    IntSubtypes|error h = parseAsType(xml `<r a="7"><u>65535</u><s32>-5</s32></r>`);
    test:assertEquals(h, {u: 65535, s32: -5, a: 7});
}

type RequiredIntAttribute record {|
    @Attribute
    int id;
|};

type OptionalIntAttribute record {|
    @Attribute
    int id?;
|};

@test:Config {groups: ["scalarConversion"]}
function testUnconvertibleAttributeValue() returns error? {
    string expected = "attribute 'id' value 'not-an-int' cannot be converted into the type 'int'";

    RequiredIntAttribute|error a = parseString("<r id=\"not-an-int\"/>");
    test:assertTrue(a is Error);
    test:assertEquals((<error>a).message(), expected);

    RequiredIntAttribute|error c = parseAsType(xml `<r id="not-an-int"/>`);
    test:assertTrue(c is Error);
    test:assertEquals((<error>c).message(), expected);

    // An optional attribute that does not convert is left out, as before attribute values were checked.
    OptionalIntAttribute b = check parseString("<r id=\"not-an-int\"/>");
    test:assertEquals(b, {});
    OptionalIntAttribute d = check parseAsType(xml `<r id="not-an-int"/>`);
    test:assertEquals(d, {});
    OptionalIntAttribute f = check parseString("<r id=\" 5 \"/>");
    test:assertEquals(f, {});
    OptionalIntAttribute g = check parseAsType(xml `<r id=""/>`);
    test:assertEquals(g, {});

    OptionalIntAttribute|error e = parseString("<r id=\"5\"/>");
    test:assertEquals(e, {id: 5});
}

type TextField record {|
    xml:Text t;
|};

@test:Config {groups: ["scalarConversion"]}
function testXmlTextField() {
    TextField|error a = parseAsType(xml `<r><t>plain</t></r>`);
    if a is error {
        test:assertFail(a.message());
    }
    test:assertTrue((<any>a.t) is xml:Text);
    test:assertEquals(a.t.toString(), "plain");

    TextField|error b = parseString("<r><t>plain</t></r>");
    if b is error {
        test:assertFail(b.message());
    }
    test:assertTrue((<any>b.t) is xml:Text);
    test:assertEquals(b.t.toString(), "plain");

    TextField|error c = parseAsType(xml `<r><t><b>x</b></t></r>`);
    test:assertTrue(c is Error);

    TextField|error d = parseString("<r><t><b>x</b></t></r>");
    test:assertTrue(d is Error);
}

type RenamedJson record {|
    @Name {value: "x-data"}
    json data;
|};

type RenamedAnydata record {|
    @Name {value: "x-data"}
    anydata data;
|};

@test:Config {groups: ["scalarConversion"]}
function testRenamedJsonAndAnydataFields() {
    RenamedJson|error a = parseAsType(xml `<r><x-data>1</x-data></r>`);
    test:assertEquals(a, {data: 1});

    RenamedAnydata|error b = parseAsType(xml `<r><x-data><k>v</k></x-data></r>`);
    test:assertEquals(b, {data: {k: "v"}});

    RenamedJson|error c = parseString("<r><x-data>1</x-data></r>");
    test:assertEquals(c, {data: 1});

    RenamedAnydata|error d = parseString("<r><x-data><k>v</k></x-data></r>");
    test:assertEquals(d, {data: {k: "v"}});
}

type TextArrayField record {|
    xml:Text[] t;
|};

@test:Config {groups: ["scalarConversion"]}
function testXmlTextArrayField() {
    TextArrayField|error a = parseAsType(xml `<r><t>one</t><t>two</t></r>`);
    if a is error {
        test:assertFail(a.message());
    }
    test:assertEquals(a.t.length(), 2);
    test:assertEquals(a.t[1].toString(), "two");

    TextArrayField|error b = parseString("<r><t>one</t><t>two</t></r>");
    if b is error {
        test:assertFail(b.message());
    }
    test:assertEquals(b.t.length(), 2);
    test:assertEquals(b.t[1].toString(), "two");

    TextArrayField|error c = parseAsType(xml `<r><t><b>x</b></t></r>`);
    test:assertTrue(c is Error);

    TextArrayField|error d = parseString("<r><t>one</t><t><b>x</b></t></r>");
    test:assertTrue(d is Error);
}

type XmlTextAlias xml:Text;

type TextOrElement record {|
    xml:Text|xml:Element t;
|};

type NilableTextAlias record {|
    XmlTextAlias? t;
|};

type FixedTextArray record {|
    xml:Text[1] t;
|};

@test:Config {groups: ["scalarConversion"]}
function testXmlTextFieldEdgeCases() returns error? {
    TextOrElement a = check parseAsType(xml `<r><t><b/></t></r>`);
    test:assertTrue((<any>a.t) is xml:Element);

    NilableTextAlias b = check parseAsType(xml `<r><t>plain</t></r>`);
    test:assertTrue((<any>b.t) is xml:Text);
    test:assertEquals((<xml>b.t).toString(), "plain");

    FixedTextArray c = check parseAsType(xml `<r><t>a</t><t><b/></t></r>`);
    test:assertEquals(c.t[0].toString(), "a");

    TextField d = check parseString("<r><t/></r>");
    test:assertEquals(d.t.toString(), "");
    TextField e = check parseAsType(xml `<r><t/></r>`);
    test:assertEquals(e.t.toString(), "");

    TextField f = check parseString("<r><t>a<!--c-->b</t></r>");
    test:assertEquals(f.t.toString(), "ab");
    TextField g = check parseAsType(xml `<r><t>a<!--c-->b</t></r>`);
    test:assertEquals(g.t.toString(), "ab");
}

type ClosedArrayUnion record {|
    int[1]|string[1] a;
|};

type RenamedJsonArray record {|
    @Name {value: "x-data"}
    json[] data;
|};

type NilableText record {|
    xml:Text? t;
|};

@test:Config {groups: ["scalarConversion"]}
function testScalarReviewRegressions() returns error? {
    ClosedArrayUnion a = check parseAsType(xml `<r><a>1</a><a>2</a></r>`);
    test:assertEquals(a, {a: [1]});

    RenamedJsonArray b = check parseAsType(xml `<r><x-data>1</x-data><x-data>2</x-data></r>`);
    test:assertEquals(b, {data: [1, 2]});

    NilableTextAlias|error c = parseAsType(xml `<r><t><b/></t></r>`);
    test:assertTrue(c is NilableTextAlias && c.t is ());

    NilableText d = check parseString("<r><t/></r>");
    test:assertTrue((<any>d.t) is xml:Text);
    test:assertEquals((<xml>d.t).toString(), "");

    NilableText|error e = parseString("<r><t><b>x</b></t></r>");
    test:assertTrue(e is Error);

    TextArrayField f = check parseString("<r><t>a</t><t/></r>");
    test:assertEquals(f.t.length(), 2);
    TextArrayField g = check parseAsType(xml `<r><t>a</t><t/></r>`);
    test:assertEquals(g.t.length(), 2);
    TextArrayField h = check parseString("<r><t/><t>b</t></r>");
    test:assertEquals(h.t.length(), 2);
    test:assertEquals(h.t[1].toString(), "b");
}

type NilableIntAttribute record {|
    @Attribute
    int? id;
|};

@test:Config {groups: ["scalarConversion"]}
function testUnconvertibleUnionAttributeValue() returns error? {
    // As before attribute values were checked, a nilable attribute field takes () for a value that does not convert.
    NilableIntAttribute a = check parseAsType(xml `<r id="abc"/>`);
    test:assertEquals(a, {id: ()});
    NilableIntAttribute b = check parseString("<r id=\"abc\"/>");
    test:assertEquals(b, {id: ()});
    NilableIntAttribute c = check parseString("<r id=\"\"/>");
    test:assertEquals(c, {id: ()});
    NilableIntAttribute d = check parseAsType(xml `<r id=""/>`);
    test:assertEquals(d, {id: ()});
}

type ClosedTextArrayUnion record {|
    xml:Text[1]|string[1] t;
|};

@test:Config {groups: ["scalarConversion"]}
function testXmlTextClosedArrayOverflowElement() returns error? {
    ClosedTextArrayUnion a = check parseAsType(xml `<r><t>a</t><t><b/></t></r>`);
    test:assertEquals(a.t.length(), 1);
    test:assertTrue((<any>a.t) is xml:Text[1]);
    test:assertEquals(a.t[0].toString(), "a");

    FixedTextArray b = check parseString("<r><t>a</t><t><b><c/></b>x</t></r>");
    test:assertEquals(b.t.length(), 1);
    test:assertEquals(b.t[0].toString(), "a");

    FixedTextArray|error c = parseString("<r><t>a</t><t><b/></t></r>", {allowDataProjection: false});
    test:assertTrue(c is Error);
    FixedTextArray|error d = parseAsType(xml `<r><t>a</t><t><b/></t></r>`, {allowDataProjection: false});
    test:assertTrue(d is Error);

    FixedTextArray|error e = parseString("<r><t>a</t><t/></r>", {allowDataProjection: false});
    test:assertTrue(e is Error);
    FixedTextArray|error f = parseAsType(xml `<r><t>a</t><t/></r>`, {allowDataProjection: false});
    test:assertTrue(f is Error);

    FixedTextArray g = check parseString("<r><t>a</t><t/></r>");
    test:assertEquals(g.t.length(), 1);
    test:assertEquals(g.t[0].toString(), "a");
}

type AnydataAttribute record {|
    @Attribute
    anydata id?;
|};

@test:Config {groups: ["scalarConversion"]}
function testAnydataAttribute() {
    AnydataAttribute|error a = parseString("<r id=\"1\"/>");
    test:assertEquals(a, {id: 1});
    AnydataAttribute|error b = parseAsType(xml `<r id="1"/>`);
    test:assertEquals(b, {id: 1});

    AnydataAttribute|error c = parseString("<r id=\"abc\"/>");
    test:assertEquals(c, {id: "abc"});
    AnydataAttribute|error d = parseAsType(xml `<r id="abc"/>`);
    test:assertEquals(d, {id: "abc"});
}

type EmptyStringAttributes record {|
    @Attribute
    string? name;
    @Attribute
    anydata tag;
    @Attribute
    int? code?;
    @Name {value: "user-id"}
    @Attribute
    int userId?;
|};

type RenamedRequiredAttribute record {|
    @Name {value: "user-id"}
    @Attribute
    int userId;
|};

@test:Config {groups: ["scalarConversion"]}
function testEmptyAttributeValues() returns error? {
    string input = "<r name=\"\" tag=\"\" code=\"\"/>";
    EmptyStringAttributes a = check parseString(input);
    test:assertEquals(a, {name: "", tag: ""});
    EmptyStringAttributes b = check parseAsType(check xml:fromString(input));
    test:assertEquals(b, {name: "", tag: ""});

    RenamedRequiredAttribute|error c = parseString("<r user-id=\"x\"/>");
    test:assertEquals((<error>c).message(), "attribute 'user-id' value 'x' cannot be converted into the type 'int'");
    RenamedRequiredAttribute|error d = parseAsType(xml `<r user-id="x"/>`);
    test:assertEquals((<error>d).message(), "attribute 'user-id' value 'x' cannot be converted into the type 'int'");
}

type DefaultedAttributes record {|
    @Attribute
    int? a = 3;
    @Attribute
    int b = 5;
|};

@test:Config {groups: ["scalarConversion"]}
function testUnconvertedAttributeKeepsDefaultAndNil() returns error? {
    string input = "<r a=\"\" b=\"abc\"/>";
    DefaultedAttributes a = check parseString(input);
    test:assertEquals(a, {a: 3, b: 5});
    DefaultedAttributes b = check parseAsType(check xml:fromString(input));
    test:assertEquals(b, {a: 3, b: 5});

    NilableIntAttribute c = check parseString("<r id=\" \"/>");
    test:assertEquals(c, {id: ()});
    NilableIntAttribute d = check parseAsType(xml `<r id="abc"/>`);
    test:assertEquals(d, {id: ()});
}
