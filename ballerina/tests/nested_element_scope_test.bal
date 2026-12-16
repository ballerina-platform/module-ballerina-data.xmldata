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

type CdataOpenArray record {|
    int x;
    int[]...;
|};

type CdataClosedArray record {|
    int x;
    int[2] y;
|};

type SplitTextStrings record {|
    string[] s;
|};

type SplitTextInts record {|
    int[] n;
|};

type DescriptionText record {|
    string description;
|};

@test:Config {groups: ["cdata"]}
function testCdataJoinsTheTextOfOneArrayMember() returns error? {
    string input = "<r><x>1</x><y>1<![CDATA[2]]></y><y>3</y></r>";
    check assertBothParsers(input, CdataOpenArray, {x: 1, y: [12, 3]});
    check assertBothParsers(input, CdataClosedArray, {x: 1, y: [12, 3]});
}

@test:Config {groups: ["cdata"]}
function testEmptyElementTakesTheFillerOfAClosedArray() returns error? {
    check assertBothParsers("<r><x>1</x><y/><y>5</y></r>", CdataClosedArray, {x: 1, y: [0, 5]});
}

@test:Config {groups: ["cdata"]}
function testCdataWithMarkupCharacters() returns error? {
    check assertBothParsers("<R><description>a &amp; <![CDATA[<b>]]></description></R>", DescriptionText,
            {description: "a & <b>"});
}

@test:Config {groups: ["cdata"]}
function testTextJoinedWithCdataKeepsEntityReferencesLiteral() returns error? {
    foreach [string, string] [input, text] in [["&amp;lt;<![CDATA[x]]>", "&lt;x"], ["x<![CDATA[&lt;]]>", "x&lt;"],
            ["&amp;amp;<![CDATA[&gt;]]>&lt;", "&amp;&gt;<"]] {
        check assertBothParsers("<R><description>" + input + "</description></R>", DescriptionText,
                {description: text});
        check assertBothParsers("<R><s>" + input + "</s></R>", SplitTextStrings, {s: [text]});
    }
}

@test:Config {groups: ["cdata"]}
function testCommentSplitTextOfArrayMembers() returns error? {
    check assertBothParsers("<R><s>a<!--c-->b</s><s>c</s></R>", SplitTextStrings, {s: ["ab", "c"]});
    check assertBothParsers("<R><n>5<!--c-->6</n></R>", SplitTextInts,
            "invalid type expected 'int[]' but found 'string'");
}

type ScopedOpen record {
    int b;
};

type ScopedIdWithRest record {|
    int id;
    anydata...;
|};

@test:Config {groups: ["nested-scope"]}
function testFieldsDoNotMatchElementsInsideUndeclaredElements() returns error? {
    check assertBothParsers("<R><x><b>1</b></x></R>", ScopedOpen, "required field 'b' not present in XML");
    check assertBothParsers("<R><x><y><id>5</id></y></x><id>1</id></R>", ScopedIdWithRest,
            {id: 1, x: {y: {id: 5}}});
    check assertBothParsers("<R><x><b>1</b></x><b>2</b></R>", ScopedOpen, {b: 2, x: {b: 1}});
    check assertBothParsers("<R><x><b>1</b></x><x><b>3</b></x><b>2</b></R>", ScopedOpen,
            {b: 2, x: [{b: 1}, {b: 3}]});
}

@test:Config {groups: ["nested-scope"]}
function testFieldsDoNotMatchElementsInsideUndeclaredMixedContent() returns error? {
    check assertBothParsers("<R><x>t<b>1</b></x><b>2</b></R>", ScopedOpen, {b: 2, x: "t"});
    check assertBothParsers("<R><x>t<b>1</b></x><b>2</b></R>", ScopedOpen, {b: 2, x: "t"},
            options = {allowDataProjection: false});
    check assertBothParsers("<R><x a=\"1\">t<b>1</b></x><b>2</b></R>", ScopedOpen,
            {b: 2, x: {a: 1, "#content": "t", b: 1}});
}

type SimpleFieldWithChild record {
    string a;
    int b;
};

type SimpleMember record {|
    int x;
|};

type SimpleOrRecord record {|
    string|SimpleMember a;
|};

@test:Config {groups: ["simple-field-children"]}
function testSimpleFieldKeepsItsOwnText() returns error? {
    check assertBothParsers("<R><a>t<x/>u</a><b>1</b></R>", SimpleFieldWithChild, {a: "tu", b: 1});
    check assertBothParsers("<R><a>t<x><a>z</a></x>u</a><b>1</b></R>", SimpleFieldWithChild, {a: "tu", b: 1});
    check assertBothParsers("<R><description>Hello <b>w</b>!</description></R>", DescriptionText,
            {description: "Hello !"});
}

@test:Config {groups: ["simple-field-children"]}
function testSimpleArrayMemberKeepsItsOwnText() returns error? {
    check assertBothParsers("<R><s>a<x>q</x>b</s><s>c</s></R>", SplitTextStrings, {s: ["ab", "c"]});
    check assertBothParsers("<R><n>1<x/></n><n><x/>2</n></R>", SplitTextInts, {n: [1, 2]});
    check assertBothParsers("<R><n>1<x/>2</n></R>", SplitTextInts, "invalid type expected 'int[]' but found 'string'");
}

