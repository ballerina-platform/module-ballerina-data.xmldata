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

@Name {value: "Envelope"}
@Namespace {prefix: "soap", uri: "http://www.w3.org/2003/05/soap-envelope"}
type PrefixedEnvelope record {
    PrefixedBody Body;
};

@Namespace {prefix: "soap", uri: "http://www.w3.org/2003/05/soap-envelope"}
type PrefixedBody record {
    PhoneResponse CheckPhoneNumberResponse?;
};

type PhoneResponse record {
    string number;
};

@Name {value: "Envelope"}
@Namespace {uri: "http://www.w3.org/2003/05/soap-envelope"}
type UnprefixedEnvelope record {
    UnprefixedBody Body;
};

@Namespace {uri: "http://www.w3.org/2003/05/soap-envelope"}
type UnprefixedBody record {};

type PrefixedChildField record {|
    @Namespace {prefix: "p", uri: "example1.com"}
    PhoneResponse child;
|};

type NamespacePort record {|
    @Namespace {prefix: "p", uri: "example1.com"}
    record {}[] port;
|};

@test:Config {groups: ["namespacePrefix"]}
function testRecordPrefixDiffersFromDocumentPrefix() returns error? {
    string input = string `<s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope"><s:Body><CheckPhoneNumberResponse><number>1</number></CheckPhoneNumberResponse></s:Body></s:Envelope>`;
    PrefixedEnvelope a = check parseString(input);
    test:assertEquals(a, {Body: {CheckPhoneNumberResponse: {number: "1"}}});
    PrefixedEnvelope b = check parseAsType(check xml:fromString(input));
    test:assertEquals(b, {Body: {CheckPhoneNumberResponse: {number: "1"}}});

    string defaultNamespace = string `<Envelope xmlns="http://www.w3.org/2003/05/soap-envelope"><Body/></Envelope>`;
    PrefixedEnvelope c = check parseString(defaultNamespace);
    test:assertEquals(c, {Body: {}});
    PrefixedEnvelope d = check parseAsType(check xml:fromString(defaultNamespace));
    test:assertEquals(d, {Body: {}});

    UnprefixedEnvelope e = check parseAsType(check xml:fromString(input));
    test:assertEquals(e, {Body: {CheckPhoneNumberResponse: {number: 1}}});
    UnprefixedEnvelope f = check parseString(string `<s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope"><s:Body/></s:Envelope>`);
    test:assertEquals(f, {Body: {}});
}

@test:Config {groups: ["namespacePrefix"]}
function testNamespaceUriStillChecked() returns error? {
    string otherUri = string `<soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/"><soap:Body/></soap:Envelope>`;
    PrefixedEnvelope|error a = parseString(otherUri);
    test:assertTrue(a is Error);
    test:assertEquals((<error>a).message(), "namespace mismatched for the type: 'PrefixedEnvelope'");
    PrefixedEnvelope|error b = parseAsType(check xml:fromString(otherUri));
    test:assertTrue(b is Error);
    test:assertEquals((<error>b).message(), "namespace mismatched for the type: 'PrefixedEnvelope'");
}

@test:Config {groups: ["namespacePrefix"]}
function testPrefixCheckedWithSyntacticEquality() returns error? {
    string input = string `<s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope"><s:Body/></s:Envelope>`;
    PrefixedEnvelope|error a = parseString(input, {useSemanticEquality: false});
    test:assertTrue(a is Error);
    test:assertEquals((<error>a).message(), "namespace mismatched for the type: 'PrefixedEnvelope'");
    PrefixedEnvelope|error b = parseAsType(check xml:fromString(input), {useSemanticEquality: false});
    test:assertTrue(b is Error);
    test:assertEquals((<error>b).message(), "namespace mismatched for the type: 'PrefixedEnvelope'");

    string samePrefix = string `<soap:Envelope xmlns:soap="http://www.w3.org/2003/05/soap-envelope"><soap:Body/></soap:Envelope>`;
    PrefixedEnvelope c = check parseString(samePrefix, {useSemanticEquality: false});
    test:assertEquals(c, {Body: {}});
    PrefixedEnvelope d = check parseAsType(check xml:fromString(samePrefix), {useSemanticEquality: false});
    test:assertEquals(d, {Body: {}});
}

@test:Config {groups: ["namespacePrefix"]}
function testFieldPrefixDiffersFromDocumentPrefix() returns error? {
    string input = string `<A xmlns:ns1="example1.com" xmlns:ns2="example2.com"><ns1:port>1</ns1:port><ns2:port>2</ns2:port><ns1:port>3</ns1:port></A>`;
    NamespacePort a = check parseAsType(check xml:fromString(input));
    test:assertEquals(a, {port: [{"#content": 1}, {"#content": 3}]});
    NamespacePort b = check parseString(input);
    test:assertEquals(b, {port: [{"#content": 1}, {"#content": 3}]});
}


