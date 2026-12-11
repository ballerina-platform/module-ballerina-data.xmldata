/*
 * Copyright (c) 2024, WSO2 LLC. (https://www.wso2.com).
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

package io.ballerina.lib.data.xmldata.utils;

import io.ballerina.lib.data.xmldata.utils.xsd.ChoiceInfo;
import io.ballerina.lib.data.xmldata.utils.xsd.ElementInfo;
import io.ballerina.lib.data.xmldata.utils.xsd.ModelGroupInfo;
import io.ballerina.lib.data.xmldata.utils.xsd.SequenceInfo;
import io.ballerina.runtime.api.creators.ValueCreator;
import io.ballerina.runtime.api.types.ArrayType;
import io.ballerina.runtime.api.types.Field;
import io.ballerina.runtime.api.types.RecordType;
import io.ballerina.runtime.api.types.Type;
import io.ballerina.runtime.api.types.TypeTags;
import io.ballerina.runtime.api.types.UnionType;
import io.ballerina.runtime.api.utils.StringUtils;
import io.ballerina.runtime.api.utils.TypeUtils;
import io.ballerina.runtime.api.values.BMap;
import io.ballerina.runtime.api.values.BString;

import java.util.HashMap;
import java.util.Map;

import static io.ballerina.lib.data.xmldata.utils.DataUtils.XmlAnalyzerMetaData;
import static io.ballerina.lib.data.xmldata.utils.DataUtils.popMappingTypeStacks;

/**
 * A util class for the xsd validation.
 *
 * @since 1.1.0
 */
public class XsdUtils {
    public static void initializeXsdInformation(RecordType recordType, XmlAnalyzerMetaData parserData) {
        BMap<BString, Object> annotations = recordType.getAnnotations();
        for (BString annotationKey : annotations.getKeys()) {
            String key = annotationKey.getValue();
            if (key.contains(Constants.FIELD)) {
                String fieldName = key.split(Constants.FIELD_REGEX)[1].replaceAll("\\\\", "");
                Map<BString, Object> fieldAnnotation = (Map<BString, Object>) annotations.get(annotationKey);
                String xmlElementName = DataUtils.getModifiedName(fieldAnnotation, fieldName);
                for (BString fieldAnnotationKey: fieldAnnotation.keySet()) {
                    String fieldAnnotationKeyStr = fieldAnnotationKey.getValue();
                    if (fieldAnnotationKeyStr.startsWith(Constants.MODULE_NAME)) {
                        handleModuleXsdAnnotations(fieldAnnotation, fieldAnnotationKeyStr, fieldName,
                                recordType, fieldAnnotationKey, xmlElementName, parserData);
                    }
                }
            }
        }
    }

    public static void handleModuleXsdAnnotations(Map<BString, Object> fieldAnnotation, String fieldAnnotationKeyStr,
                                            String fieldName, RecordType recordType, BString fieldAnnotationKey,
                                            String xmlElementName, XmlAnalyzerMetaData parserData) {
        if (fieldAnnotationKeyStr.endsWith(Constants.ELEMENT)) {
            handleModuleXsdElementAnnotation(fieldAnnotation, fieldAnnotationKey,
                    fieldName, xmlElementName, parserData);
        } else if (fieldAnnotationKeyStr.endsWith(Constants.SEQUENCE)) {
            handleModuleXsdSequenceAnnotations(fieldAnnotation, fieldName, recordType,
                    fieldAnnotationKey, parserData);
        } else if (fieldAnnotationKeyStr.endsWith(Constants.CHOICE)) {
            handleModuleChoiceSequenceAnnotations(fieldAnnotation, fieldName, recordType,
                    fieldAnnotationKey, parserData);
        }
    }

    public static void handleModuleXsdElementAnnotation(Map<BString, Object> fieldAnnotation,
                BString fieldAnnotationKey, String fieldName, String xmlElementName, XmlAnalyzerMetaData parserData) {
        BMap<BString, Object> fieldAnnotationValue = (BMap<BString, Object>) fieldAnnotation.get(fieldAnnotationKey);
        parserData.xmlElementInfo.peek().put(xmlElementName,
                new ElementInfo(xmlElementName, fieldName, fieldAnnotationValue));
    }