@test:Config {groups: ["simple-field-children"]}
function testSimpleFieldWithChildWithoutProjection() returns error? {
    check assertBothParsers("<R><a>t<x/>u</a><b>1</b></R>", SimpleFieldWithChild,
            "field 'a' cannot be converted into the type 'string'", options = {allowDataProjection: false});
}

@test:Config {groups: ["simple-field-children"]}
function testUnionFieldPrefersTheMemberThatHoldsChildElements() returns error? {
    check assertBothParsers("<R><a><x>1</x></a></R>", SimpleOrRecord, {a: {x: 1}});
    check assertBothParsers("<R><a>t</a></R>", SimpleOrRecord, {a: "t"});
}

type SimpleOrRecordArray record {|
    (int|SimpleMember)[] a;
|};

type SimpleOrRecordClosedArray record {|
    (int|SimpleMember)[2] a;
|};

@test:Config {groups: ["simple-field-children"]}
function testUnionArrayMemberPrefersTheMemberThatHoldsChildElements() returns error? {
    check assertBothParsers("<R><a><x>1</x></a><a>2</a></R>", SimpleOrRecordArray, {a: [{x: 1}, 2]});
    check assertBothParsers("<R><a><x>1</x></a><a><x>2</x></a></R>", SimpleOrRecordClosedArray,
            {a: [{x: 1}, {x: 2}]});
}

type SimpleOrRecordRest record {|
    (string|SimpleMember)...;
|};

@test:Config {groups: ["simple-field-children"]}
function testUnionMembersThatDropChildElementsNeedText() returns error? {
    check assertBothParsers("<R><a><x>bad</x></a></R>", SimpleOrRecordArray,
            "field 'a' cannot be converted into the type '(int|data.xmldata:SimpleMember)[]'");
    check assertBothParsers("<R><a>3<x>bad</x></a></R>", SimpleOrRecordArray, {a: [3]});
    check assertBothParsers("<R><y>t<x>1</x></y></R>", SimpleOrRecordRest, {y: {x: 1}});
}

type SplitTextUnion record {|
    int|string a;
|};

type SplitTextUnionArray record {|
    (int|string)[] s;
|};

type SplitTextRestArray record {|
    string[]...;
|};

@test:Config {groups: ["simple-field-children"]}
function testSplitTextTakesTheStringMemberOfAUnion() returns error? {
    check assertBothParsers("<R><a>1<x/>2</a></R>", SplitTextUnion, {a: "12"});
    check assertBothParsers("<R><a>1<!--c-->2</a></R>", SplitTextUnion, {a: "12"});
    check assertBothParsers("<R><a>12</a></R>", SplitTextUnion, {a: 12});
    check assertBothParsers("<R><s>1<!--c-->2</s><s>3</s></R>", SplitTextUnionArray, {s: ["12", 3]});
    check assertBothParsers("<R><x>a<!--c-->b</x></R>", SplitTextRestArray, {x: ["ab"]});
}

type CdataInt record {|
    int a;
|};

@test:Config {groups: ["cdata"]}
function testIndentationAroundCdataIsDropped() returns error? {
    check assertBothParsers("<R><a>\n  <![CDATA[5]]>\n</a></R>", CdataInt, {a: 5});
    check assertBothParsers("<R><description>\n  <![CDATA[<b>]]>\n</description></R>", DescriptionText,
            {description: "<b>"});
    check assertBothParsers("<R><description>a <![CDATA[b]]></description></R>", DescriptionText,
            {description: "a b"});
    check assertBothParsers("<R><description>x<![CDATA[ ]]>y</description></R>", DescriptionText,
            {description: "x y"});
    check assertBothParsers("<R><description><![CDATA[a]]> <![CDATA[b]]></description></R>", DescriptionText,
            {description: "a b"});
    check assertBothParsers("<R><description>x<![CDATA[ ]]></description></R>", DescriptionText,
            {description: "x "});
    check assertBothParsers("<R><description>\n  <![CDATA[ x ]]>\n</description></R>", DescriptionText,
            {description: " x "});
    check assertBothParsers("<R><description><![CDATA[x]]> <!--c-->y</description></R>", DescriptionText,
            {description: "x y"});
    check assertBothParsers("<R><description>x<![CDATA[\n]]></description></R>", DescriptionText,
            {description: "x"});
    check assertBothParsers("<R><a>5<![CDATA[\n]]></a></R>", CdataInt, {a: 5});
}

@test:Config {groups: ["simple-field-children"]}
function testRequiredScalarFieldWithoutText() returns error? {
    foreach string input in ["<R><a/></R>", "<R><a><x>7</x></a></R>"] {
        check assertBothParsers(input, CdataInt, "field 'a' cannot be converted into the type 'int'");
    }
}