@test:Config {groups: ["namespacePrefix"]}
function testRecordFieldPrefixWithSyntacticEquality() returns error? {
    string input = string `<A xmlns:q="example1.com"><q:child><number>1</number></q:child></A>`;
    PrefixedChildField a = check parseString(input);
    test:assertEquals(a, {child: {number: "1"}});
    PrefixedChildField b = check parseAsType(check xml:fromString(input));
    test:assertEquals(b, {child: {number: "1"}});

    PrefixedChildField|error c = parseString(input, {useSemanticEquality: false});
    test:assertTrue(c is Error);
    test:assertEquals((<error>c).message(), "required field 'child' not present in XML");
    PrefixedChildField|error d = parseAsType(check xml:fromString(input), {useSemanticEquality: false});
    test:assertTrue(d is Error);
    test:assertEquals((<error>d).message(), "required field 'child' not present in XML");

    string samePrefix = string `<A xmlns:p="example1.com"><p:child><number>1</number></p:child></A>`;
    PrefixedChildField e = check parseString(samePrefix, {useSemanticEquality: false});
    test:assertEquals(e, {child: {number: "1"}});
    PrefixedChildField f = check parseAsType(check xml:fromString(samePrefix), {useSemanticEquality: false});
    test:assertEquals(f, {child: {number: "1"}});
}

@Name {value: "x"}
@Namespace {prefix: "a", uri: "u"}
type PrefixA record {|
    string v;
    "A" tag = "A";
|};

@Name {value: "x"}
@Namespace {prefix: "b", uri: "u"}
type PrefixB record {|
    string v;
    "B" tag = "B";
|};

@test:Config {groups: ["namespacePrefix"]}
function testUnionMemberWithMatchingPrefixIsPreferred() returns error? {
    string input = string `<b:x xmlns:b="u"><b:v>1</b:v></b:x>`;
    PrefixA|PrefixB a = check parseString(input);
    test:assertEquals(a, <PrefixB>{v: "1", tag: "B"});
    PrefixA|PrefixB b = check parseAsType(check xml:fromString(input));
    test:assertEquals(b, <PrefixB>{v: "1", tag: "B"});
}

@test:Config {groups: ["namespacePrefix"]}
function testUnionMemberMatchedByUriWhenNoPrefixMatches() returns error? {
    string input = string `<c:x xmlns:c="u"><c:v>1</c:v></c:x>`;
    PrefixA|PrefixB a = check parseString(input);
    test:assertEquals(a, <PrefixA>{v: "1", tag: "A"});
    PrefixA|PrefixB b = check parseAsType(check xml:fromString(input));
    test:assertEquals(b, <PrefixA>{v: "1", tag: "A"});
}

type PrefixItem record {|
    string v;
|};

type PrefixCode record {|
    int code;
|};

type PrefixUnionArrayField record {|
    @Namespace {prefix: "a", uri: "u"}
    PrefixItem[]|PrefixCode[] items;
|};

@test:Config {groups: ["namespacePrefix"]}
function testUnionArrayFieldMatchedByUri() returns error? {
    string input = string `<r xmlns:c="u"><c:items><v>1</v></c:items><c:items><v>2</v></c:items></r>`;
    PrefixUnionArrayField a = check parseString(input);
    test:assertEquals(a.items, [{v: "1"}, {v: "2"}]);
    PrefixUnionArrayField b = check parseAsType(check xml:fromString(input));
    test:assertEquals(b.items, [{v: "1"}, {v: "2"}]);
}

@test:Config {groups: ["namespacePrefix"]}
function testUnionWithFallbackMemberKeepsPrefixMatching() returns error? {
    string input = string `<c:x xmlns:c="u"><c:v>1</c:v></c:x>`;
    PrefixA|map<anydata> a = check parseString(input);
    test:assertTrue(a !is PrefixA);
    PrefixA|map<anydata> b = check parseAsType(check xml:fromString(input));
    test:assertTrue(b !is PrefixA);
}

@test:Config {groups: ["namespacePrefix"]}
function testUnionWithoutSemanticEqualityMatchesPrefix() returns error? {
    string input = string `<c:x xmlns:c="u"><c:v>1</c:v></c:x>`;
    PrefixA|PrefixB|Error a = parseString(input, {useSemanticEquality: false});
    test:assertTrue(a is Error);
    PrefixA|PrefixB|Error b = parseAsType(check xml:fromString(input), {useSemanticEquality: false});
    test:assertTrue(b is Error);
}
