/*
 * Copyright (c) 2023, WSO2 LLC. (https://www.wso2.com).
 *
 * WSO2 LLC. licenses this file to you under the Apache License,
 * Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

package io.ballerina.lib.data.xmldata.xml;

import io.ballerina.lib.data.xmldata.FromString;
import io.ballerina.lib.data.xmldata.io.XmlInputReader;
import io.ballerina.lib.data.xmldata.utils.Constants;
import io.ballerina.lib.data.xmldata.utils.DataUtils;
import io.ballerina.lib.data.xmldata.utils.DiagnosticErrorCode;
import io.ballerina.lib.data.xmldata.utils.DiagnosticLog;
import io.ballerina.lib.data.xmldata.utils.QualifiedName;
import io.ballerina.lib.data.xmldata.utils.QualifiedNameFactory;
import io.ballerina.lib.data.xmldata.utils.QualifiedNameMap;
import io.ballerina.lib.data.xmldata.utils.xsd.ModelGroupInfo;
import io.ballerina.runtime.api.creators.TypeCreator;
import io.ballerina.runtime.api.creators.ValueCreator;
import io.ballerina.runtime.api.flags.SymbolFlags;
import io.ballerina.runtime.api.types.ArrayType;
import io.ballerina.runtime.api.types.Field;
import io.ballerina.runtime.api.types.MapType;
import io.ballerina.runtime.api.types.PredefinedTypes;
import io.ballerina.runtime.api.types.RecordType;
import io.ballerina.runtime.api.types.Type;
import io.ballerina.runtime.api.types.TypeTags;
import io.ballerina.runtime.api.types.UnionType;
import io.ballerina.runtime.api.types.XmlNodeType;
import io.ballerina.runtime.api.utils.StringUtils;
import io.ballerina.runtime.api.utils.TypeUtils;
import io.ballerina.runtime.api.utils.ValueUtils;
import io.ballerina.runtime.api.utils.XmlUtils;
import io.ballerina.runtime.api.values.BArray;
import io.ballerina.runtime.api.values.BError;
import io.ballerina.runtime.api.values.BMap;
import io.ballerina.runtime.api.values.BString;
import io.ballerina.runtime.api.values.BTypedesc;
import io.ballerina.runtime.api.values.BXml;
import io.ballerina.runtime.api.values.BXmlItem;
import io.ballerina.runtime.api.values.BXmlSequence;

import java.io.Reader;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import javax.xml.namespace.QName;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import javax.xml.stream.util.StreamReaderDelegate;

import static io.ballerina.lib.data.xmldata.utils.Constants.ENABLE_CONSTRAINT_VALIDATION;
import static io.ballerina.lib.data.xmldata.utils.XsdUtils.initializeXsdInformation;
import static io.ballerina.lib.data.xmldata.utils.XsdUtils.popXsdValidationStacks;
import static io.ballerina.lib.data.xmldata.utils.XsdUtils.updateElementOccurrence;
import static io.ballerina.lib.data.xmldata.utils.XsdUtils.validateCurrentElementInfo;
import static io.ballerina.lib.data.xmldata.utils.XsdUtils.validateElementInfoStack;
import static io.ballerina.lib.data.xmldata.utils.XsdUtils.validateModelGroupInfoStack;
import static io.ballerina.lib.data.xmldata.utils.XsdUtils.validateModelGroupStack;
import static javax.xml.stream.XMLStreamConstants.CDATA;
import static javax.xml.stream.XMLStreamConstants.CHARACTERS;
import static javax.xml.stream.XMLStreamConstants.COMMENT;
import static javax.xml.stream.XMLStreamConstants.DTD;
import static javax.xml.stream.XMLStreamConstants.END_DOCUMENT;
import static javax.xml.stream.XMLStreamConstants.END_ELEMENT;
import static javax.xml.stream.XMLStreamConstants.ENTITY_REFERENCE;
import static javax.xml.stream.XMLStreamConstants.PROCESSING_INSTRUCTION;
import static javax.xml.stream.XMLStreamConstants.SPACE;
import static javax.xml.stream.XMLStreamConstants.START_ELEMENT;
import static io.ballerina.lib.data.xmldata.utils.DataUtils.XmlParserData;
import static io.ballerina.lib.data.xmldata.utils.QualifiedName.AttributeState.ATTRIBUTE;
import static io.ballerina.lib.data.xmldata.utils.QualifiedName.AttributeState.ELEMENT;
import static io.ballerina.lib.data.xmldata.utils.QualifiedName.AttributeState.NOT_DEFINED;

/**
 * Convert Xml string to a ballerina record.
 *
 * @since 0.1.0
 */
class XmlParser {

    // XMLInputFactory2
    private static final XMLInputFactory xmlInputFactory;

    static {
        xmlInputFactory = XMLInputFactory.newInstance();
        xmlInputFactory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
    }

    private static final Object NO_REST_VALUE = new Object();

    private DepthTrackingStreamReader xmlStreamReader;
    private Object restValueBeforeElement = NO_REST_VALUE;
    private long restArrayLengthBeforeElement;
    private boolean isSimpleRestElementOpen;
    private BString pendingRepeatedRestField;
    static final long MAX_EXPANDED_CHARACTERS = 10_000_000L;
    static final long EXPANSION_FACTOR = 10L;
    public static final String PARSE_ERROR = DiagnosticLog.PARSE_ERROR;
    public static final String PARSE_ERROR_PREFIX = DiagnosticLog.PARSE_ERROR_PREFIX;

    XmlParser(XmlInputReader input) {
        try {
            xmlStreamReader = new DepthTrackingStreamReader(
                    new ExpansionLimitingStreamReader(xmlInputFactory.createXMLStreamReader(input), input));
        } catch (XMLStreamException e) {
            handleXMLStreamException(e);
        }
    }

    public static Object parse(Reader reader, BMap<BString, Object> options, BTypedesc typed) {
        Object convertedValue = parse(reader, options, typed.getDescribingType());
        if (convertedValue instanceof BError) {
            return convertedValue;
        }
        return DataUtils.validateConstraints(convertedValue, typed,
                (Boolean) options.get(ENABLE_CONSTRAINT_VALIDATION));
    }

    public static Object parse(Reader reader, BMap<BString, Object> options, Type type) {
        try {
            XmlParserData xmlParserData = new XmlParserData();
            XmlInputReader input = new XmlInputReader(reader);
            if (DataUtils.requiresXmlTree(type)) {
                String xmlStr = DataUtils.generateStringFromXmlReader(input);
                if (xmlStr.contains("<!DOCTYPE")) {
                    checkExpansionLimit(xmlStr);
                }
                BXml xmlValue;
                try {
                    xmlValue = XmlUtils.parse(xmlStr);
                } catch (BError e) {
                    return DiagnosticLog.toParseError(e);
                }
                return XmlTraversal.traverse(xmlValue, options, type);
            }

            updateOptions(options, xmlParserData);
            XmlParser xmlParser = new XmlParser(input);
            return xmlParser.parse(type, xmlParserData);
        } catch (BError e) {
            return DiagnosticLog.toXmlError(e);
        } catch (Throwable e) {
            return DiagnosticLog.error(DiagnosticErrorCode.XML_PARSE_ERROR, e.getMessage());
        }
    }

    // The runtime builds the xml value of a union target without a limit, so the document is read once to check it.
    private static void checkExpansionLimit(String xmlStr) {
        XmlParser xmlParser = new XmlParser(new XmlInputReader(new StringReader(xmlStr)));
        XMLStreamReader reader = xmlParser.xmlStreamReader;
        try {
            while (reader.hasNext()) {
                int event = reader.next();
                if (event == START_ELEMENT) {
                    for (int i = 0; i < reader.getAttributeCount(); i++) {
                        reader.getAttributeValue(i);
                    }
                } else if (event == CHARACTERS || event == CDATA || event == SPACE) {
                    reader.getText();
                }
            }
        } catch (XMLStreamException e) {
            xmlParser.handleXMLStreamException(e);
        } finally {
            try {
                reader.close();
            } catch (XMLStreamException e) {
                // The document was already read; a failure to release the reader does not change the result.
            }
        }
    }

    // Only internal entities are replaced; a reference left in the document cannot be converted.
    private BError unresolvedEntityError() {
        return DiagnosticLog.createXmlError(PARSE_ERROR_PREFIX + "unresolved entity reference '"
                + xmlStreamReader.getLocalName() + "'");
    }

    private static void updateOptions(BMap<BString, Object> options, XmlParserData xmlParserData) {
        xmlParserData.attributePrefix = options.get(Constants.ATTRIBUTE_PREFIX).toString();
        xmlParserData.textFieldName = options.get(Constants.TEXT_FIELD_NAME).toString();
        xmlParserData.allowDataProjection = (boolean) options.get(Constants.ALLOW_DATA_PROJECTION);
        xmlParserData.useSemanticEquality = (boolean) options.get(Constants.USE_SEMANTIC_EQUALITY);
    }

    private void handleXMLStreamException(Exception e) {
        String reason = e.getCause() == null ? e.getMessage() : e.getCause().getMessage();
        if (reason == null) {
            throw DiagnosticLog.createXmlError(PARSE_ERROR);
        }
        throw DiagnosticLog.createXmlError(PARSE_ERROR_PREFIX + reason);
    }

    public Object parse(Type type, XmlParserData xmlParserData) {
        if (type.getTag() != TypeTags.RECORD_TYPE_TAG) {
            throw DiagnosticLog.error(DiagnosticErrorCode.INVALID_TYPE, Constants.RECORD, type.getName());
        }
        xmlParserData.rootRecord = (RecordType) type;
        Object result = parse(xmlParserData);
        reset(xmlParserData);
        return result;
    }

    private void reset(XmlParserData xmlParserData) {
        xmlParserData.fieldHierarchy.clear();
        xmlParserData.visitedFieldHierarchy.clear();
        xmlParserData.attributeHierarchy.clear();
        xmlParserData.restTypes.clear();
        xmlParserData.nodesStack.clear();
        xmlParserData.parents.clear();
        xmlParserData.parentDepths.clear();
        xmlParserData.siblings.clear();
        xmlParserData.recordTypeStack.clear();
        xmlParserData.restFieldsPoints.clear();
        xmlParserData.arrayIndexes.clear();
        xmlParserData.closedRestArrayLengths.clear();
    }

    public Object parse(XmlParserData xmlParserData) {
        try {
            parseRootElement(xmlStreamReader, xmlParserData);

            boolean readNext = false;
            int next;
            while (xmlStreamReader.hasNext()) {
                if (readNext) {
                    next = xmlStreamReader.getEventType();
                } else {
                    next = xmlStreamReader.next();
                }
                readNext = parseXmlElements(next, xmlParserData);
            }
        } catch (NumberFormatException e) {
            throw DiagnosticLog.createXmlError(PARSE_ERROR_PREFIX + e);
        } catch (BError e) {
            throw e;
        } catch (Exception e) {
            handleXMLStreamException(e);
        }

        validateElementInfoStack(xmlParserData);
        validateModelGroupInfoStack(xmlParserData);
        return xmlParserData.currentNode;
    }

    private boolean parseXmlElements(int next, XmlParserData xmlParserData) throws XMLStreamException {
        switch (next) {
            case START_ELEMENT -> readElement(xmlStreamReader, xmlParserData);
            case END_ELEMENT -> endElement(xmlStreamReader, xmlParserData);
            case CHARACTERS, CDATA -> {
                readText(xmlStreamReader, xmlParserData);
                return true;
            }
            case END_DOCUMENT -> buildDocument(xmlParserData);
            case PROCESSING_INSTRUCTION, COMMENT, DTD, SPACE -> { } // Ignore
            case ENTITY_REFERENCE -> throw unresolvedEntityError();
            default -> {
                assert false;
            }
        }
        return false;
    }

