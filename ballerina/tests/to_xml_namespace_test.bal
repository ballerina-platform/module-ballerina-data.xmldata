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

type NamespacedIntArray record {
    @Namespace {uri: "http://www.example.com", prefix: "ex"}
    int[] name;
};

type NamespacedRenamedArray record {
    @Namespace {uri: "http://www.example.com", prefix: "ex"}
    @Name {value: "item"}
    string[] items;
};

@test:Config {groups: ["toXmlNamespace"]}
function testArrayFieldNamespace() returns error? {
    NamespacedIntArray a = {name: [1, 2]};
    xml result = check toXml(a);
    test:assertEquals(result, xml `<NamespacedIntArray><ex:name xmlns:ex="http://www.example.com">1</ex:name><ex:name xmlns:ex="http://www.example.com">2</ex:name></NamespacedIntArray>`);

    NamespacedRenamedArray b = {items: ["x"]};
    xml renamed = check toXml(b);
    test:assertEquals(renamed, xml `<NamespacedRenamedArray><ex:item xmlns:ex="http://www.example.com">x</ex:item></NamespacedRenamedArray>`);

    NamespacedIntArray|error back = parseAsType(result);
    test:assertEquals(back, {name: [1, 2]});
}

@Namespace {prefix: "wsa", uri: "http://www.w3.org/2005/08/addressing"}
type WsaReplyTo record {
    @Namespace {prefix: "wsa", uri: "http://www.w3.org/2005/08/addressing"}
    string Address;
};

@Namespace {prefix: "htng", uri: "http://htng.org/PWSWG/2007/02/AsyncHeaders"}
type HtngReplyTo record {
    @Namespace {prefix: "htng", uri: "http://htng.org/PWSWG/2007/02/AsyncHeaders"}
    string Address;
};

@Name {value: "soap"}
type SoapHeader record {
    (HtngReplyTo|WsaReplyTo)[] ReplyTo;
};

@test:Config {groups: ["toXmlNamespace"]}
function testUnionArrayMembersKeepTheirNamespaces() returns error? {
    SoapHeader mixed = {ReplyTo: [<WsaReplyTo>{Address: "w1"}, <HtngReplyTo>{Address: "h"}, <WsaReplyTo>{Address: "w2"}]};
    xml result = check toXml(mixed);
    test:assertEquals(result, xml `<soap><wsa:ReplyTo xmlns:wsa="http://www.w3.org/2005/08/addressing"><wsa:Address>w1</wsa:Address></wsa:ReplyTo><htng:ReplyTo xmlns:htng="http://htng.org/PWSWG/2007/02/AsyncHeaders"><htng:Address>h</htng:Address></htng:ReplyTo><wsa:ReplyTo xmlns:wsa="http://www.w3.org/2005/08/addressing"><wsa:Address>w2</wsa:Address></wsa:ReplyTo></soap>`);

    SoapHeader single = {ReplyTo: [<WsaReplyTo>{Address: "w"}]};
    xml singleResult = check toXml(single);
    test:assertEquals(singleResult, xml `<soap><wsa:ReplyTo xmlns:wsa="http://www.w3.org/2005/08/addressing"><wsa:Address>w</wsa:Address></wsa:ReplyTo></soap>`);
}

type NilableNamespacedArray record {
    @Namespace {uri: "http://www.example.com", prefix: "ex"}
    int?[] a;
};

type PlainItem record {
    string v;
};

type NamespacedRecordArray record {
    @Namespace {uri: "http://www.example.com", prefix: "ex"}
    PlainItem[] items;
};

@Name {value: "Foo"}
type RenamedA record {
    string a;
};

@Name {value: "Foo"}
type RenamedB record {
    string b;
};

type ClosedRenamedUnion record {|
    (RenamedA|RenamedB)[] r;
|};

type ReplyOrMap record {
    (WsaReplyTo|map<string>)[] ReplyTo;
};

@test:Config {groups: ["toXmlNamespace"]}
function testToXmlNamespaceReviewCases() returns error? {
    NilableNamespacedArray a = {a: [1, ()]};
    xml nilResult = check toXml(a);
    test:assertEquals(nilResult, xml `<NilableNamespacedArray><ex:a xmlns:ex="http://www.example.com">1</ex:a></NilableNamespacedArray>`);

    NamespacedRecordArray b = {items: [{v: "x"}]};
    xml recordResult = check toXml(b);
    test:assertEquals(recordResult.toString(), string `<NamespacedRecordArray><ex:items xmlns:ex="http://www.example.com"><v>x</v></ex:items></NamespacedRecordArray>`);

    map<string> userMap = {k: "v"};
    ReplyOrMap c = {ReplyTo: [<WsaReplyTo>{Address: "w"}, userMap]};
    xml mixedResult = check toXml(c);
    test:assertEquals(mixedResult, xml `<ReplyOrMap><wsa:ReplyTo xmlns:wsa="http://www.w3.org/2005/08/addressing"><wsa:Address>w</wsa:Address></wsa:ReplyTo><ReplyTo><k>v</k></ReplyTo></ReplyOrMap>`);
    test:assertEquals(userMap, {k: "v"});

    ClosedRenamedUnion f = {r: [<RenamedA>{a: "1"}, <RenamedB>{b: "2"}]};
    xml renamedMembers = check toXml(f);
    test:assertEquals(renamedMembers.toString(), "<ClosedRenamedUnion><Foo><a>1</a></Foo><Foo><b>2</b></Foo></ClosedRenamedUnion>");
}