    public static void handleModuleXsdSequenceAnnotations(Map<BString, Object> fieldAnnotation, String fieldName,
                                    RecordType recordType, BString fieldAnnotationKey, XmlAnalyzerMetaData parserData) {
        BMap<BString, Object> fieldAnnotationValue = (BMap<BString, Object>) fieldAnnotation.get(fieldAnnotationKey);
        Type fieldType = TypeUtils.getReferredType(recordType
                .getFields().get(fieldName).getFieldType());
        if (fieldType instanceof RecordType recType) {
            parserData.xsdModelGroupInfo.peek().put(fieldName,
                    new SequenceInfo(fieldName,
                            fieldAnnotationValue, recType, parserData.xmlElementInfo));
        } else if (fieldType instanceof ArrayType arrayType) {
            Type elementType = TypeUtils.getReferredType(arrayType.getElementType());
            if (elementType instanceof RecordType recType) {
                parserData.xsdModelGroupInfo.peek().put(fieldName,
                        new SequenceInfo(fieldName,
                                fieldAnnotationValue, recType, parserData.xmlElementInfo));
            } else {
                throw DiagnosticLog.error(DiagnosticErrorCode.INVALID_SEQUENCE_ANNOTATION, fieldName, fieldType);
            }
        } else {
            throw DiagnosticLog.error(DiagnosticErrorCode.INVALID_SEQUENCE_ANNOTATION, fieldName, fieldType);
        }
    }

    public static void handleModuleChoiceSequenceAnnotations(Map<BString, Object> fieldAnnotation, String fieldName,
                                   RecordType recordType, BString fieldAnnotationKey, XmlAnalyzerMetaData parserData) {
        BMap<BString, Object> fieldAnnotationValue = (BMap<BString, Object>) fieldAnnotation.get(fieldAnnotationKey);
        Type fieldType = TypeUtils.getReferredType(recordType
                .getFields().get(fieldName).getFieldType());
        if (fieldType instanceof RecordType recType) {
            parserData.xsdModelGroupInfo.peek().put(fieldName,
                    new ChoiceInfo(fieldName, fieldAnnotationValue, recType, parserData.xmlElementInfo, false));
        } else if (fieldType instanceof ArrayType arrayType) {
            Type elementType = TypeUtils.getReferredType(arrayType.getElementType());
            if (elementType instanceof RecordType recType) {
                parserData.xsdModelGroupInfo.peek().put(fieldName,
                        new ChoiceInfo(fieldName, fieldAnnotationValue, recType, parserData.xmlElementInfo, true));
            } else {
                throw DiagnosticLog.error(DiagnosticErrorCode.INVALID_CHOICE_ANNOTATION, fieldName, fieldType);
            }
        } else {
            throw DiagnosticLog.error(DiagnosticErrorCode.INVALID_CHOICE_ANNOTATION, fieldName, fieldType);
        }
    }

    public static void validateCurrentElementInfo(XmlAnalyzerMetaData xmlAnalyzerMetaData) {
        if (!xmlAnalyzerMetaData.xmlElementInfo.isEmpty()) {
            xmlAnalyzerMetaData.xmlElementInfo.peek().forEach((key, value) -> value.validate());
        }
    }

    public static void validateElementInfoStack(XmlAnalyzerMetaData xmlAnalyzerMetaData) {
        while (!xmlAnalyzerMetaData.xmlElementInfo.isEmpty()) {
            xmlAnalyzerMetaData.xmlElementInfo.pop().forEach((key, value) -> value.validate());
        }
    }

    public static void validateModelGroupInfoStack(XmlAnalyzerMetaData xmlAnalyzerMetaData) {
        while (!xmlAnalyzerMetaData.xsdModelGroupInfo.isEmpty()) {
            xmlAnalyzerMetaData.xsdModelGroupInfo.pop().forEach((key, value) -> value.validateMinOccurrences());
        }
    }

public static void popXsdValidationStacks(XmlAnalyzerMetaData xmlAnalyzerMetaData) {
        xmlAnalyzerMetaData.xsdModelGroupInfo.pop().forEach((key, value) -> value.validateMinOccurrences());
        xmlAnalyzerMetaData.xmlElementInfo.pop();
    }

    public static void updateElementOccurrence(XmlAnalyzerMetaData xmlAnalyzerMetaData, QualifiedName elemQName) {
        if (!xmlAnalyzerMetaData.xmlElementInfo.isEmpty()) {
            HashMap<String, ElementInfo> elementInfo = xmlAnalyzerMetaData.xmlElementInfo.peek();
            if (elementInfo.containsKey(elemQName.getLocalPart())) {
                elementInfo.get(elemQName.getLocalPart()).updateOccurrences();
            }
        }
    }

    public static void validateModelGroupStack(XmlAnalyzerMetaData xmlAnalyzerMetaData,
                                         QualifiedName elemQName, boolean isStartElement) {
        String localPart = elemQName.getLocalPart();
        while (!xmlAnalyzerMetaData.modelGroupStack.isEmpty()) {
            ModelGroupInfo modelGroup = xmlAnalyzerMetaData.modelGroupStack.peek();
            if ((!modelGroup.isElementContains(localPart)
                    && !modelGroup.isMiddleOfModelGroup())) {
                validateModelGroup(modelGroup, xmlAnalyzerMetaData);
                continue;
            }

            if (isStartElement && modelGroup.predictStartNewModelGroup(localPart)) {
                validateModelGroup(modelGroup, xmlAnalyzerMetaData, false);
                return;
            }

            if (modelGroup.isElementContains(localPart)) {
                modelGroup.visit(localPart, isStartElement);
            }
            return;
        }
    }