    public void parseRecordRest(XmlParserData xmlParserData) {
        int startDepth = xmlStreamReader.getDepth();
        try {
            boolean readNext = false;
            int next;
            while (xmlStreamReader.hasNext()) {
                if (readNext) {
                    next = xmlStreamReader.getEventType();
                } else {
                    next = xmlStreamReader.next();
                }

                // Terminate the record rest field parsing if the end element is reached.
                if (next == END_ELEMENT) {
                    if (xmlStreamReader.getDepth() == startDepth) {
                        validateCurrentElementInfo(xmlParserData);
                        validateRequiredFields(xmlParserData);
                        popExpectedTypeStacks(xmlParserData);
                        break;
                    }
                }
                readNext = parseXmlElements(next, xmlParserData);
            }
        } catch (BError e) {
            throw e;
        } catch (Exception e) {
            handleXMLStreamException(e);
        }
    }

    private void parseRootElement(XMLStreamReader xmlStreamReader,
                                  XmlParserData xmlParserData) throws XMLStreamException {
        if (xmlStreamReader.hasNext()) {
            int next = xmlStreamReader.next();
            if (next == COMMENT || next == PROCESSING_INSTRUCTION || next == DTD || next == SPACE) {
                parseRootElement(xmlStreamReader, xmlParserData);
                return;
            } else if (next != START_ELEMENT) {
                throw DiagnosticLog.error(DiagnosticErrorCode.XML_ROOT_MISSING);
            }
        }

        RecordType rootRecord = xmlParserData.rootRecord;
        xmlParserData.currentNode = ValueCreator.createRecordValue(rootRecord.getPackage(), rootRecord.getName());
        boolean useSemanticEquality = xmlParserData.useSemanticEquality;
        QualifiedName elementQName = getElementName(xmlStreamReader, useSemanticEquality);
        DataUtils.validateAndGetXmlNameFromRecordAnnotation(rootRecord, rootRecord.getName(), elementQName,
                        useSemanticEquality);
        DataUtils.validateTypeNamespace(elementQName.getPrefix(), elementQName.getNamespaceURI(), rootRecord,
                useSemanticEquality);

        // Keep track of fields and attributes
        xmlParserData.recordTypeStack.push(rootRecord);
        updateExpectedTypeStacks(rootRecord, xmlParserData);
        initializeXsdInformation(rootRecord, xmlParserData);
        handleAttributes(xmlStreamReader, xmlParserData);
        xmlParserData.arrayIndexes.push(new HashMap<>());
    }

    @SuppressWarnings("unchecked")
    private void readText(XMLStreamReader xmlStreamReader, XmlParserData xmlParserData) throws XMLStreamException {
        updateCurrentNodeWithText(readJoinedText(xmlStreamReader), xmlParserData);
    }

    @SuppressWarnings("unchecked")
    private void updateCurrentNodeWithText(TextValue textValue, XmlParserData xmlParserData) {
        Field currentField = xmlParserData.currentField;
        String text = textValue.text;

        if (text.strip().isBlank()
                && (currentField == null || !DataUtils.isXmlTextType(currentField.getFieldType()))) {
            return;
        }

        String textFieldName = xmlParserData.textFieldName;
        boolean isContentOfCurrentNode = currentField == null;
        if (isContentOfCurrentNode) {
            QualifiedName contentQName = QualifiedNameFactory.createQualifiedName("", textFieldName, "",
                    xmlParserData.useSemanticEquality);
            if (!xmlParserData.fieldHierarchy.peek().contains(contentQName)) {
                Type restType = xmlParserData.restTypes.peek();
                if (xmlParserData.visitedFieldHierarchy.peek().contains(contentQName)) {
                    currentField = xmlParserData.visitedFieldHierarchy.peek().get(contentQName);
                } else if (restType != null && addContentToRestField(text, restType, xmlParserData)) {
                    return;
                } else if (!xmlParserData.allowDataProjection) {
                    throw DiagnosticLog.error(DiagnosticErrorCode.UNDEFINED_FIELD, textFieldName,
                            xmlParserData.rootRecord);
                } else {
                    return;
                }
            } else {
                currentField = xmlParserData.fieldHierarchy.peek().remove(contentQName);
            }
        }

        BString bText = StringUtils.fromString(text);
        String fieldName = currentField.getFieldName();
        BString bFieldName = StringUtils.fromString(fieldName);
        Type fieldType = TypeUtils.getReferredType(currentField.getFieldType());

        Type textType = fieldType;
        if (textValue.isCommentInTheMiddle && !DataUtils.isXmlTextType(fieldType)) {
            if (!DataUtils.canHoldString(DataUtils.getArrayMemberOrType(fieldType))) {
                throw DiagnosticLog.error(DiagnosticErrorCode.INVALID_TYPE, fieldType, PredefinedTypes.TYPE_STRING);
            }
            textType = DataUtils.getSplitTextType(fieldType);
        }

        if (DataUtils.isXmlElementValueType(fieldType)) {
            xmlParserData.currentNode.put(bFieldName, convertTextToXml(text, fieldName, fieldType));
            return;
        }

        Object temp = xmlParserData.currentNode.get(bFieldName);
        if (temp instanceof BArray && !DataUtils.isAnydataOrJson(fieldType.getTag())) {
            if (fieldName.equals(textFieldName)) {
                xmlParserData.currentNode.put(bFieldName, convertStringToRestExpType(bText, fieldType));
                return;
            }

            ArrayType arrayType = (ArrayType) fieldType;
            int currentIndex = xmlParserData.arrayIndexes.peek().get(fieldName);
            if (arrayType.getState() == ArrayType.ArrayState.CLOSED
                    && arrayType.getSize() <= currentIndex) {
                DataUtils.logArrayMismatchErrorIfProjectionNotAllowed(xmlParserData.allowDataProjection);
                return;
            }

            ((BArray) xmlParserData.currentNode.get(bFieldName)).add(currentIndex,
                    convertStringToRestExpType(bText, textType));
            return;
        }

        switch (fieldType.getTag()) {
            case TypeTags.RECORD_TYPE_TAG -> handleContentFieldInRecordType((RecordType) fieldType, bText,
                    xmlParserData);
            case TypeTags.ARRAY_TAG ->
                    addTextToCurrentNodeIfExpTypeIsArray((ArrayType) fieldType, bFieldName, bText, xmlParserData);
            case TypeTags.ANYDATA_TAG, TypeTags.JSON_TAG -> {
                if (isContentOfCurrentNode) {
                    xmlParserData.currentNode.put(bFieldName, convertStringToRestExpType(bText, fieldType));
                } else {
                    convertTextAndUpdateCurrentNode(xmlParserData.currentNode,
                            (BMap<BString, Object>) xmlParserData.nodesStack.pop(),
                            bFieldName, bText, fieldType, xmlParserData);
                }
            }
            default -> xmlParserData.currentNode.put(bFieldName, convertStringToRestExpType(bText, textType));
        }
    }

    // As in parseAsType, the text goes into the first non-array xml member of the type that can hold it.
    private static Object convertTextToXml(String text, String fieldName, Type fieldType) {
        List<Type> memberTypes = fieldType.getTag() == TypeTags.UNION_TAG
                ? ((UnionType) fieldType).getMemberTypes() : List.of(fieldType);
        for (Type memberType : memberTypes) {
            memberType = TypeUtils.getReferredType(memberType);
            if (memberType.getTag() != TypeTags.XML_TAG) {
                continue;
            }
            try {
                Object xmlText = ValueUtils.convert(DataUtils.createXmlText(text), memberType);
                if (!(xmlText instanceof BError)) {
                    return xmlText;
                }
            } catch (BError e) {
                // Try the next member.
            }
        }
        throw DiagnosticLog.error(DiagnosticErrorCode.FIELD_CANNOT_CAST_INTO_TYPE, fieldName, fieldType);
    }

    private void convertTextAndUpdateCurrentNode(BMap<BString, Object> currentNode,
                                                 BMap<BString, Object> parent,
                                                 BString currentFieldName,
                                                 BString bText, Type restType,
                                                 XmlParserData xmlParserData) {
        Object currentElement = currentNode.get(currentFieldName);
        Object result = convertStringToRestExpType(bText, restType);

        if (currentElement == null && !currentNode.isEmpty()) { // Add text to the #content field
            currentNode.put(StringUtils.fromString(Constants.CONTENT), result);
        } else if (parent.get(currentFieldName) instanceof BArray bArray) {
            bArray.add(bArray.getLength() - 1, result);
        } else {
            parent.put(currentFieldName, result);
        }

        xmlParserData.currentNode = parent;
        validateCurrentElementInfo(xmlParserData);
        popExpectedTypeStacks(xmlParserData);
        updateSiblingAndRootRecord(xmlParserData);
    }

    @SuppressWarnings("unchecked")
    private void addTextToCurrentNodeIfExpTypeIsArray(ArrayType fieldType, BString bFieldName, BString bText,
                                                      XmlParserData xmlParserData) {
        Type elementType = TypeUtils.getReferredType(fieldType.getElementType());
        switch (elementType.getTag()) {
            case TypeTags.RECORD_TYPE_TAG -> handleContentFieldInRecordType((RecordType) elementType,
                    bText, xmlParserData);
            case TypeTags.ANYDATA_TAG, TypeTags.JSON_TAG -> {
                BArray tempArr = (BArray) ((BMap<BString, Object>) xmlParserData.nodesStack.peek()).get(bFieldName);
                HashMap<String, Integer> indexes
                        = xmlParserData.arrayIndexes.get(xmlParserData.arrayIndexes.size() - 2);
                int currentIndex = indexes.get(bFieldName.getValue());
                if (fieldType.getState() == ArrayType.ArrayState.CLOSED && currentIndex >= fieldType.getSize()) {
                    DataUtils.logArrayMismatchErrorIfProjectionNotAllowed(xmlParserData.allowDataProjection);
                    return;
                }
                tempArr.add(currentIndex, convertStringToRestExpType(bText, fieldType));
            }
        }
    }

    // Reads the text up to the next element boundary. Comments and processing instructions split it into runs;
    // as in parseAsType, blank runs are dropped when there are several. Leaves the reader on the next event.
    private static TextValue readJoinedText(XMLStreamReader xmlStreamReader) throws XMLStreamException {
        TextRuns textRuns = new TextRuns();
        int event = xmlStreamReader.getEventType();
        while (true) {
            if (event == CHARACTERS) {
                textRuns.addCharacters(xmlStreamReader.getText());
            } else if (event == CDATA) {
                textRuns.addCdata(xmlStreamReader.getText());
            } else if (event == COMMENT || event == PROCESSING_INSTRUCTION) {
                textRuns.endRun();
            } else {
                break;
            }
            event = xmlStreamReader.next();
        }
        return textRuns.toTextValue();
    }

    private static TextValue joinTextRuns(List<String> runs) {
        TextValue textValue = new TextValue();
        if (runs.size() == 1) {
            textValue.text = runs.get(0);
            return textValue;
        }
        StringBuilder text = new StringBuilder();
        int nonBlankRuns = 0;
        for (String textRun : runs) {
            if (!textRun.isBlank()) {
                text.append(textRun);
                nonBlankRuns++;
            }
        }
        textValue.text = text.toString();
        textValue.isCommentInTheMiddle = nonBlankRuns > 1;
        return textValue;
    }

    @SuppressWarnings("unchecked")
    private void handleContentFieldInRecordType(RecordType recordType, BString text, XmlParserData xmlParserData) {
        validateCurrentElementInfo(xmlParserData);
        popExpectedTypeStacks(xmlParserData);
        updateSiblingAndRootRecord(xmlParserData);
        for (String key : recordType.getFields().keySet()) {
            if (key.contains(xmlParserData.textFieldName)) {
                xmlParserData.currentNode.put(StringUtils.fromString(key),
                        convertStringToExpType(text, recordType.getFields().get(key).getFieldType()));
                xmlParserData.currentNode = (BMap<BString, Object>) xmlParserData.nodesStack.pop();
                return;
            }
        }

        Type restType = TypeUtils.getReferredType(recordType.getRestFieldType());
        if (restType == null) {
            return;
        }

        xmlParserData.currentNode.put(StringUtils.fromString(xmlParserData.textFieldName),
                convertStringToRestExpType(text, restType));
        xmlParserData.currentNode = (BMap<BString, Object>) xmlParserData.nodesStack.pop();
    }

