// Copyright (c) 2026, WSO2 LLC. (https://www.wso2.com).
//
// WSO2 LLC. licenses this file to you under the Apache License,
// Version 2.0 (the "License"); you may not use this file except
// in compliance with the License.
// You may obtain a copy of the License at
//
//    http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing,
// software distributed under the License is distributed on an
// "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
// KIND, either express or implied. See the License for the
// specific language governing permissions and limitations
// under the License.

import ballerina/data.xmldata;

type RecordOrMap record {|string a;|}|map<int>;

const XML_STRING = "<Data><a>1</a></Data>";

type Holder record {
    RecordOrMap|error defaultValue = xmldata:parseString(XML_STRING);
};

function take(RecordOrMap|error value) {
}

function nested(boolean flag) {
    take(xmldata:parseString(XML_STRING));
    if flag {
        RecordOrMap|error inBlock = xmldata:parseString(XML_STRING);
        take(inBlock);
    }
}

function returned() returns RecordOrMap|error {
    return xmldata:parseString(XML_STRING);
}

RecordOrMap|error moduleLevel = xmldata:parseString(XML_STRING);

type Person record {|
    string name;
|};

type PersonMap map<string>;

type PersonOrMap Person|record {|int id;|};

function takePerson(Person person) {
}

function validCalls(xml value) returns error? {
    takePerson(check xmldata:parseString(XML_STRING));
    if true {
        Person inBlock = check xmldata:parseString(XML_STRING);
        takePerson(inBlock);
    }
    int count = check xmldata:transform(value, `count(//a)`);
    takePerson({name: count.toString()});
}

function validReturn() returns PersonMap|error {
    return xmldata:parseString(XML_STRING);
}

function validAliasReturn() returns PersonOrMap|error {
    return xmldata:parseString(XML_STRING);
}

function validTransformReturn(xml value) returns int|error {
    return xmldata:transform(value, `count(//a)`);
}

function takeMap(map<int> value) {
}

function transformCalls(xml value, boolean flag) returns error? {
    if flag {
        boolean|int|error nested = xmldata:transform(value, `count(//a)`);
        if nested is int {
            takeMap({count: nested});
        }
    }
    takeMap(check xmldata:transform(value, `count(//a)`));
}

function topLevelLocal() {
    RecordOrMap|error topLevel = xmldata:parseString(XML_STRING);
    RecordOrMap|error split =
        xmldata:parseString(XML_STRING);
    take(topLevel);
    take(split);
}

function explicitTypedesc(boolean flag) returns error? {
    anydata|error topLevel = xmldata:parseString(XML_STRING, {}, Person);
    if flag {
        anydata|error inBlock = xmldata:parseString(XML_STRING, {}, Person);
        takePerson(check inBlock.ensureType());
    }
    takePerson(check topLevel.ensureType());
}

anydata|error moduleExplicitTypedesc = xmldata:parseString(XML_STRING, {}, Person);

function transformAnydataReturn(xml value) returns anydata|error {
    return xmldata:transform(value, `count(//a)`);
}

function transformJsonReturn(xml value) returns json|error {
    return xmldata:transform(value, `count(//a)`);
}

function takeJson(json value) {
}

function transformOverlappingTypes(xml value, boolean flag) returns error? {
    takeJson(check xmldata:transform(value, `count(//a)`));
    anydata topLevel = check xmldata:transform(value, `count(//a)`);
    int|map<int> intOrMap = check xmldata:transform(value, `count(//a)`);
    if flag {
        json inBlock = check xmldata:transform(value, `count(//a)`);
        takeJson(inBlock);
    }
}

anydata moduleTransform = checkpanic xmldata:transform(xml `<a/>`, `count(//a)`);

type Maps map<int>|map<string>;

type RecordOrMaps record {|string a;|}|Maps;

function nestedUnionAlias() returns RecordOrMaps|error {
    return xmldata:parseString(XML_STRING);
}

function readonlyTarget() returns (readonly & Person)|error {
    return xmldata:parseString(XML_STRING);
}

function mapOfDuplicateNames() returns record {|string a;|}|map<record {|
            @xmldata:Name {value: "b"}
            string a;
            string b;
        |}>|error {
    return xmldata:parseString(XML_STRING);
}

type Node record {|string name;|}|map<Node>;

function recursiveTarget() returns Node|error {
    return xmldata:parseString(XML_STRING);
}