    public static void validateModelGroup(ModelGroupInfo modelGroup, XmlAnalyzerMetaData xmlAnalyzerMetaData) {
        validateModelGroup(modelGroup, xmlAnalyzerMetaData, true);
    }

    public static void validateModelGroup(ModelGroupInfo modelGroup,
                                          XmlAnalyzerMetaData xmlAnalyzerMetaData, boolean isTerminated) {
        initializeAnyAnnotatedArrayFields(xmlAnalyzerMetaData.currentNode, xmlAnalyzerMetaData.rootRecord);
        if (modelGroup instanceof ChoiceInfo choiceInfo && !xmlAnalyzerMetaData.xsdModelGroupInfo.isEmpty()) {
            xmlAnalyzerMetaData.xsdModelGroupInfo.peek().forEach((key, nestedGroup) -> {
                if (choiceInfo.isUnusedNestedGroupField(key)) {
                    nestedGroup.notifyNestedGroupCompleted(null);
                }
            });
        }
        modelGroup.validate();
        if (isTerminated) {
            modelGroup.validateMinOccurrences();
        }
        String completedFieldName = modelGroup.getFieldName();
        if (xmlAnalyzerMetaData instanceof DataUtils.XmlAnalyzerData analyzerData) {
            try {
                analyzerData.unionFieldsCompleter.accept(analyzerData.currentNode, analyzerData);
            } finally {
                analyzerData.unionFields.remove(analyzerData.currentNode);
            }
        }
        DataUtils.validateFixedLengthArrays(xmlAnalyzerMetaData, xmlAnalyzerMetaData.currentNode);
        xmlAnalyzerMetaData.currentNode = (BMap<BString, Object>) xmlAnalyzerMetaData.nodesStack.pop();
        xmlAnalyzerMetaData.modelGroupStack.pop();
        xmlAnalyzerMetaData.rootRecord = xmlAnalyzerMetaData.recordTypeStack.pop();
        validateCurrentElementInfo(xmlAnalyzerMetaData);
        popElementStacksForValidatingGroup(xmlAnalyzerMetaData);
        if (!xmlAnalyzerMetaData.modelGroupStack.isEmpty()) {
            xmlAnalyzerMetaData.modelGroupStack.peek().notifyNestedGroupCompleted(completedFieldName);
        }
    }

    private static void initializeAnyAnnotatedArrayFields(BMap<BString, Object> recordValue, RecordType recordType) {
        if (recordValue == null || recordType == null) {
            return;
        }
        for (Map.Entry<String, Field> entry : recordType.getFields().entrySet()) {
            String fieldName = entry.getValue().getFieldName();
            BString fieldKey = StringUtils.fromString(fieldName);
            Object currentValue = recordValue.get(fieldKey);

            if (currentValue == null && DataUtils.isFieldAnnotatedWithAny(recordType, fieldName)) {
                Type fieldType = TypeUtils.getReferredType(entry.getValue().getFieldType());
                ArrayType arrayType = getArrayTypeFromField(fieldType);
                if (arrayType != null) {
                    recordValue.put(fieldKey, ValueCreator.createArrayValue(arrayType));
                }
            }
        }
    }

    private static ArrayType getArrayTypeFromField(Type fieldType) {
        if (fieldType.getTag() == TypeTags.ARRAY_TAG) {
            return (ArrayType) fieldType;
        } else if (fieldType.getTag() == TypeTags.UNION_TAG) {
            for (Type memberType : ((UnionType) fieldType).getMemberTypes()) {
                Type referredMemberType = TypeUtils.getReferredType(memberType);
                if (referredMemberType.getTag() == TypeTags.ARRAY_TAG) {
                    return (ArrayType) referredMemberType;
                }
            }
        }
        return null;
    }

    public static void popElementStacksForValidatingGroup(XmlAnalyzerMetaData xmlAnalyzerMetaData) {
        popMappingTypeStacks(xmlAnalyzerMetaData);
        xmlAnalyzerMetaData.attributeHierarchy.pop();
        xmlAnalyzerMetaData.arrayIndexes.pop();
        xmlAnalyzerMetaData.xsdModelGroupInfo.pop().forEach((key, value) -> value.validateMinOccurrences());
        xmlAnalyzerMetaData.xmlElementInfo.pop();
    }
}