    private Object convertStringToExpType(BString value, Type expType) {
        if (expType.getTag() == TypeTags.ARRAY_TAG) {
            expType = ((ArrayType) expType).getElementType();
        }
        int referredTag = TypeUtils.getReferredType(expType).getTag();
        if (referredTag == TypeTags.ANYDATA_TAG || referredTag == TypeTags.ANY_TAG) {
            expType = PredefinedTypes.TYPE_JSON;
        }
        Object result = FromString.fromStringWithType(value, expType);
        if (result instanceof BError) {
            throw (BError) result;
        }
        return result;
    }

    private Object convertStringToRestExpType(BString value, Type expType) {
        switch (expType.getTag()) {
            case TypeTags.ARRAY_TAG -> {
                return convertStringToRestExpType(value, ((ArrayType) expType).getElementType());
            }
            case TypeTags.INT_TAG, TypeTags.FLOAT_TAG, TypeTags.DECIMAL_TAG, TypeTags.STRING_TAG,
                    TypeTags.BOOLEAN_TAG, TypeTags.UNION_TAG, TypeTags.FINITE_TYPE_TAG, TypeTags.BYTE_TAG,
                    TypeTags.SIGNED8_INT_TAG, TypeTags.SIGNED16_INT_TAG, TypeTags.SIGNED32_INT_TAG,
                    TypeTags.UNSIGNED8_INT_TAG, TypeTags.UNSIGNED16_INT_TAG, TypeTags.UNSIGNED32_INT_TAG -> {
                return convertStringToExpType(value, expType);
            }
            case TypeTags.ANYDATA_TAG, TypeTags.JSON_TAG -> {
                return convertStringToExpType(value, PredefinedTypes.TYPE_JSON);
            }
            case TypeTags.TYPE_REFERENCED_TYPE_TAG -> {
                return convertStringToRestExpType(value, TypeUtils.getReferredType(expType));
            }
            case TypeTags.XML_TEXT_TAG -> {
                return ValueCreator.createXmlText(value.getValue());
            }
        }
        throw DiagnosticLog.error(DiagnosticErrorCode.INVALID_REST_TYPE, expType.getName());
    }

    private void buildDocument(XmlParserData xmlParserData) {
        if (xmlParserData.fieldHierarchy.empty()) {
            return;
        }
        validateCurrentElementInfo(xmlParserData);
        validateRequiredFields(xmlParserData);
    }

    @SuppressWarnings("unchecked")
    private void endElement(XMLStreamReader xmlStreamReader, XmlParserData xmlParserData) {
        Field currentField = xmlParserData.currentField;
        xmlParserData.currentField = null;
        QualifiedName elemQName = getElementName(xmlStreamReader, xmlParserData.useSemanticEquality);
        QualifiedNameMap<Boolean> siblings = xmlParserData.siblings;

        if (siblings.contains(elemQName) && !siblings.get(elemQName)) {
            siblings.put(elemQName, true);
        }

        if (currentField != null) {
            Type fieldType = TypeUtils.getReferredType(currentField.getFieldType());
            BString bFieldName = StringUtils.fromString(currentField.getFieldName());
            if (DataUtils.isXmlTextType(fieldType)) {
                addEmptyTextIfUnset(fieldType, bFieldName, xmlParserData);
            }
            if (DataUtils.isNonNilableScalar(fieldType)
                    && !SymbolFlags.isFlagOn(currentField.getFlags(), SymbolFlags.OPTIONAL)
                    && xmlParserData.currentNode.get(StringUtils.fromString(currentField.getFieldName())) == null) {
                throw DiagnosticLog.error(DiagnosticErrorCode.FIELD_CANNOT_CAST_INTO_TYPE,
                        currentField.getFieldName(), currentField.getFieldType());
            }
        }

        if (!isEndOfCurrentScope(xmlParserData)) {
            validateModelGroupStack(xmlParserData, elemQName, false);
            return;
        }

        validateCurrentElementInfo(xmlParserData);
        validateRequiredFields(xmlParserData);
        validateModelGroupStack(xmlParserData, elemQName, false);
        xmlParserData.currentNode = (BMap<BString, Object>) xmlParserData.nodesStack.pop();
        popExpectedTypeStacks(xmlParserData);
        updateSiblingAndRootRecord(xmlParserData);
        QualifiedName closedElement = xmlParserData.siblings.getMatchedQualifiedName(elemQName);
        if (closedElement != null) {
            xmlParserData.siblings.put(closedElement, true);
        }
    }

    private void validateRequiredFields(XmlParserData xmlParserData) {
        Map<QualifiedName, Field> remainingFields = xmlParserData.fieldHierarchy.peek().getMembers();
        for (Field field : remainingFields.values()) {
            if (SymbolFlags.isFlagOn(field.getFlags(), SymbolFlags.REQUIRED)) {
                throw DiagnosticLog.error(DiagnosticErrorCode.REQUIRED_FIELD_NOT_PRESENT, field.getFieldName());
            }
        }

        Map<QualifiedName, Field> remainingAttributes = xmlParserData.attributeHierarchy.peek().getMembers();
        for (Field attribute : remainingAttributes.values()) {
            if (!SymbolFlags.isFlagOn(attribute.getFlags(), SymbolFlags.OPTIONAL)) {
                throw DiagnosticLog.error(DiagnosticErrorCode.REQUIRED_ATTRIBUTE_NOT_PRESENT, attribute.getFieldName());
            }
        }
        DataUtils.validateFixedLengthArrays(xmlParserData, xmlParserData.currentNode);
    }

    private void readElement(XMLStreamReader xmlStreamReader, XmlParserData xmlParserData)
            throws XMLStreamException {
        Field openField = xmlParserData.currentField;
        if (openField != null && DataUtils.isXmlTextType(openField.getFieldType())) {
            if (!DataUtils.isPastClosedArraySize(TypeUtils.getReferredType(openField.getFieldType()),
                    openField.getFieldName(), xmlParserData)) {
                throw DiagnosticLog.error(DiagnosticErrorCode.FIELD_CANNOT_CAST_INTO_TYPE, openField.getFieldName(),
                        openField.getFieldType());
            }
            DataUtils.logArrayMismatchErrorIfProjectionNotAllowed(xmlParserData.allowDataProjection);
            skipElement(xmlStreamReader);
            return;
        }
        QualifiedName elemQName = getElementName(xmlStreamReader, xmlParserData.useSemanticEquality);
        validateModelGroupStack(xmlParserData, elemQName, true);
        updateElementOccurrence(xmlParserData, elemQName);

        QualifiedNameMap<Field> fieldMap = xmlParserData.fieldHierarchy.peek();
        Field currentField = null;
        if (xmlParserData.visitedFieldHierarchy.peek().contains(elemQName)) {
            currentField = xmlParserData.visitedFieldHierarchy.peek().get(elemQName);
        } else if (fieldMap.contains(elemQName)) {
            elemQName = fieldMap.getMatchedQualifiedName(elemQName);
            currentField = fieldMap.remove(elemQName);
        }

        xmlParserData.currentField = currentField;
        if (currentField == null) {
            // TODO: In here assume that if XSD is present then no rest type can be there.
            HashMap<String, ModelGroupInfo> modelGroupInfo = null;
            if (!xmlParserData.xsdModelGroupInfo.isEmpty()) {
                modelGroupInfo = xmlParserData.xsdModelGroupInfo.peek();
            }

            if (modelGroupInfo != null && !modelGroupInfo.isEmpty()) {
                validateElementInXsdSequenceOrElement(elemQName, modelGroupInfo,
                        xmlStreamReader, xmlParserData, xmlParserData.visitedFieldHierarchy.peek(), fieldMap);
                return;
            }

            String elemName = elemQName.getLocalPart();
            Type restType = xmlParserData.restTypes.peek();
            if (restType != null) {
                if (fieldMap.contains(elemName)) {
                    throw DiagnosticLog.error(DiagnosticErrorCode.UNDEFINED_FIELD, elemName,
                            xmlParserData.rootRecord);
                }
                xmlParserData.currentNode = handleRestField(elemQName, xmlParserData);
            } else if (!xmlParserData.allowDataProjection) {
                throw DiagnosticLog.error(DiagnosticErrorCode.UNDEFINED_FIELD, elemName,
                        xmlParserData.rootRecord);
            } else {
                skipElement();
                validateModelGroupStack(xmlParserData, elemQName, false);
            }
            return;
        }

        xmlParserData.visitedFieldHierarchy.peek().put(elemQName, currentField);
        // A T[N]? field holds an array once an element is read, so the element is read as a member of the array.
        ArrayType nilableClosedArray = DataUtils.getNilableClosedArrayMember(currentField.getFieldType());
        if (nilableClosedArray != null) {
            currentField = TypeCreator.createField(nilableClosedArray, currentField.getFieldName(),
                    currentField.getFlags());
            xmlParserData.currentField = currentField;
        }
        BMap<BString, Object> currentNode = xmlParserData.currentNode;
        String fieldName = currentField.getFieldName();
        BString bFieldName = StringUtils.fromString(fieldName);
        Object temp = currentNode.get(bFieldName);
        Type fieldType = currentField.getFieldType();
        Type referredFieldType = TypeUtils.getReferredType(fieldType);
        boolean isXmlField = DataUtils.isXmlElementValueType(referredFieldType);
        boolean isArrayField = isXmlField ? DataUtils.isArrayValueAssignable(referredFieldType)
                : referredFieldType.getTag() == TypeTags.ARRAY_TAG;
        if (!xmlParserData.siblings.contains(elemQName)) {
            xmlParserData.siblings.put(elemQName, false);
        } else if (DataUtils.isAnydataOrJson(referredFieldType.getTag()) && !(temp instanceof BArray)) {
            BArray tempArray = DataUtils.createArrayValue(referredFieldType);
            tempArray.append(temp);
            currentNode.put(bFieldName, tempArray);
        } else {
            if (!xmlParserData.modelGroupStack.isEmpty()) {
                ModelGroupInfo modelGroup = xmlParserData.modelGroupStack.peek();

                // Check whether this is a model group array
                if (!isArrayField && modelGroup == null) {
                    throw DiagnosticLog.error(DiagnosticErrorCode.FOUND_ARRAY_FOR_NON_ARRAY_TYPE, fieldType, fieldName);
                }
            } else {
                if (!isArrayField) {
                    throw DiagnosticLog.error(DiagnosticErrorCode.FOUND_ARRAY_FOR_NON_ARRAY_TYPE, fieldType, fieldName);
                }
            }
        }

        if (DataUtils.isRegExpType(fieldType)) {
            throw DiagnosticLog.error(DiagnosticErrorCode.UNSUPPORTED_TYPE);
        }
        if (isXmlField) {
            readXmlField(fieldName, referredFieldType, temp, currentNode, xmlParserData);
            return;
        }
        initializeNextValueBasedOnExpectedType(fieldName, fieldType, temp, currentNode, xmlParserData);
        if (isTextValueType(referredFieldType)) {
            TextValue textValue = readElementText(fieldName, fieldType, xmlParserData);
            // A filler value such as 0 for int is already in the record, so the check in endElement misses it. A
            // field with a default value is not REQUIRED and keeps the default.
            if (textValue.text.isBlank() && DataUtils.isNonNilableScalar(referredFieldType)
                    && SymbolFlags.isFlagOn(currentField.getFlags(), SymbolFlags.REQUIRED)) {
                throw DiagnosticLog.error(DiagnosticErrorCode.FIELD_CANNOT_CAST_INTO_TYPE, fieldName, fieldType);
            }
            updateCurrentNodeWithText(textValue, xmlParserData);
            endElement(xmlStreamReader, xmlParserData);
        }
    }

    private static boolean isTextValueType(Type type) {
        return isTextValueType(type, Collections.newSetFromMap(new IdentityHashMap<>()));
    }

    private static boolean isTextValueType(Type type, Set<Type> visitedTypes) {
        type = TypeUtils.getReferredType(type);
        if (!visitedTypes.add(type)) {
            return false;
        }
        int tag = type.getTag();
        boolean result = switch (tag) {
            case TypeTags.ARRAY_TAG -> isTextValueType(((ArrayType) type).getElementType(), visitedTypes);
            case TypeTags.UNION_TAG -> ((UnionType) type).getMemberTypes().stream()
                    .allMatch(memberType -> isTextValueType(memberType, visitedTypes));
            case TypeTags.NULL_TAG, TypeTags.BOOLEAN_TAG, TypeTags.FLOAT_TAG, TypeTags.DECIMAL_TAG,
                 TypeTags.FINITE_TYPE_TAG -> true;
            default -> TypeTags.isIntegerTypeTag(tag) || TypeTags.isStringTypeTag(tag);
        };
        visitedTypes.remove(type);
        return result;
    }

    // As in parseAsType, child elements are dropped and, like comments, split the text.
    private TextValue readElementText(String fieldName, Type fieldType, XmlParserData xmlParserData) {
        int startDepth = xmlStreamReader.getDepth();
        TextRuns textRuns = new TextRuns();
        try {
            while (true) {
                switch (xmlStreamReader.next()) {
                    case CHARACTERS -> textRuns.addCharacters(xmlStreamReader.getText());
                    case CDATA -> textRuns.addCdata(xmlStreamReader.getText());
                    case START_ELEMENT -> {
                        if (!xmlParserData.allowDataProjection) {
                            throw DiagnosticLog.error(DiagnosticErrorCode.FIELD_CANNOT_CAST_INTO_TYPE, fieldName,
                                    fieldType);
                        }
                        textRuns.endRun();
                        skipElement();
                    }
                    case COMMENT, PROCESSING_INSTRUCTION -> textRuns.endRun();
                    case END_ELEMENT -> {
                        if (xmlStreamReader.getDepth() == startDepth) {
                            return textRuns.toTextValue();
                        }
                    }
                    default -> { }
                }
            }
        } catch (XMLStreamException e) {
            handleXMLStreamException(e);
            return null;
        }
    }

    // Within a run, a CDATA section and the text around it are separate pieces. As parseAsType does for the text
    // items of the element tree, blank pieces such as indentation are dropped when there are several.
    private static final class TextRuns {
        private final List<String> runs = new ArrayList<>();
        private final List<String> pieces = new ArrayList<>();
        private final StringBuilder piece = new StringBuilder();

        void addCharacters(String text) {
            piece.append(text);
        }

        void addCdata(String text) {
            endPiece();
            pieces.add(text);
        }

        void endRun() {
            endPiece();
            if (pieces.size() == 1) {
                runs.add(pieces.get(0));
            } else if (pieces.size() > 1) {
                StringBuilder run = new StringBuilder();
                for (String textPiece : pieces) {
                    if (!textPiece.isBlank()) {
                        run.append(textPiece);
                    }
                }
                runs.add(run.toString());
            }
            pieces.clear();
        }

        TextValue toTextValue() {
            endRun();
            return joinTextRuns(runs);
        }

        private void endPiece() {
            if (!piece.isEmpty()) {
                pieces.add(piece.toString());
                piece.setLength(0);
            }
        }
    }

    private boolean isChildOfCurrentRestElement(XmlParserData xmlParserData) {
        return !xmlParserData.restFieldsPoints.isEmpty() && xmlParserData.restFieldsPoints.peek() != null
                && xmlParserData.parentDepths.peek() == this.xmlStreamReader.getDepth() - 1;
    }

    private void skipToEndOfParent() {
        int parentDepth = this.xmlStreamReader.getDepth() - 1;
        try {
            while (this.xmlStreamReader.next() != END_ELEMENT || this.xmlStreamReader.getDepth() != parentDepth) {
                // Consumes events up to the parent's end tag.
            }
        } catch (XMLStreamException e) {
            handleXMLStreamException(e);
        }
    }

    private void readXmlField(String fieldName, Type fieldType, Object temp, BMap<BString, Object> currentNode,
                              XmlParserData xmlParserData) {
        if (!canHoldElement(fieldType)) {
            throw DiagnosticLog.error(DiagnosticErrorCode.UNSUPPORTED_TYPE, fieldType);
        }
        Object xmlValue = readElementAsXml();
        BString bFieldName = StringUtils.fromString(fieldName);
        ArrayType arrayType = getXmlFieldArrayType(fieldType, temp);
        if (arrayType == null) {
            currentNode.put(bFieldName, xmlValue);
        } else {
            HashMap<String, Integer> indexes = xmlParserData.arrayIndexes.peek();
            int currentIndex = 0;
            // An array without an index is a default value, which the elements replace.
            if (temp instanceof BArray && indexes.containsKey(fieldName)) {
                currentIndex = indexes.get(fieldName) + 1;
            } else {
                currentNode.put(bFieldName, ValueCreator.createArrayValue(arrayType));
            }
            indexes.put(fieldName, currentIndex);
            if (arrayType.getState() == ArrayType.ArrayState.CLOSED && arrayType.getSize() <= currentIndex) {
                DataUtils.logArrayMismatchErrorIfProjectionNotAllowed(xmlParserData.allowDataProjection);
            } else {
                ((BArray) currentNode.get(bFieldName)).add(currentIndex, xmlValue);
            }
        }
        endElement(xmlStreamReader, xmlParserData);
    }

    private static boolean canHoldElement(Type type) {
        return canHoldElement(type, Collections.newSetFromMap(new IdentityHashMap<>()));
    }

    private static boolean canHoldElement(Type type, Set<Type> visitedTypes) {
        type = TypeUtils.getReferredType(type);
        if (!visitedTypes.add(type)) {
            return false;
        }
        return switch (type.getTag()) {
            case TypeTags.XML_TAG, TypeTags.XML_ELEMENT_TAG -> true;
            case TypeTags.ARRAY_TAG -> canHoldElement(((ArrayType) type).getElementType(), visitedTypes);
            case TypeTags.UNION_TAG -> ((UnionType) type).getMemberTypes().stream()
                    .anyMatch(memberType -> canHoldElement(memberType, visitedTypes));
            default -> false;
        };
    }

    // Picks the array type the element goes into, or null if it is the field's value. As in parseAsType, the first
    // member that can hold an element wins, and non-array members are skipped once the field holds an array.
    private static ArrayType getXmlFieldArrayType(Type fieldType, Object currentValue) {
        if (fieldType.getTag() == TypeTags.ARRAY_TAG) {
            return (ArrayType) fieldType;
        }
        if (fieldType.getTag() == TypeTags.UNION_TAG) {
            for (Type memberType : ((UnionType) fieldType).getMemberTypes()) {
                memberType = TypeUtils.getReferredType(memberType);
                if (!canHoldElement(memberType)) {
                    continue;
                }
                if (memberType.getTag() == TypeTags.ARRAY_TAG) {
                    return (ArrayType) memberType;
                }
                if (!(currentValue instanceof BArray)) {
                    return null;
                }
            }
        }
        return null;
    }

    // Reads the element at the reader into an xml value, as parseAsType gets it from the element tree. The
    // namespaces declared by the ancestors are declared on a wrapper element so that prefixes in it resolve.
    private Object readElementAsXml() {
        StringBuilder xml = new StringBuilder("<root");
        for (Map.Entry<String, String> namespace : xmlStreamReader.getAncestorNamespaces().entrySet()) {
            appendNamespace(xml, namespace.getKey(), namespace.getValue());
        }
        xml.append('>');
        int startDepth = xmlStreamReader.getDepth();
        try {
            int event = xmlStreamReader.getEventType();
            while (true) {
                switch (event) {
                    case START_ELEMENT -> appendStartTag(xml);
                    case END_ELEMENT -> {
                        xml.append("</").append(getPrefixedName(xmlStreamReader.getName())).append('>');
                        if (xmlStreamReader.getDepth() == startDepth) {
                            xml.append("</root>");
                            return getFirstChild(XmlUtils.parse(xml.toString())).copy(new HashMap<>());
                        }
                    }
                    case CHARACTERS, SPACE -> appendEscaped(xml, xmlStreamReader.getText(), false);
                    case CDATA -> xml.append("<![CDATA[").append(xmlStreamReader.getText()).append("]]>");
                    case COMMENT -> xml.append("<!--").append(xmlStreamReader.getText()).append("-->");
                    case PROCESSING_INSTRUCTION -> {
                        xml.append("<?").append(xmlStreamReader.getPITarget());
                        String data = xmlStreamReader.getPIData();
                        if (data != null && !data.isEmpty()) {
                            xml.append(' ').append(data);
                        }
                        xml.append("?>");
                    }
                    default -> { }
                }
                event = xmlStreamReader.next();
            }
        } catch (XMLStreamException e) {
            handleXMLStreamException(e);
            return null;
        }
    }

    private static BXml getFirstChild(BXml xml) {
        if (xml instanceof BXmlSequence sequence) {
            for (BXml item : sequence.getChildrenList()) {
                if (item.getNodeType() == XmlNodeType.ELEMENT) {
                    return getFirstChild(item);
                }
            }
        }
        return ((BXmlItem) xml).getChildrenSeq().getChildrenList().get(0);
    }

    private void appendStartTag(StringBuilder xml) {
        xml.append('<').append(getPrefixedName(xmlStreamReader.getName()));
        for (int i = 0; i < xmlStreamReader.getNamespaceCount(); i++) {
            appendNamespace(xml, xmlStreamReader.getNamespacePrefix(i), xmlStreamReader.getNamespaceURI(i));
        }
        for (int i = 0; i < xmlStreamReader.getAttributeCount(); i++) {
            xml.append(' ').append(getPrefixedName(xmlStreamReader.getAttributeName(i))).append("=\"");
            appendEscaped(xml, xmlStreamReader.getAttributeValue(i), true);
            xml.append('"');
        }
        xml.append('>');
    }

    private static void appendNamespace(StringBuilder xml, String prefix, String uri) {
        xml.append(" xmlns");
        if (prefix != null && !prefix.isEmpty()) {
            xml.append(':').append(prefix);
        }
        xml.append("=\"");
        appendEscaped(xml, uri == null ? "" : uri, true);
        xml.append('"');
    }

    private static String getPrefixedName(QName qName) {
        String prefix = qName.getPrefix();
        return prefix == null || prefix.isEmpty() ? qName.getLocalPart() : prefix + ":" + qName.getLocalPart();
    }

    // Escapes the characters the parser would otherwise read as markup or normalise.
    private static void appendEscaped(StringBuilder xml, String text, boolean isAttribute) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '&' -> xml.append("&amp;");
                case '<' -> xml.append("&lt;");
                case '>' -> xml.append("&gt;");
                case '\r' -> xml.append("&#13;");
                case '"' -> xml.append(isAttribute ? "&quot;" : "\"");
                case '\n' -> xml.append(isAttribute ? "&#10;" : "\n");
                case '\t' -> xml.append(isAttribute ? "&#9;" : "\t");
                default -> xml.append(c);
            }
        }
    }

    private void skipElement() {
        int startDepth = this.xmlStreamReader.getDepth();
        try {
            while (this.xmlStreamReader.next() != END_ELEMENT || this.xmlStreamReader.getDepth() != startDepth) {
                // Content of an element that maps to no field is not converted.
            }
        } catch (XMLStreamException e) {
            handleXMLStreamException(e);
        }
    }

    // An element with no text still gives an xml:Text value, as in parseAsType.
    private static void addEmptyTextIfUnset(Type fieldType, BString fieldName, XmlParserData xmlParserData) {
        Object value = xmlParserData.currentNode.get(fieldName);
        if (fieldType.getTag() != TypeTags.ARRAY_TAG) {
            if (value == null) {
                xmlParserData.currentNode.put(fieldName, ValueCreator.createXmlText(""));
            }
            return;
        }
        if (!(value instanceof BArray array)) {
            return;
        }
        if (DataUtils.isPastClosedArraySize(fieldType, fieldName.getValue(), xmlParserData)) {
            DataUtils.logArrayMismatchErrorIfProjectionNotAllowed(xmlParserData.allowDataProjection);
            return;
        }
        int index = xmlParserData.arrayIndexes.peek().get(fieldName.getValue());
        if (array.getLength() <= index || array.get(index) == null) {
            array.add(index, ValueCreator.createXmlText(""));
        }
    }

    private static void skipElement(XMLStreamReader xmlStreamReader) throws XMLStreamException {
        int depth = 1;
        while (depth > 0) {
            int event = xmlStreamReader.next();
            if (event == START_ELEMENT) {
                depth++;
            } else if (event == END_ELEMENT) {
                depth--;
            }
        }
    }

    private void validateElementInXsdSequenceOrElement(QualifiedName elemQName,
               HashMap<String, ModelGroupInfo> modelGroupInfo, XMLStreamReader xmlStreamReader,
               XmlParserData xmlParserData, QualifiedNameMap<Field> visitedFields, QualifiedNameMap<Field> fieldMap)
            throws XMLStreamException {
        if (modelGroupInfo != null) {
            for (Map.Entry<String, ModelGroupInfo> entry : modelGroupInfo.entrySet()) {
                ModelGroupInfo modelGroupValue = entry.getValue();
                String key = entry.getKey();
                QualifiedName qualifiedName = QualifiedNameFactory
                        .createQualifiedName("", key, "", xmlParserData.useSemanticEquality);

                if (modelGroupValue.isElementContains(elemQName.getLocalPart())) {
                    Object temp = null;
                    Field field = xmlParserData.rootRecord.getFields().get(key);
                    if (visitedFields.contains(qualifiedName)) {
                        temp = xmlParserData.currentNode.get(StringUtils.fromString(key));
                    }
                    xmlParserData.modelGroupStack.push(modelGroupValue);
                    visitedFields.put(qualifiedName, field);
                    fieldMap.remove(qualifiedName);
                    Type referredType = TypeUtils.getReferredType(field.getFieldType());
                    updateNextRecordForXsd(xmlParserData, key, referredType, temp, xmlParserData.currentNode);
                    readElement(xmlStreamReader, xmlParserData);
                    return;
                }
            }
        }
        if (!xmlParserData.allowDataProjection) {
            throw DiagnosticLog.error(DiagnosticErrorCode.UNDEFINED_FIELD, elemQName.getLocalPart(),
                    xmlParserData.rootRecord);
        }
        skipElement();
        validateModelGroupStack(xmlParserData, elemQName, false);
    }

    private void updateNextRecordForXsd(XmlParserData xmlParserData,
            String fieldName, Type fieldType, Object temp, BMap<BString, Object> currentNode) {
        xmlParserData.recordTypeStack.push(xmlParserData.rootRecord);
        if (fieldType.getTag() == TypeTags.RECORD_TYPE_TAG) {
            RecordType recType = (RecordType) fieldType;
            xmlParserData.currentNode = updateNextValue(recType, fieldName, fieldType, xmlParserData);
            xmlParserData.rootRecord = recType;
            return;
        }

        if (fieldType.getTag() == TypeTags.ARRAY_TAG) {
            Type elementType = TypeUtils.getReferredType(((ArrayType) fieldType).getElementType());
            if (DataUtils.isFirstArrayElement(temp, fieldName, xmlParserData)) {
                xmlParserData.arrayIndexes.peek().put(fieldName, 0);
                currentNode.put(StringUtils.fromString(fieldName),
                        ValueCreator.createArrayValue((ArrayType) fieldType));
            } else {
                HashMap<String, Integer> indexes = xmlParserData.arrayIndexes.peek();
                indexes.put(fieldName, indexes.get(fieldName) + 1);
            }

            if (elementType.getTag() == TypeTags.RECORD_TYPE_TAG) {
                RecordType recType = (RecordType) elementType;
                xmlParserData.rootRecord = recType;
                xmlParserData.currentNode = updateNextValue(recType,
                        fieldName, fieldType, xmlParserData);
                return;
            }
        }
        throw DiagnosticLog.error(DiagnosticErrorCode.INVALID_XSD_ANNOTATION, fieldName, fieldType);
    }

    private void initializeNextValueBasedOnExpectedType(String fieldName, Type fieldType, Object temp,
                                                        BMap<BString, Object> currentNode,
                                                        XmlParserData xmlParserData) {
        switch (fieldType.getTag()) {
            case TypeTags.RECORD_TYPE_TAG ->
                    updateNextRecord(xmlStreamReader, xmlParserData, fieldName, fieldType, (RecordType) fieldType);
            case TypeTags.ARRAY_TAG -> {
                if (DataUtils.isFirstArrayElement(temp, fieldName, xmlParserData)) {
                    xmlParserData.arrayIndexes.peek().put(fieldName, 0);
                    currentNode.put(StringUtils.fromString(fieldName),
                            ValueCreator.createArrayValue((ArrayType) fieldType));
                } else {
                    HashMap<String, Integer> indexes = xmlParserData.arrayIndexes.peek();
                    indexes.put(fieldName, indexes.get(fieldName) + 1);
                }
                updateNextArrayMember(xmlStreamReader, xmlParserData, fieldName, fieldType,
                        ((ArrayType) fieldType).getElementType());
            }
            case TypeTags.MAP_TAG, TypeTags.ANYDATA_TAG, TypeTags.JSON_TAG ->
                    initializeAttributesForNextMappingValue(xmlParserData, fieldName, fieldType);
            case TypeTags.TYPE_REFERENCED_TYPE_TAG ->
                    initializeNextValueBasedOnExpectedType(fieldName, TypeUtils.getReferredType(fieldType), temp,
                            currentNode, xmlParserData);
        }
    }

    private void updateNextArrayMember(XMLStreamReader xmlStreamReader, XmlParserData xmlParserData,
                                       String fieldName, Type fieldType, Type type) {
        if (DataUtils.isRegExpType(type)) {
            throw DiagnosticLog.error(DiagnosticErrorCode.UNSUPPORTED_TYPE);
        }

        switch (type.getTag()) {
            case TypeTags.RECORD_TYPE_TAG -> updateNextRecord(xmlStreamReader, xmlParserData, fieldName,
                    fieldType, (RecordType) type);
            case TypeTags.MAP_TAG, TypeTags.ANYDATA_TAG, TypeTags.JSON_TAG ->
                    initializeAttributesForNextMappingValue(xmlParserData, fieldName, fieldType);
            case TypeTags.TYPE_REFERENCED_TYPE_TAG ->
                    updateNextArrayMember(xmlStreamReader, xmlParserData, fieldName, fieldType,
                            TypeUtils.getReferredType(type));
        }
    }

    private void initializeAttributesForNextMappingValue(XmlParserData xmlParserData, String fieldName,
                                                         Type fieldType) {
        pushParent(xmlParserData);
        xmlParserData.siblings = new QualifiedNameMap<>(new LinkedHashMap<>());
        BMap<BString, Object> nextMapValue = updateNextMappingValue(xmlParserData, fieldName, fieldType);
        handleAttributesRest(xmlStreamReader, fieldType, nextMapValue, xmlParserData.useSemanticEquality);
        xmlParserData.currentNode = nextMapValue;
    }

    private BMap<BString, Object> updateNextMappingValue(XmlParserData xmlParserData, String fieldName,
                                                         Type fieldType) {
        BMap<BString, Object> nextValue;
        Type type = fieldType;
        if (fieldType.getTag() == TypeTags.ARRAY_TAG) {
            type = ((ArrayType) fieldType).getElementType();
        }

        if (type.getTag() == TypeTags.MAP_TAG) {
            nextValue = ValueCreator.createMapValue((MapType) type);
            xmlParserData.restTypes.push(((MapType) type).getConstrainedType());
        } else {
            nextValue = ValueCreator.createMapValue(TypeCreator.createMapType(type));
            xmlParserData.restTypes.push(type);
        }

        xmlParserData.attributeHierarchy.push(new QualifiedNameMap<>(new HashMap<>()));
        xmlParserData.fieldHierarchy.push(new QualifiedNameMap<>(new HashMap<>()));
        xmlParserData.visitedFieldHierarchy.push(new QualifiedNameMap<>(new HashMap<>()));
        xmlParserData.recordTypeStack.push(null);
        xmlParserData.xsdModelGroupInfo.push(new HashMap<>());
        xmlParserData.xmlElementInfo.push(new HashMap<>());
        BMap<BString, Object> currentNode = xmlParserData.currentNode;
        Object temp = currentNode.get(StringUtils.fromString(fieldName));
        if (temp instanceof BArray) {
            if (DataUtils.isAnydataOrJson(fieldType.getTag())) {
                ((BArray) temp).append(nextValue);
            } else {
                int arraySize = getArraySize(fieldType, temp);
                int currentIndex = xmlParserData.arrayIndexes.peek().get(fieldName);
                if (currentIndex < arraySize || arraySize == -1) {
                    ((BArray) temp).add(currentIndex, nextValue);
                } else {
                    DataUtils.logArrayMismatchErrorIfProjectionNotAllowed(xmlParserData.allowDataProjection);
                }
            }
        } else {
            currentNode.put(StringUtils.fromString(fieldName), nextValue);
        }
        xmlParserData.nodesStack.push(currentNode);
        xmlParserData.arrayIndexes.push(new HashMap<>());
        return nextValue;
    }

    private int getArraySize(Type type, Object temp) {
        return type.getTag() == TypeTags.ARRAY_TAG ?
                ((ArrayType) type).getSize() : ((ArrayType) TypeUtils.getType(temp)).getSize();
    }

    private void updateNextRecord(XMLStreamReader xmlStreamReader, XmlParserData xmlParserData, String fieldName,
                                  Type fieldType, RecordType recordType) {
        pushParent(xmlParserData);
        xmlParserData.siblings = new QualifiedNameMap<>(new LinkedHashMap<>());
        xmlParserData.recordTypeStack.push(xmlParserData.rootRecord);
        xmlParserData.rootRecord = recordType;
        xmlParserData.currentNode = updateNextValue(recordType, fieldName, fieldType, xmlParserData);
        QName qName = xmlStreamReader.getName();
        DataUtils.validateTypeNamespace(qName.getPrefix(), qName.getNamespaceURI(), recordType,
                xmlParserData.useSemanticEquality);
        handleAttributes(xmlStreamReader, xmlParserData);
    }

    private BMap<BString, Object> updateNextValue(RecordType rootRecord, String fieldName, Type fieldType,
                                                  XmlParserData xmlParserData) {
        BMap<BString, Object> nextValue = ValueCreator.createRecordValue(rootRecord.getPackage(), rootRecord.getName());
        updateExpectedTypeStacks(rootRecord, xmlParserData);
        initializeXsdInformation(rootRecord, xmlParserData);
        BMap<BString, Object> currentNode = xmlParserData.currentNode;
        Object temp = currentNode.get(StringUtils.fromString(fieldName));
        if (temp instanceof BArray) {
            ArrayType arrayType = (ArrayType) fieldType;
            int currentIndex = xmlParserData.arrayIndexes.peek().get(fieldName);
            if (arrayType.getState() == ArrayType.ArrayState.OPEN || currentIndex < arrayType.getSize()) {
                ((BArray) temp).add(currentIndex, nextValue);
            } else {
                DataUtils.logArrayMismatchErrorIfProjectionNotAllowed(xmlParserData.allowDataProjection);
            }
        } else {
            currentNode.put(StringUtils.fromString(fieldName), nextValue);
        }
        xmlParserData.nodesStack.push(currentNode);
        xmlParserData.arrayIndexes.push(new HashMap<>());
        return nextValue;
    }

    private void updateExpectedTypeStacks(RecordType recordType, XmlParserData xmlParserData) {
        xmlParserData.attributeHierarchy.push(new QualifiedNameMap<>(getAllAttributesInRecordType(recordType,
                xmlParserData.useSemanticEquality)));
        xmlParserData.fieldHierarchy.push(new QualifiedNameMap<>(getAllFieldsInRecordType(recordType, xmlParserData)));
        xmlParserData.visitedFieldHierarchy.push(new QualifiedNameMap<>(new HashMap<>()));
        xmlParserData.restTypes.push(recordType.getRestFieldType());
        xmlParserData.xsdModelGroupInfo.push(new HashMap<>());
        xmlParserData.xmlElementInfo.push(new HashMap<>());
    }

    private void popExpectedTypeStacks(XmlParserData xmlParserData) {
        popMappingTypeStacks(xmlParserData);
        xmlParserData.attributeHierarchy.pop();
        xmlParserData.arrayIndexes.pop();
        popXsdValidationStacks(xmlParserData);
    }

    private void popMappingTypeStacks(XmlParserData xmlParserData) {
        DataUtils.popMappingTypeStacks(xmlParserData);
    }

    private void pushParent(XmlParserData xmlParserData) {
        pushParent(xmlParserData, xmlStreamReader.getDepth());
    }

    private void pushParent(XmlParserData xmlParserData, int depth) {
        xmlParserData.parents.push(xmlParserData.siblings);
        xmlParserData.parentDepths.push(depth);
    }

    private void popParent(XmlParserData xmlParserData) {
        xmlParserData.siblings = xmlParserData.parents.pop();
        xmlParserData.parentDepths.pop();
    }

    // An end tag closes the current scope only if it is at the depth of the start tag that opened the scope.
    private boolean isEndOfCurrentScope(XmlParserData xmlParserData) {
        return !xmlParserData.parentDepths.isEmpty()
                && xmlParserData.parentDepths.peek() == xmlStreamReader.getDepth();
    }

    private void updateSiblingAndRootRecord(XmlParserData xmlParserData) {
        popParent(xmlParserData);
        xmlParserData.rootRecord = xmlParserData.recordTypeStack.pop();
    }

    @SuppressWarnings("unchecked")
    private BMap<BString, Object> handleRestField(QualifiedName elemQName, XmlParserData xmlParserData) {
        xmlParserData.nodesStack.push(xmlParserData.currentNode);
        xmlParserData.restFieldsPoints.push(elemQName);
        pushParent(xmlParserData);
        return (BMap<BString, Object>) parseRestField(xmlParserData);
    }

    private Object parseRestField(XmlParserData xmlParserData) {
        int next = xmlStreamReader.getEventType();
        Optional<Object> restNode = handleRecordRestType(xmlParserData, xmlStreamReader);
        if (restNode.isPresent()) {
            return restNode.get();
        }

        BString currentFieldName = null;
        try {
            boolean readNext = false;
            boolean isRestExit = false;
            while (!xmlParserData.restFieldsPoints.isEmpty()) {
                switch (next) {
                    case START_ELEMENT -> {
                        currentFieldName = readElementRest(xmlStreamReader, xmlParserData);
                        // A skipped element leaves the reader on its parent's end tag, which is handled next.
                        readNext = xmlStreamReader.getEventType() == END_ELEMENT;
                    }
                    case END_ELEMENT -> isRestExit = endElementRest(xmlStreamReader, xmlParserData);
                    case CHARACTERS, CDATA -> {
                        readTextRest(xmlStreamReader, currentFieldName, xmlParserData);
                        readNext = true;
                    }
                    case ENTITY_REFERENCE -> throw unresolvedEntityError();
                }

                if (isRestExit) {
                    break;
                }

                if (xmlStreamReader.hasNext() && !xmlParserData.restFieldsPoints.isEmpty()) {
                    if (readNext) {
                        readNext = false;
                        next = xmlStreamReader.getEventType();
                    } else {
                        next = xmlStreamReader.next();
                    }
                } else {
                    break;
                }
            }
        } catch (XMLStreamException e) {
            throw new RuntimeException(e);
        }

        return xmlParserData.currentNode;
    }

    private void updateExpectedTypeStacksOfRestType(Type restType, XmlParserData xmlParserData) {
        if (restType.getTag() == TypeTags.ARRAY_TAG) {
            updateExpectedTypeStacksOfRestType(((ArrayType) restType).getElementType(), xmlParserData);
        } else if (restType.getTag() == TypeTags.ANYDATA_TAG || restType.getTag() == TypeTags.JSON_TAG) {
            xmlParserData.fieldHierarchy.push(new QualifiedNameMap<>(new HashMap<>()));
            xmlParserData.visitedFieldHierarchy.push(new QualifiedNameMap<>(new HashMap<>()));
            xmlParserData.restTypes.push(restType);
            xmlParserData.arrayIndexes.push(new HashMap<>());
            xmlParserData.xsdModelGroupInfo.push(new HashMap<>());
            xmlParserData.xmlElementInfo.push(new HashMap<>());
        }
    }

    @SuppressWarnings("unchecked")
    private BString readElementRest(XMLStreamReader xmlStreamReader, XmlParserData xmlParserData) {
        boolean useSemanticEquality = xmlParserData.useSemanticEquality;
        QualifiedName elemQName = getElementName(xmlStreamReader, useSemanticEquality);
        BString currentFieldName = StringUtils.fromString(elemQName.getLocalPart());
        QualifiedName lastElement = getLastElementInSiblings(xmlParserData.siblings.getMembers());
        Type restType = TypeUtils.getReferredType(xmlParserData.restTypes.peek());

        if (!xmlParserData.siblings.isEmpty() && lastElement != null
                && !xmlParserData.siblings.getOrDefault(lastElement, true) && DataUtils.isSimpleValueType(restType)
                && isChildOfCurrentRestElement(xmlParserData)) {
            // An element with child elements cannot be a value of a simple rest type.
            if (!xmlParserData.allowDataProjection) {
                throw DiagnosticLog.error(DiagnosticErrorCode.FIELD_CANNOT_CAST_INTO_TYPE, lastElement.getLocalPart(),
                        restType);
            }
            BString parentFieldName = StringUtils.fromString(lastElement.getLocalPart());
            restoreRestValue(parentFieldName, xmlParserData.currentNode);
            skipToEndOfParent();
            return parentFieldName;
        }

        // The start tag of the rest element itself is never a child of an open sibling in the enclosing record.
        if (this.xmlStreamReader.getDepth() > xmlParserData.parentDepths.peek()
                && !xmlParserData.siblings.isEmpty() && lastElement != null
                && !xmlParserData.siblings.getOrDefault(lastElement, true)) {
            // The first child of an open element opens the scope of that element, one level up.
            pushParent(xmlParserData, this.xmlStreamReader.getDepth() - 1);
            xmlParserData.siblings = new QualifiedNameMap<>(new LinkedHashMap<>());
            xmlParserData.restFieldsPoints.push(null);
            updateExpectedTypeStacksOfRestType(restType, xmlParserData);
            xmlParserData.siblings.put(elemQName, false);
            BMap<BString, Object> next =
                    ValueCreator.createMapValue(DataUtils.getMapTypeFromConstraintType(restType));
            handleAttributesRest(xmlStreamReader, restType, next, useSemanticEquality);

            Object temp = xmlParserData.currentNode.get(
                    StringUtils.fromString(lastElement.getLocalPart()));
            BMap<BString, Object> mapValue = xmlParserData.currentNode;
            if (temp == null) {
                xmlParserData.currentNode.put(currentFieldName, next);
            } else if (temp instanceof BArray bArray) {
                mapValue = (BMap<BString, Object>) bArray.get(bArray.getLength() - 1);
                mapValue.put(currentFieldName, next);
            } else if (temp instanceof BMap<?, ?>) {
                mapValue = (BMap<BString, Object>) temp;
                mapValue.put(currentFieldName, next);
            }
            xmlParserData.nodesStack.add(xmlParserData.currentNode);
            xmlParserData.currentNode = mapValue;
            return currentFieldName;
        }

        if (DataUtils.isSimpleValueType(restType)) {
            saveRestValue(currentFieldName, xmlParserData.currentNode);
        }

        // A projected-out element leaves its name in the siblings without a value.
        if (!xmlParserData.siblings.contains(elemQName) || !xmlParserData.currentNode.containsKey(currentFieldName)) {
            if (xmlParserData.siblings.contains(elemQName)) {
                reopenSibling(elemQName, xmlParserData);
            } else {
                xmlParserData.siblings.put(elemQName, false);
            }
            if (DataUtils.isSimpleType(restType) && restType.isNilable()) {
                xmlParserData.currentNode.put(currentFieldName, null);
            } else if (restType.getTag() == TypeTags.ARRAY_TAG) {
                BArray tempArray = DataUtils.createArrayValue(restType);
                updateNextArrayMemberForRestType(tempArray, ((ArrayType) restType).getElementType(),
                        useSemanticEquality);
                xmlParserData.currentNode.put(currentFieldName, tempArray);
            } else {
                BMap<BString, Object> next =
                        ValueCreator.createMapValue(DataUtils.getMapTypeFromConstraintType(restType));
                xmlParserData.currentNode.put(currentFieldName, next);
                if (!DataUtils.isSimpleValueType(restType)) {
                    handleAttributesRest(xmlStreamReader, restType, next, useSemanticEquality);
                }
            }
            return currentFieldName;
        }

        Object currentElement = xmlParserData.currentNode.get(currentFieldName);
        if (currentElement instanceof BArray bArray) {
            updateNextArrayMemberForRestType(bArray, restType, useSemanticEquality);
            reopenSibling(elemQName, xmlParserData);
            return currentFieldName;
        }

        if (!DataUtils.isArrayValueAssignable(restType.getTag())) {
            if (xmlParserData.allowDataProjection && DataUtils.isSimpleValueType(restType)) {
                // The repeat is an error only if the element is not projected out for having child elements.
                pendingRepeatedRestField = currentFieldName;
                reopenSibling(elemQName, xmlParserData);
                return currentFieldName;
            }
            throw DiagnosticLog.error(
                    DiagnosticErrorCode.FOUND_ARRAY_FOR_NON_ARRAY_TYPE, restType, elemQName.getLocalPart());
        }
        BArray tempArray = DataUtils.createArrayValue(restType);
        tempArray.append(currentElement);
        updateNextArrayMemberForRestType(tempArray, restType, useSemanticEquality);
        xmlParserData.currentNode.put(currentFieldName, tempArray);
        reopenSibling(elemQName, xmlParserData);
        return currentFieldName;
    }

    private void saveRestValue(BString fieldName, BMap<BString, Object> node) {
        restValueBeforeElement = node.containsKey(fieldName) ? node.get(fieldName) : NO_REST_VALUE;
        restArrayLengthBeforeElement = restValueBeforeElement instanceof BArray bArray ? bArray.getLength() : 0;
        isSimpleRestElementOpen = true;
    }

    private void restoreRestValue(BString fieldName, BMap<BString, Object> node) {
        pendingRepeatedRestField = null;
        isSimpleRestElementOpen = false;
        if (restValueBeforeElement == NO_REST_VALUE) {
            node.remove(fieldName);
            return;
        }
        if (restValueBeforeElement instanceof BArray bArray) {
            bArray.setLength(restArrayLengthBeforeElement);
        }
        node.put(fieldName, restValueBeforeElement);
    }

    // Moves a repeated element to the end of the siblings, so that its children are read as its own.
    private void reopenSibling(QualifiedName elemQName, XmlParserData xmlParserData) {
        QualifiedName sibling = xmlParserData.siblings.getMatchedQualifiedName(elemQName);
        Map<QualifiedName, Boolean> members = xmlParserData.siblings.getMembers();
        members.remove(sibling);
        members.put(sibling, false);
    }

    private void updateNextArrayMemberForRestType(BArray tempArray, Type restType, boolean useSemanticEquality) {
        if (DataUtils.isSimpleType(restType)) {
            return;
        }
        BMap<BString, Object> temp = ValueCreator.createMapValue(DataUtils.getMapTypeFromConstraintType(restType));
        tempArray.append(temp);
        handleAttributesRest(xmlStreamReader, restType, temp, useSemanticEquality);
    }

    @SuppressWarnings("unchecked")
    private boolean endElementRest(XMLStreamReader xmlStreamReader, XmlParserData xmlParserData) {
        if (pendingRepeatedRestField != null) {
            throw DiagnosticLog.error(DiagnosticErrorCode.FOUND_ARRAY_FOR_NON_ARRAY_TYPE,
                    TypeUtils.getReferredType(xmlParserData.restTypes.peek()), pendingRepeatedRestField.getValue());
        }
        QualifiedName elemQName = getElementName(xmlStreamReader, xmlParserData.useSemanticEquality);
        if (isSimpleRestElementOpen) {
            isSimpleRestElementOpen = false;
            handleEmptySimpleRestElement(StringUtils.fromString(elemQName.getLocalPart()),
                    TypeUtils.getReferredType(xmlParserData.restTypes.peek()), xmlParserData.currentNode);
        }
        if (xmlParserData.siblings.contains(elemQName) && !xmlParserData.siblings.get(elemQName)) {
            xmlParserData.siblings.put(elemQName, true);
        }

        if (isEndOfRestField(xmlParserData)) {
            exitRestField(elemQName, xmlParserData);
            return true;
        }

        if (!isEndOfCurrentScope(xmlParserData)) {
            return false;
        }

        xmlParserData.currentNode = (BMap<BString, Object>) xmlParserData.nodesStack.pop();
        popParent(xmlParserData);
        if (xmlParserData.siblings.contains(elemQName)) {
            // TODO: This place behaviour is strange need to check and fix it, Properly.
            popMappingTypeStacks(xmlParserData);
            //            xmlParserData.attributeHierarchy.pop();
            xmlParserData.arrayIndexes.pop();
        }
        xmlParserData.restFieldsPoints.pop();
        xmlParserData.siblings.put(elemQName, true);
        if (isEndOfRestField(xmlParserData)) {
            exitRestField(elemQName, xmlParserData);
            return true;
        }
        return false;
    }

    // An element without text leaves the placeholder map, or no new array member, in a simple rest field.
    // A non-nilable array rest type skips such an element.
    private void handleEmptySimpleRestElement(BString fieldName, Type restType, BMap<BString, Object> node) {
        Object value = node.get(fieldName);
        if (value instanceof BArray array) {
            if (array.getLength() == restArrayLengthBeforeElement
                    && restType instanceof ArrayType arrayType && arrayType.getElementType().isNilable()) {
                array.append(null);
            }
            return;
        }
        if (value instanceof BMap) {
            throw DiagnosticLog.error(DiagnosticErrorCode.FIELD_CANNOT_CAST_INTO_TYPE, fieldName, restType);
        }
    }

    private boolean isEndOfRestField(XmlParserData xmlParserData) {
        return !xmlParserData.restFieldsPoints.isEmpty() && xmlParserData.restFieldsPoints.peek() != null
                && isEndOfCurrentScope(xmlParserData);
    }

    @SuppressWarnings("unchecked")
    private void exitRestField(QualifiedName elemQName, XmlParserData xmlParserData) {
        xmlParserData.currentNode = (BMap<BString, Object>) xmlParserData.nodesStack.pop();
        popParent(xmlParserData);
        xmlParserData.restFieldsPoints.pop();
        xmlParserData.siblings.put(elemQName, true);
    }

    // Closes the scopes opened by handleRestField and updateStacksWhenRecordAsRestType for a record-typed rest field.
    @SuppressWarnings("unchecked")
    private BMap<BString, Object> exitRecordRestField(QualifiedName elemQName, XmlParserData xmlParserData) {
        BMap<BString, Object> parentNode = (BMap<BString, Object>) xmlParserData.nodesStack.pop();
        popParent(xmlParserData);
        exitRestField(elemQName, xmlParserData);
        return parentNode;
    }

    private void readTextRest(XMLStreamReader xmlStreamReader,
                              BString currentFieldName,
                              XmlParserData xmlParserData) throws XMLStreamException {
        TextValue textValue = readJoinedText(xmlStreamReader);
        String text = textValue.text;

        if (text.strip().isBlank() || pendingRepeatedRestField != null) {
            return;
        }

        BString bText = StringUtils.fromString(text);
        Type restType = TypeUtils.getReferredType(xmlParserData.restTypes.peek());

        Type textType = restType;
        if (textValue.isCommentInTheMiddle) {
            if (!DataUtils.canHoldString(DataUtils.getArrayMemberOrType(restType))) {
                throw DiagnosticLog.error(DiagnosticErrorCode.INVALID_TYPE, restType, PredefinedTypes.TYPE_STRING);
            }
            textType = DataUtils.getSplitTextType(restType);
        }

        convertTextRestAndUpdateCurrentNodeForRestType(xmlParserData.currentNode,
                currentFieldName, bText, textType, restType, xmlParserData);
    }

    @SuppressWarnings("unchecked")
    private void convertTextRestAndUpdateCurrentNodeForRestType(BMap<BString, Object> currentNode,
                                                                BString currentFieldName, BString bText,
                                                                Type textType, Type restType,
                                                                XmlParserData xmlParserData) {
        Object currentElement = currentNode.get(currentFieldName);
        if (currentElement instanceof BArray bArray && DataUtils.isSimpleType(restType)) {
            addToRestArray(bArray, bText, textType, xmlParserData);
            return;
        }

        Object result = convertStringToRestExpType(bText, textType);
        if (currentElement instanceof BArray bArray) {
            bArray.add(bArray.getLength() - 1, result);
        } else if (currentElement instanceof BMap && !((BMap<BString, Object>) currentElement).isEmpty()) {
            ((BMap<BString, Object>) currentElement).put(
                    StringUtils.fromString(xmlParserData.textFieldName), result);
        } else {
            currentNode.put(currentFieldName, result);
        }
    }

    private void addToRestArray(BArray bArray, BString bText, Type restType, XmlParserData xmlParserData) {
        ArrayType arrayType = (ArrayType) TypeUtils.getReferredType(bArray.getType());
        if (arrayType.getState() == ArrayType.ArrayState.OPEN) {
            bArray.append(convertStringToRestExpType(bText, restType));
            return;
        }
        // A closed array is created with filler values, so its length does not count the elements read so far.
        int index = xmlParserData.closedRestArrayLengths.getOrDefault(bArray, 0);
        if (index >= arrayType.getSize()) {
            DataUtils.logArrayMismatchErrorIfProjectionNotAllowed(xmlParserData.allowDataProjection);
            return;
        }
        bArray.add(index, convertStringToRestExpType(bText, restType));
        xmlParserData.closedRestArrayLengths.put(bArray, index + 1);
    }

    private QualifiedName getLastElementInSiblings(Map<QualifiedName, Boolean> siblings) {
        Object[] arr = siblings.keySet().toArray();
        QualifiedName lastElement = null;
        if (arr.length != 0) {
            lastElement = (QualifiedName) arr[arr.length - 1];
        }
        return lastElement;
    }

    @SuppressWarnings("unchecked")
    private Map<QualifiedName, Field> getAllFieldsInRecordType(RecordType recordType, XmlParserData xmlParserData) {
        BMap<BString, Object> annotations = recordType.getAnnotations();
        HashMap<String, QualifiedName> modifiedNames = new LinkedHashMap<>();
        for (BString annotationKey : annotations.getKeys()) {
            String keyStr = annotationKey.getValue();
            if (keyStr.contains(Constants.FIELD)) {
                // Capture namespace and name from the field annotation.
                String fieldName = keyStr.split(Constants.FIELD_REGEX)[1];
                Map<BString, Object> fieldAnnotation = (Map<BString, Object>) annotations.get(annotationKey);
                QualifiedName fieldQName = DataUtils.getFieldNameFromRecord(fieldAnnotation, fieldName,
                        xmlParserData.useSemanticEquality);
                fieldQName.setLocalPart(getModifiedName(fieldAnnotation, fieldName));
                modifiedNames.put(fieldName, fieldQName);
            }
        }

        Map<QualifiedName, Field> fieldMap = new HashMap<>();
        Map<String, List<QualifiedName>> fieldNames = new HashMap<>();
        Map<String, Field> recordFields = recordType.getFields();
        for (String key : recordFields.keySet()) {
            QualifiedNameMap<Field> attributeMap = xmlParserData.attributeHierarchy.peek();
            QualifiedName modifiedQName =
                    modifiedNames.getOrDefault(key,
                            QualifiedNameFactory.createQualifiedName(Constants.NS_ANNOT_NOT_DEFINED, key, "",
                                    xmlParserData.useSemanticEquality));
            String localName = modifiedQName.getLocalPart();
            if (attributeMap.contains(modifiedQName) && modifiedQName.getAttributeState() == NOT_DEFINED) {
                if (!key.equals(attributeMap.get(modifiedQName).getFieldName())) {
                    modifiedQName.setAttributeState(ELEMENT);
                    fieldMap.put(modifiedQName, recordFields.get(key));
                    fieldNames.put(localName, new ArrayList<>(List.of(modifiedQName)));
                }
            } else if (fieldMap.containsKey(modifiedQName)) {
                throw DiagnosticLog.error(DiagnosticErrorCode.DUPLICATE_FIELD, localName);
            } else if (fieldNames.containsKey(localName)) {
                List<QualifiedName> qNames = fieldNames.get(localName);
                qNames.forEach(qName -> {
                    if (DataUtils.isSameAttributeFlag(qName.getAttributeState(), modifiedQName.getAttributeState())
                            && DataUtils.isSameNamespace(qName, modifiedQName)) {
                        throw DiagnosticLog.error(DiagnosticErrorCode.DUPLICATE_FIELD, localName);
                    }
                });
                fieldMap.put(modifiedQName, recordFields.get(key));
                fieldNames.get(localName).add(modifiedQName);
            } else if (!attributeMap.contains(modifiedQName)) {
                fieldMap.put(modifiedQName, recordFields.get(key));
                fieldNames.put(localName, new ArrayList<>(List.of(modifiedQName)));
            }
        }
        return fieldMap;
    }

    @SuppressWarnings("unchecked")
    private Map<QualifiedName, Field> getAllAttributesInRecordType(RecordType recordType, boolean useSemanticEquality) {
        BMap<BString, Object> annotations = recordType.getAnnotations();
        Map<QualifiedName, Field> attributes = new HashMap<>();
        for (BString annotationKey : annotations.getKeys()) {
            String keyStr = annotationKey.getValue();
            if (keyStr.contains(Constants.FIELD) && DataUtils.isAttributeField(annotationKey, annotations)) {
                String attributeName = keyStr.split(Constants.FIELD_REGEX)[1].replaceAll("\\\\", "");
                Map<BString, Object> fieldAnnotation = (Map<BString, Object>) annotations.get(annotationKey);
                QualifiedName fieldQName = DataUtils.getFieldNameFromRecord(fieldAnnotation, attributeName,
                        useSemanticEquality);
                fieldQName.setLocalPart(getModifiedName(fieldAnnotation, attributeName));
                fieldQName.setAttributeState(ATTRIBUTE);
                attributes.put(fieldQName, recordType.getFields().get(attributeName));
            }
        }
        return attributes;
    }

    @SuppressWarnings("unchecked")
    private String getModifiedName(Map<BString, Object> fieldAnnotation, String attributeName) {
        for (BString key : fieldAnnotation.keySet()) {
            if (key.getValue().endsWith(Constants.NAME)) {
                return ((Map<BString, Object>) fieldAnnotation.get(key)).get(Constants.VALUE).toString();
            }
        }
        return attributeName;
    }

    private void handleAttributes(XMLStreamReader xmlStreamReader, XmlParserData xmlParserData) {
        for (int i = 0; i < xmlStreamReader.getAttributeCount(); i++) {
            QName attributeQName = xmlStreamReader.getAttributeName(i);
            QualifiedName attQName = QualifiedNameFactory.createQualifiedName(attributeQName.getNamespaceURI(),
                    xmlParserData.attributePrefix + attributeQName.getLocalPart(), attributeQName.getPrefix(),
                    ATTRIBUTE, xmlParserData.useSemanticEquality);
            Field field = xmlParserData.attributeHierarchy.peek().remove(attQName);
            boolean isDeclaredAttribute = field != null;
            if (field == null) {
                // Here attQName state is set to NOT_DEFINED since it accessed from field hierarchy.
                attQName.setAttributeState(NOT_DEFINED);
                Optional<Field> f = getFieldFromFieldHierarchy(attQName, xmlParserData);
                if (f.isEmpty()) {
                    continue;
                }
                field = f.get();
            }

            String value = xmlStreamReader.getAttributeValue(i);
            Object convertedValue;
            try {
                convertedValue = convertStringToExpType(StringUtils.fromString(value), field.getFieldType());
            } catch (Exception e) {
                if (!isDeclaredAttribute || !(e instanceof BError)
                        || DataUtils.keepsFieldForUnconvertedAttribute(field)) {
                    // For an undeclared attribute, the type is that of an element with the same name.
                    continue;
                }
                if (!TypeUtils.getReferredType(field.getFieldType()).isNilable()) {
                    throw DataUtils.getAttributeConversionError(field, attributeQName.getLocalPart(), value);
                }
                convertedValue = null;
            }
            xmlParserData.currentNode.put(StringUtils.fromString(field.getFieldName()), convertedValue);
        }
    }

    private Optional<Field> getFieldFromFieldHierarchy(QualifiedName attQName, XmlParserData xmlParserData) {
        Field field;
        if (xmlParserData.visitedFieldHierarchy.peek().contains(attQName)) {
            field = xmlParserData.visitedFieldHierarchy.peek().get(attQName);
        } else {
            field = xmlParserData.fieldHierarchy.peek().remove(attQName);
            xmlParserData.visitedFieldHierarchy.peek().put(attQName, field);
        }

        if (field != null) {
            return Optional.of(field);
        }

        if (xmlParserData.allowDataProjection) {
            return Optional.empty();
        }
        throw DiagnosticLog.error(DiagnosticErrorCode.UNDEFINED_FIELD, attQName.getLocalPart(),
                xmlParserData.rootRecord);
    }

    private boolean addContentToRestField(String text, Type restType, XmlParserData xmlParserData) {
        BString textFieldName = StringUtils.fromString(xmlParserData.textFieldName);
        if (xmlParserData.currentNode.containsKey(textFieldName)) {
            return xmlParserData.allowDataProjection;
        }
        try {
            xmlParserData.currentNode.put(textFieldName,
                    convertToRestValue(StringUtils.fromString(text), TypeUtils.getReferredType(restType)));
            return true;
        } catch (BError e) {
            return false;
        }
    }

    private Object convertToRestValue(BString value, Type restType) {
        Object converted = convertStringToRestExpType(value, restType);
        if (restType.getTag() != TypeTags.ARRAY_TAG) {
            return converted;
        }
        BArray array = DataUtils.createArrayValue(restType);
        array.append(converted);
        return array;
    }

    private void handleAttributesRest(XMLStreamReader xmlStreamReader, Type restType, BMap<BString, Object> mapNode,
                                      boolean useSemanticEquality) {
        for (int i = 0; i < xmlStreamReader.getAttributeCount(); i++) {
            QName attributeQName = xmlStreamReader.getAttributeName(i);
            QualifiedName attQName = QualifiedNameFactory.createQualifiedName(attributeQName.getNamespaceURI(),
                    attributeQName.getLocalPart(), attributeQName.getPrefix(), ATTRIBUTE, useSemanticEquality);
            try {
                mapNode.put(StringUtils.fromString(attQName.getLocalPart()), convertStringToRestExpType(
                        StringUtils.fromString(xmlStreamReader.getAttributeValue(i)), restType));
            } catch (Exception e) {
                // Ignore: Expected type will mismatch when element and attribute having same name.
            }
        }
    }

    private Optional<Object> handleRecordRestType(XmlParserData xmlParserData, XMLStreamReader xmlStreamReader) {
        xmlParserData.currentField = null;
        Type restType = TypeUtils.getReferredType(xmlParserData.restTypes.peek());
        QualifiedName elementQName = getElementName(xmlStreamReader, xmlParserData.useSemanticEquality);
        String fieldName = elementQName.getLocalPart(); // Since local part equals to field name.
        switch (restType.getTag()) {
            case TypeTags.RECORD_TYPE_TAG -> {
                if (xmlParserData.currentNode.get(StringUtils.fromString(fieldName)) != null) {
                    throw DiagnosticLog.error(DiagnosticErrorCode.FOUND_ARRAY_FOR_NON_ARRAY_TYPE, restType, fieldName);
                }
                RecordType recordType = (RecordType) restType;
                updateStacksWhenRecordAsRestType(elementQName, xmlParserData);
                xmlParserData.currentNode = updateNextValue(recordType, fieldName, restType, xmlParserData);
                handleAttributes(xmlStreamReader, xmlParserData);
                parseRecordRest(xmlParserData);
                return Optional.of(exitRecordRestField(elementQName, xmlParserData));
            }
            case TypeTags.ARRAY_TAG -> {
                ArrayType arrayType = (ArrayType) restType;
                Type elemType = TypeUtils.getReferredType(arrayType.getElementType());
                HashMap<String, Integer> indexes = xmlParserData.arrayIndexes.peek();
                if (indexes.containsKey(fieldName)) {
                    indexes.put(fieldName, indexes.get(fieldName) + 1);
                } else {
                    indexes.put(fieldName, 0);
                }

                if (elemType.getTag() == TypeTags.RECORD_TYPE_TAG) {
                    updateStacksWhenRecordAsRestType(elementQName, xmlParserData);
                    // Create an array value since expected type is an array.
                    if (!xmlParserData.currentNode.containsKey(StringUtils.fromString(fieldName))) {
                        xmlParserData.currentNode.put(StringUtils.fromString(fieldName),
                                DataUtils.createArrayValue(arrayType));
                    }
                    xmlParserData.currentNode =
                            updateNextValue((RecordType) elemType, fieldName, arrayType, xmlParserData);
                    handleAttributes(xmlStreamReader, xmlParserData);
                    parseRecordRest(xmlParserData);
                    return Optional.of(exitRecordRestField(elementQName, xmlParserData));
                }
            }
        }
        return Optional.empty();
    }

    private void updateStacksWhenRecordAsRestType(QualifiedName elementQName, XmlParserData xmlParserData) {
        if (!xmlParserData.siblings.contains(elementQName)) {
            xmlParserData.siblings.put(elementQName, false);
        }
        pushParent(xmlParserData);
        xmlParserData.siblings = new QualifiedNameMap<>(new LinkedHashMap<>());
    }

    private QualifiedName getElementName(XMLStreamReader xmlStreamReader, boolean useSemanticEquality) {
        QName qName = xmlStreamReader.getName();
        return QualifiedNameFactory.createQualifiedName(qName.getNamespaceURI(), qName.getLocalPart(),
                qName.getPrefix(), ELEMENT, useSemanticEquality);
    }

    /**
     * Tracks the element depth of the reader. A start tag and its end tag report the same depth.
     *
     * @since 1.7.2
     */
    static class DepthTrackingStreamReader extends StreamReaderDelegate {
        private int depth = 0;
        private boolean afterEndElement = false;
        private final List<Map<String, String>> declaredNamespaces = new ArrayList<>();

        DepthTrackingStreamReader(XMLStreamReader reader) {
            super(reader);
        }

        @Override
        public int next() throws XMLStreamException {
            if (afterEndElement) {
                depth--;
                declaredNamespaces.remove(declaredNamespaces.size() - 1);
                afterEndElement = false;
            }
            int event = super.next();
            if (event == START_ELEMENT) {
                depth++;
                declaredNamespaces.add(readDeclaredNamespaces());
            } else if (event == END_ELEMENT) {
                afterEndElement = true;
            }
            return event;
        }

        private Map<String, String> readDeclaredNamespaces() {
            int count = getNamespaceCount();
            if (count == 0) {
                return Map.of();
            }
            Map<String, String> namespaces = new LinkedHashMap<>();
            for (int i = 0; i < count; i++) {
                String prefix = getNamespacePrefix(i);
                String uri = getNamespaceURI(i);
                namespaces.put(prefix == null ? "" : prefix, uri == null ? "" : uri);
            }
            return namespaces;
        }

        // The namespaces in scope at the current element that its ancestors declare.
        Map<String, String> getAncestorNamespaces() {
            Map<String, String> namespaces = new LinkedHashMap<>();
            for (int i = 0; i < declaredNamespaces.size() - 1; i++) {
                namespaces.putAll(declaredNamespaces.get(i));
            }
            return namespaces;
        }

        @Override
        public int nextTag() {
            throw new UnsupportedOperationException("advance with next() to keep the element depth");
        }

        @Override
        public String getElementText() {
            throw new UnsupportedOperationException("advance with next() to keep the element depth");
        }

        int getDepth() {
            return depth;
        }
    }

    /**
     * Limits the characters entity references and attribute defaults add to max(10M, 10 x input).
     *
     * @since 1.7.2
     */
    static class ExpansionLimitingStreamReader extends StreamReaderDelegate {
        private final XmlInputReader input;
        private long charactersDelivered = 0;
        private boolean limitExceeded = false;

        ExpansionLimitingStreamReader(XMLStreamReader reader, XmlInputReader input) {
            super(reader);
            this.input = input;
        }

        // Callers may ignore the error thrown while reading a value, so it is raised again on the next event.
        @Override
        public int next() throws XMLStreamException {
            if (limitExceeded) {
                throw limitError();
            }
            return super.next();
        }

        @Override
        public String getText() {
            return count(super.getText());
        }

        @Override
        public String getAttributeValue(int index) {
            return count(super.getAttributeValue(index));
        }

        @Override
        public String getAttributeValue(String namespaceUri, String localName) {
            return count(super.getAttributeValue(namespaceUri, localName));
        }

        private String count(String value) {
            if (value != null) {
                charactersDelivered += value.length();
                long charactersRead = input.getCharactersRead();
                if (charactersDelivered - charactersRead
                        > Math.max(MAX_EXPANDED_CHARACTERS, EXPANSION_FACTOR * charactersRead)) {
                    limitExceeded = true;
                    throw limitError();
                }
            }
            return value;
        }

        private static BError limitError() {
            return DiagnosticLog.createXmlError(PARSE_ERROR_PREFIX + "entity expansion limit exceeded");
        }
    }

    /**
     * Represents the content of an XML element.
     *
     * @since 0.1.0
     */
    static class TextValue {
        String text;
        boolean isCommentInTheMiddle = false;
    }
}
