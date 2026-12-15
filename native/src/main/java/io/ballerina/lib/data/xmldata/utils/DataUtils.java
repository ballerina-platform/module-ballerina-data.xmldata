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

package io.ballerina.lib.data.xmldata.utils;

import io.ballerina.lib.data.xmldata.FromString;
import io.ballerina.lib.data.xmldata.utils.xsd.ChoiceInfo;
import io.ballerina.lib.data.xmldata.utils.xsd.ElementInfo;
import io.ballerina.lib.data.xmldata.utils.xsd.ModelGroupInfo;
import io.ballerina.lib.data.xmldata.utils.xsd.SequenceInfo;
import io.ballerina.runtime.api.Module;
import io.ballerina.runtime.api.creators.TypeCreator;
import io.ballerina.runtime.api.creators.ValueCreator;
import io.ballerina.runtime.api.flags.SymbolFlags;
import io.ballerina.runtime.api.types.AnnotatableType;
import io.ballerina.runtime.api.types.ArrayType;
import io.ballerina.runtime.api.types.Field;
import io.ballerina.runtime.api.types.FiniteType;
import io.ballerina.runtime.api.types.MapType;
import io.ballerina.runtime.api.types.PredefinedTypes;
import io.ballerina.runtime.api.types.RecordType;
import io.ballerina.runtime.api.types.ReferenceType;
import io.ballerina.runtime.api.types.TupleType;
import io.ballerina.runtime.api.types.Type;
import io.ballerina.runtime.api.types.TypeTags;
import io.ballerina.runtime.api.types.UnionType;
import io.ballerina.runtime.api.utils.JsonUtils;
import io.ballerina.runtime.api.utils.StringUtils;
import io.ballerina.runtime.api.utils.TypeUtils;
import io.ballerina.runtime.api.utils.ValueUtils;
import io.ballerina.runtime.api.values.BArray;
import io.ballerina.runtime.api.values.BError;
import io.ballerina.runtime.api.values.BMap;
import io.ballerina.runtime.api.values.BString;
import io.ballerina.runtime.api.values.BTypedesc;
import io.ballerina.runtime.api.values.BXml;
import io.ballerina.runtime.api.values.BXmlItem;
import io.ballerina.stdlib.constraint.Constraints;

import java.io.IOException;
import java.io.Reader;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.Stack;
import java.util.function.BiConsumer;
import java.util.function.UnaryOperator;

import javax.xml.namespace.QName;

import static io.ballerina.lib.data.xmldata.utils.XsdUtils.popXsdValidationStacks;
import static io.ballerina.lib.data.xmldata.utils.QualifiedName.AttributeState.ATTRIBUTE;
import static io.ballerina.lib.data.xmldata.utils.QualifiedName.AttributeState.ELEMENT;
import static io.ballerina.lib.data.xmldata.utils.QualifiedName.AttributeState.NOT_DEFINED;

/**
 * A util class for the Data package's native implementation.
 *
 * @since 0.1.0
 */
public class DataUtils {
    public static final String ANY = "Any";
    private static final String ATTRIBUTE_PREFIX = "attribute_";
    private static final String VALUE = "value";
    // Owns the map types that carry the element name of an array member from toXml's record processing to ToXmlUtils.
    private static final Module ARRAY_MEMBER_MODULE = new Module("ballerina", "data.xmldata.arrayMember", "0");
    private static final MapType ROOT_RECORD_TYPE = TypeCreator.createMapType("rootRecord",
            PredefinedTypes.TYPE_JSON, new Module("ballerina", "data.xmldata.rootRecord", "0"));

    @SuppressWarnings("unchecked")
    public static QualifiedName validateAndGetXmlNameFromRecordAnnotation(RecordType recordType, String recordName,
                                                                          QualifiedName elementName,
                                                                          boolean useSemanticEquality) {
        BMap<BString, Object> annotations = recordType.getAnnotations();
        String localName = recordName;
        for (BString annotationsKey : annotations.getKeys()) {
            if (isNameAnnotationKey(annotationsKey.getValue())) {
                String name = ((BMap<BString, Object>) annotations.get(annotationsKey)).get(Constants.VALUE).toString();
                String localPart = elementName.getLocalPart();
                if (!name.equals(localPart)) {
                    throw DiagnosticLog.error(DiagnosticErrorCode.TYPE_NAME_MISMATCH_WITH_XML_ELEMENT, name, localPart);
                }
                localName = name;
                break;
            }
        }

        // Handle the namespace annotation.
        for (BString annotationsKey : annotations.getKeys()) {
            String key = annotationsKey.getValue();
            if (isNamespaceAnnotationKey(key)) {
                Map<BString, Object> namespaceAnnotation =
                        ((Map<BString, Object>) annotations.get(StringUtils.fromString(key)));
                BString uri = (BString) namespaceAnnotation.get(Constants.URI);
                BString prefix = (BString) namespaceAnnotation.get(Constants.PREFIX);
                return QualifiedNameFactory.createQualifiedName(uri == null ? "" : uri.getValue(), localName,
                        prefix == null ? "" : prefix.getValue(), useSemanticEquality);
            }
        }
        return QualifiedNameFactory.createQualifiedName(Constants.NS_ANNOT_NOT_DEFINED, localName, "",
                useSemanticEquality);
    }

    public static void validateTypeNamespace(String prefix, String uri, RecordType recordType,
                                             boolean matchByUriOnly) {
        validateNamespace(getNamespace(recordType), prefix, uri, recordType, matchByUriOnly);
    }

    public static void validateTypeNamespaceForNextRecord(String prefix, String uri,
                                                          RecordType recordType, RecordType parentRecord,
                                                          String fieldName, boolean matchByUriOnly) {
        ArrayList<String> fieldNamespace = getFieldNamespaceForNextRecord(parentRecord, fieldName);
        if (!fieldNamespace.isEmpty()) {
            validateNamespace(fieldNamespace, prefix, uri, recordType, matchByUriOnly);
            return;
        }

        ArrayList<String> parentNamespace = getParentNamespaceForNextRecord(parentRecord);
        if (!parentNamespace.isEmpty()) {
            validateParentNamespaces(parentNamespace, prefix, uri, recordType);
        }
    }

    private static void validateParentNamespaces(ArrayList<String> parentNamespace,
                                                 String prefix, String uri, RecordType recordType) {
        int size = parentNamespace.size();
        if (size == 0 || size == 2) {
            return;
        }

        if (size == 1 && uri.equals(parentNamespace.get(0))) {
            return;
        }
        throw DiagnosticLog.error(DiagnosticErrorCode.NAMESPACE_MISMATCH, recordType.getName());
    }

    // The namespace holds the URI, preceded by the prefix if the annotation has one. With `matchByUriOnly`, the
    // prefix is treated as a local alias, so only the URI must match.
    private static void validateNamespace(ArrayList<String> namespace, String prefix, String uri,
                                          RecordType recordType, boolean matchByUriOnly) {
        int size = namespace.size();
        if (size == 0) {
            return;
        }
        if (uri.equals(namespace.get(size - 1))
                && (size == 1 || matchByUriOnly || prefix.equals(namespace.get(0)))) {
            return;
        }
        throw DiagnosticLog.error(DiagnosticErrorCode.NAMESPACE_MISMATCH, recordType.getName());
    }

    @SuppressWarnings("unchecked")
    private static ArrayList<String> getNamespace(RecordType recordType) {
        BMap<BString, Object> annotations = recordType.getAnnotations();
        ArrayList<String> namespace = new ArrayList<>();
        for (BString annotationsKey : annotations.getKeys()) {
            if (isNamespaceAnnotationKey(annotationsKey.getValue())) {
                BMap<BString, Object> namespaceAnnotation = (BMap<BString, Object>) annotations.get(annotationsKey);
                boolean isContainsPrefix = namespaceAnnotation.containsKey(Constants.PREFIX);
                if (isContainsPrefix) {
                    namespace.add(((BString) namespaceAnnotation.get(Constants.PREFIX)).getValue());
                }
                namespace.add(((BString) namespaceAnnotation.get(Constants.URI)).getValue());
                break;
            }
        }
        return namespace;
    }

    private static ArrayList<String> getNamespacesArray(BMap<BString, Object> namespaceAnnotation) {
        ArrayList<String> namespace = new ArrayList<>();
        if (namespaceAnnotation == null) {
            return namespace;
        }

        boolean isContainsPrefix = namespaceAnnotation.containsKey(Constants.PREFIX);
        if (isContainsPrefix) {
            namespace.add(((BString) namespaceAnnotation.get(Constants.PREFIX)).getValue());
        }
        namespace.add(((BString) namespaceAnnotation.get(Constants.URI)).getValue());
        return namespace;
    }

    private static ArrayList<String> getFieldNamespaceForNextRecord(RecordType parentRecord, String fieldName) {
        BMap<BString, Object> namespaceAnnotation = DataUtils
                .getRelevantFieldNamespaceForRecordField(parentRecord, fieldName);
        return getNamespacesArray(namespaceAnnotation);
    }

    private static ArrayList<String> getParentNamespaceForNextRecord(RecordType parentRecord) {
        BMap<BString, Object> namespaceAnnotation = DataUtils
                .getRelevantParentNamespaceForRecordField(parentRecord);
        return getNamespacesArray(namespaceAnnotation);
    }

    private static BMap<BString, Object> getRelevantFieldNamespaceForRecordField(RecordType recordType,
                                                                                 String fieldName) {
        BMap<BString, Object> annotations = recordType.getAnnotations();
        for (BString annotationKey : annotations.getKeys()) {
            String keyStr = annotationKey.getValue();
            if (keyStr.contains(Constants.FIELD)) {
                // Capture namespace and name from the field annotation.
                String annotationFieldName = keyStr.split(Constants.FIELD_REGEX)[1]
                        .replaceAll("\\\\", "");
                if (!annotationFieldName.equals(fieldName)) {
                    continue;
                }

                Map<BString, Object> fieldAnnotation = (Map<BString, Object>) annotations.get(annotationKey);
                for (BString key : fieldAnnotation.keySet()) {
                    if (isNamespaceAnnotationKey(key.getValue())) {
                        return (BMap<BString, Object>) fieldAnnotation.get(key);
                    }
                }

            }
        }

        return null;
    }

    private static BMap<BString, Object> getRelevantParentNamespaceForRecordField(RecordType recordType) {
        BMap<BString, Object> annotations = recordType.getAnnotations();
        for (BString annotationKey : annotations.getKeys()) {
            if (isNamespaceAnnotationKey(annotationKey.getValue())) {
                return (BMap<BString, Object>) annotations.get(annotationKey);
            }
        }

        return null;
    }

    @SuppressWarnings("unchecked")
    public static Map<QualifiedName, Field> getAllFieldsInRecordType(RecordType recordType,
                                                                     XmlAnalyzerData analyzerData) {
        BMap<BString, Object> annotations = recordType.getAnnotations();
        HashMap<String, QualifiedName> modifiedNames = new LinkedHashMap<>();
        for (BString annotationKey : annotations.getKeys()) {
            String keyStr = annotationKey.getValue();
            if (keyStr.contains(Constants.FIELD)) {
                // Capture namespace and name from the field annotation.
                String fieldName = keyStr.split(Constants.FIELD_REGEX)[1].replaceAll("\\\\", "");
                Map<BString, Object> fieldAnnotation = (Map<BString, Object>) annotations.get(annotationKey);
                QualifiedName fieldQName = DataUtils.getFieldNameFromRecord(fieldAnnotation, fieldName,
                        analyzerData.useSemanticEquality);
                fieldQName.setLocalPart(getModifiedName(fieldAnnotation, fieldName));
                modifiedNames.put(fieldName, fieldQName);
            }
        }

        Map<QualifiedName, Field> fieldMap = new HashMap<>();
        Map<String, List<QualifiedName>> fieldNames = new HashMap<>();
        Map<String, Field> recordFields = recordType.getFields();
        for (String key : recordFields.keySet()) {
            QualifiedNameMap<Field> attributeMap = analyzerData.attributeHierarchy.peek();
            QualifiedName modifiedQName =
                    modifiedNames.getOrDefault(key,
                            QualifiedNameFactory.createQualifiedName(Constants.NS_ANNOT_NOT_DEFINED, key, "",
                                    analyzerData.useSemanticEquality));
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
            if (isFieldAnnotatedWithAny(recordType, key)) {
                Field field = recordFields.get(key);
                addAnyAnnotatedFieldMappings(field, fieldMap, fieldNames, analyzerData.useSemanticEquality);
            }
        }
        return fieldMap;
    }

    private static void addAnyAnnotatedFieldMappings(Field field, Map<QualifiedName, Field> fieldMap,
                                                      Map<String, List<QualifiedName>> fieldNames,
                                                      boolean useSemanticEquality) {
        Type fieldType = TypeUtils.getReferredType(field.getFieldType());
        List<Type> typesToProcess = new ArrayList<>();

        if (fieldType.getTag() == TypeTags.UNION_TAG) {
            for (Type memberType : ((UnionType) fieldType).getMemberTypes()) {
                typesToProcess.add(TypeUtils.getReferredType(memberType));
            }
        } else {
            typesToProcess.add(fieldType);
        }

        for (Type type : typesToProcess) {
            if (type.getTag() == TypeTags.RECORD_TYPE_TAG) {
                RecordType memberRecordType = (RecordType) type;
                QualifiedName typeQName = getQualifiedNameFromRecordAnnotation(memberRecordType, useSemanticEquality);
                String typeName = typeQName.getLocalPart();

                // Only add if not already present (to avoid overwriting explicit field mappings)
                if (!fieldMap.containsKey(typeQName)) {
                    fieldMap.put(typeQName, field);
                    if (fieldNames.containsKey(typeName)) {
                        fieldNames.get(typeName).add(typeQName);
                    } else {
                        fieldNames.put(typeName, new ArrayList<>(List.of(typeQName)));
                    }
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    public static Map<QualifiedName, Field> getAllAttributesInRecordType(RecordType recordType,
                                                                         boolean useSemanticEquality) {
        BMap<BString, Object> annotations = recordType.getAnnotations();
        Map<QualifiedName, Field> attributes = new HashMap<>();
        for (BString annotationKey : annotations.getKeys()) {
            String keyStr = annotationKey.getValue();
            if (keyStr.contains(Constants.FIELD) && DataUtils.isAttributeField(annotationKey, annotations)) {
                String attributeName = keyStr.split(Constants.FIELD_REGEX)[1].replaceAll("\\\\", "");
                Map<BString, Object> fieldAnnotation = (Map<BString, Object>) annotations.get(annotationKey);
                QualifiedName fieldQName = getFieldNameFromRecord(fieldAnnotation, attributeName, useSemanticEquality);
                fieldQName.setAttributeState(ATTRIBUTE);
                fieldQName.setLocalPart(getModifiedName(fieldAnnotation, attributeName));
                attributes.put(fieldQName, recordType.getFields().get(attributeName));
            }
        }
        return attributes;
    }

    @SuppressWarnings("unchecked")
    public static QualifiedName getFieldNameFromRecord(Map<BString, Object> fieldAnnotation, String fieldName,
                                                       boolean useSemanticEquality) {
        for (BString key : fieldAnnotation.keySet()) {
            if (isNamespaceAnnotationKey(key.getValue())) {
                Map<BString, Object> namespaceAnnotation = ((Map<BString, Object>) fieldAnnotation.get(key));
                BString uri = (BString) namespaceAnnotation.get(Constants.URI);
                BString prefix = (BString) namespaceAnnotation.get(Constants.PREFIX);
                return QualifiedNameFactory.createQualifiedName(uri == null ? "" : uri.getValue(), fieldName,
                        prefix == null ? "" : prefix.getValue(), useSemanticEquality);
            }
        }
        return QualifiedNameFactory.createQualifiedName(Constants.NS_ANNOT_NOT_DEFINED, fieldName, "",
                useSemanticEquality);
    }

    @SuppressWarnings("unchecked")
    static String getModifiedName(Map<BString, Object> fieldAnnotation, String attributeName) {
        for (BString key : fieldAnnotation.keySet()) {
            if (isNameAnnotationKey(key.getValue())) {
                return ((Map<BString, Object>) fieldAnnotation.get(key)).get(Constants.VALUE).toString();
            }
        }
        return attributeName;
    }

    public static QualifiedName getElementName(QName qName, boolean useSemanticEquality) {
        return QualifiedNameFactory.createQualifiedName(qName.getNamespaceURI(), qName.getLocalPart(),
                qName.getPrefix(), ELEMENT, useSemanticEquality);
    }

    public static Object convertStringToExpType(BString value, Type expType) {
        Object result;
        Type refferedType = TypeUtils.getReferredType(expType);
        switch (refferedType.getTag()) {
            case TypeTags.ANYDATA_TAG, TypeTags.ANY_TAG, TypeTags.JSON_TAG ->
                    result = FromString.fromStringWithType(value, PredefinedTypes.TYPE_JSON);
            case TypeTags.ARRAY_TAG -> result = convertStringToExpType(value,
                    ((ArrayType) refferedType).getElementType());
            case TypeTags.UNION_TAG -> result = convertStringToUnionExpType(value, expType);
            case TypeTags.XML_TAG -> result = ValueUtils.convert(value, expType);
            default -> result = FromString.fromStringWithType(value, expType);
        }

        if (result instanceof BError) {
            throw (BError) result;
        }
        return result;
    }

    private static Object convertStringToUnionExpType(BString value, Type expType) {
        for (Type memberType : ((UnionType) expType).getMemberTypes()) {
            memberType = TypeUtils.getReferredType(memberType);
            try {
                return convertStringToExpType(value, memberType);
            } catch (Exception ex) {
                // ignore
            }
        }
        throw DiagnosticLog.error(DiagnosticErrorCode.CANNOT_CONVERT_TO_EXPECTED_TYPE,
                PredefinedTypes.TYPE_STRING.getName(), value, expType);
    }

    public static void validateRequiredFields(XmlAnalyzerData analyzerData, BMap<BString, Object> currentMapValue) {
        Map<QualifiedName, Field> fields = analyzerData.fieldHierarchy.peek().getMembers();
        for (QualifiedName key : fields.keySet()) {
            Field field = fields.get(key);
            String fieldName = field.getFieldName();
            Type fieldType = TypeUtils.getReferredType(field.getFieldType());
            if (fieldType.getTag() == TypeTags.ARRAY_TAG
                    && (((ArrayType) fieldType).getState() == ArrayType.ArrayState.OPEN
                    || currentMapValue.get(StringUtils.fromString(fieldName)) != null)) {
                continue;
            }

            if (SymbolFlags.isFlagOn(field.getFlags(), SymbolFlags.REQUIRED)) {
                throw DiagnosticLog.error(DiagnosticErrorCode.REQUIRED_FIELD_NOT_PRESENT, fieldName);
            }
        }

        Map<QualifiedName, Field> attributes = analyzerData.attributeHierarchy.peek().getMembers();
        for (QualifiedName key : attributes.keySet()) {
            Field field = attributes.get(key);
            if (!SymbolFlags.isFlagOn(field.getFlags(), SymbolFlags.OPTIONAL)) {
                throw DiagnosticLog.error(DiagnosticErrorCode.REQUIRED_ATTRIBUTE_NOT_PRESENT, field.getFieldName());
            }
        }
        validateFixedLengthArrays(analyzerData, currentMapValue);
    }

    // An array field with a default value already holds an array before its first element is read.
    public static boolean isFirstArrayElement(Object currentValue, String fieldName, XmlAnalyzerMetaData data) {
        return currentValue == null || !data.arrayIndexes.peek().containsKey(fieldName);
    }

    public static void validateFixedLengthArrays(XmlAnalyzerMetaData analyzerData,
                                                 BMap<BString, Object> mapValue) {
        if (analyzerData.arrayIndexes.isEmpty()) {
            return;
        }
        Map<String, Field> fields = TypeUtils.getReferredType(mapValue.getType()) instanceof RecordType recordType
                ? recordType.getFields() : Map.of();
        for (String fieldName : analyzerData.arrayIndexes.peek().keySet()) {
            Object value = mapValue.get(StringUtils.fromString(fieldName));
            if (value instanceof BArray bArray && hasUnfilledMember(bArray) && !isUnionField(fields.get(fieldName))) {
                throw DiagnosticLog.error(DiagnosticErrorCode.ARRAY_SIZE_MISMATCH);
            }
        }
    }

    // The member of a union field is chosen before the number of elements is known, so a too-short closed array
    // member keeps its () slots, as before, instead of failing a value that another member could hold.
    private static boolean isUnionField(Field field) {
        return field != null && TypeUtils.getReferredType(field.getFieldType()) instanceof UnionType unionType
                && unionType.getMemberTypes().stream()
                        .filter(member -> TypeUtils.getReferredType(member).getTag() != TypeTags.NULL_TAG).count() > 1;
    }

    // A closed array whose member type has no filler value keeps () in the slots no value was read into.
    private static boolean hasUnfilledMember(BArray bArray) {
        Type arrayType = TypeUtils.getReferredType(bArray.getType());
        if (arrayType.getTag() != TypeTags.ARRAY_TAG
                || ((ArrayType) arrayType).getState() != ArrayType.ArrayState.CLOSED
                || ((ArrayType) arrayType).getElementType().isNilable()) {
            return false;
        }
        for (int i = 0; i < bArray.getLength(); i++) {
            if (bArray.get(i) == null) {
                return true;
            }
        }
        return false;
    }

    public static boolean isArrayValueAssignable(Type type) {
        int typeTag = type.getTag();
        if (typeTag == TypeTags.UNION_TAG) {
            for (Type memberType : ((UnionType) type).getMemberTypes()) {
                memberType = TypeUtils.getReferredType(memberType);
                if (isArrayValueAssignable(memberType.getTag())) {
                    return true;
                }
            }
        }
        return isArrayValueAssignable(typeTag);
    }

    public static boolean isArrayValueAssignable(int typeTag) {
        return typeTag == TypeTags.ARRAY_TAG || typeTag == TypeTags.ANYDATA_TAG || typeTag == TypeTags.JSON_TAG;
    }

    public static boolean isStringValueAssignable(int typeTag) {
        return typeTag == TypeTags.STRING_TAG || typeTag == TypeTags.ANYDATA_TAG || typeTag == TypeTags.JSON_TAG;
    }

    public static boolean canHoldString(Type type) {
        if (type.getTag() == TypeTags.UNION_TAG) {
            return ((UnionType) type).getMemberTypes().stream()
                    .anyMatch(member -> canHoldString(TypeUtils.getReferredType(member)));
        }
        return isStringValueAssignable(type.getTag());
    }

    // A field of such a type gets its value only from the element's text, so an empty element leaves it unset.
    public static boolean isNonNilableScalar(Type type) {
        return switch (type.getTag()) {
            case TypeTags.FINITE_TYPE_TAG -> !((FiniteType) type).getValueSpace().contains(null);
            case TypeTags.UNION_TAG -> ((UnionType) type).getMemberTypes().stream()
                    .allMatch(member -> isNonNilableScalar(TypeUtils.getReferredType(member)));
            case TypeTags.ARRAY_TAG, TypeTags.TUPLE_TAG -> false;
            default -> !type.isNilable() && isSimpleType(type) && !TypeTags.isXMLTypeTag(type.getTag());
        };
    }

    public static BArray createArrayValue(Type type) {
        return switch (type.getTag()) {
            case TypeTags.ARRAY_TAG -> ValueCreator.createArrayValue((ArrayType) type);
            case TypeTags.JSON_TAG -> ValueCreator.createArrayValue(PredefinedTypes.TYPE_JSON_ARRAY);
            case TypeTags.ANYDATA_TAG -> ValueCreator.createArrayValue(PredefinedTypes.TYPE_ANYDATA_ARRAY);
            case TypeTags.TYPE_REFERENCED_TYPE_TAG -> createArrayValue(TypeUtils.getReferredType(type));
            default -> throw new IllegalStateException("Unexpected value: " + type.getTag());
        };
    }

    public static MapType getMapTypeFromConstraintType(Type constraintType) {
        return switch (constraintType.getTag()) {
            case TypeTags.MAP_TAG -> (MapType) constraintType;
            case TypeTags.INT_TAG, TypeTags.FLOAT_TAG, TypeTags.STRING_TAG, TypeTags.BOOLEAN_TAG, TypeTags.BYTE_TAG,
                 TypeTags.DECIMAL_TAG, TypeTags.JSON_TAG, TypeTags.RECORD_TYPE_TAG, TypeTags.OBJECT_TYPE_TAG,
                 TypeTags.XML_TAG, TypeTags.NULL_TAG -> TypeCreator.createMapType(constraintType);
            case TypeTags.ARRAY_TAG -> TypeCreator.createMapType(((ArrayType) constraintType).getElementType());
            case TypeTags.TYPE_REFERENCED_TYPE_TAG ->
                    getMapTypeFromConstraintType(TypeUtils.getReferredType(constraintType));
            default -> TypeCreator.createMapType(PredefinedTypes.TYPE_ANYDATA);
        };
    }

    public static void updateExpectedTypeStacks(RecordType recordType, XmlAnalyzerData analyzerData) {
        analyzerData.attributeHierarchy.push(new QualifiedNameMap<>(getAllAttributesInRecordType(recordType,
                analyzerData.useSemanticEquality)));
        analyzerData.fieldHierarchy.push(new QualifiedNameMap<>(getAllFieldsInRecordType(recordType, analyzerData)));
        analyzerData.visitedFieldHierarchy.push(new QualifiedNameMap<>(new HashMap<>()));
        analyzerData.restTypes.push(recordType.getRestFieldType());
        analyzerData.xsdModelGroupInfo.push(new HashMap<>());
        analyzerData.xmlElementInfo.push(new HashMap<>());
    }

    public static void popExpectedTypeStacks(XmlAnalyzerData analyzerData) {
        analyzerData.fieldHierarchy.pop();
        analyzerData.visitedFieldHierarchy.pop();
        analyzerData.restTypes.pop();
        analyzerData.attributeHierarchy.pop();
        analyzerData.arrayIndexes.pop();
        popXsdValidationStacks(analyzerData);
    }

    public static boolean isAnydataOrJson(int typeTag) {
        return typeTag == TypeTags.ANYDATA_TAG || typeTag == TypeTags.JSON_TAG;
    }

    public static boolean isSupportedType(Type type) {
        if (TypeTags.isIntegerTypeTag(type.getTag())) {
            return true;
        }
        switch (type.getTag()) {
            case TypeTags.NULL_TAG, TypeTags.INT_TAG, TypeTags.BYTE_TAG, TypeTags.FLOAT_TAG, TypeTags.DECIMAL_TAG,
                 TypeTags.BOOLEAN_TAG, TypeTags.STRING_TAG, TypeTags.RECORD_TYPE_TAG, TypeTags.MAP_TAG,
                    TypeTags.JSON_TAG, TypeTags.ANYDATA_TAG,  TypeTags.FINITE_TYPE_TAG,
                    TypeTags.XML_TAG, TypeTags.XML_ELEMENT_TAG, TypeTags.XML_TEXT_TAG -> {
                return true;
            }
            case TypeTags.ARRAY_TAG -> {
                return isSupportedType(((ArrayType) type).getElementType());
            }
            case TypeTags.UNION_TAG -> {
                return isSupportedUnionType((UnionType) type);
            }
            case TypeTags.TYPE_REFERENCED_TYPE_TAG -> {
                return isSupportedType(TypeUtils.getReferredType(type));
            }
        }
        return false;
    }

    private static boolean isSupportedUnionType(UnionType type) {
        for (Type memberType : type.getMemberTypes()) {
            if (isSupportedType(memberType)) {
                return true;
            }
        }
        return false;
    }

    public static void updateOptions(BMap<BString, Object> options, XmlAnalyzerData analyzerData) {
        analyzerData.attributePrefix = options.get(Constants.ATTRIBUTE_PREFIX).toString();
        analyzerData.textFieldName = options.get(Constants.TEXT_FIELD_NAME).toString();
        analyzerData.allowDataProjection = (boolean) options.get(Constants.ALLOW_DATA_PROJECTION);
        analyzerData.useSemanticEquality = (boolean) options.get(Constants.USE_SEMANTIC_EQUALITY);
    }

    public static void logArrayMismatchErrorIfProjectionNotAllowed(boolean allowDataProjection) {
        if (allowDataProjection) {
            return;
        }
        throw DiagnosticLog.error(DiagnosticErrorCode.ARRAY_SIZE_MISMATCH);
    }

    public static boolean isSameNamespace(QualifiedName q1, QualifiedName q2) {
        String ns1 = q1.getNamespaceURI();
        String ns2 = q2.getNamespaceURI();
        if (q1 instanceof QualifiedNameSemantic && q2 instanceof QualifiedNameSemantic) {
            return ns1.equals(ns2)
                    || ns1.equals(Constants.NS_ANNOT_NOT_DEFINED) || ns2.equals(Constants.NS_ANNOT_NOT_DEFINED);
        } else {
            return (ns1.equals(ns2) && q1.getPrefix().equals(q2.getPrefix()))
                    || ns1.equals(Constants.NS_ANNOT_NOT_DEFINED) || ns2.equals(Constants.NS_ANNOT_NOT_DEFINED);
        }
    }

    public static boolean isSameAttributeFlag(QualifiedName.AttributeState flag1, QualifiedName.AttributeState flag2) {
        return flag1 == NOT_DEFINED || flag2 == NOT_DEFINED || flag1.equals(flag2);
    }

    public static boolean isXMLArrayType(Type type) {
        if (type.getTag() != TypeTags.ARRAY_TAG) {
            return false;
        }

        ArrayType arrayType = (ArrayType) type;
        Type elementType = TypeUtils.getReferredType(arrayType.getElementType());
        return TypeTags.isXMLTypeTag(elementType.getTag());
    }

    // As before attribute values were checked, a value that does not convert leaves an optional field out and
    // keeps a default value.
    public static boolean keepsFieldForUnconvertedAttribute(Field field) {
        return !SymbolFlags.isFlagOn(field.getFlags(), SymbolFlags.REQUIRED);
    }

    public static BError getAttributeConversionError(Field field, String attributeName, String value) {
        return DiagnosticLog.error(DiagnosticErrorCode.ATTRIBUTE_CANNOT_CONVERT_INTO_TYPE, attributeName, value,
                field.getFieldType());
    }

    public static boolean isPastClosedArraySize(Type fieldType, String fieldName, XmlAnalyzerMetaData data) {
        if (fieldType.getTag() != TypeTags.ARRAY_TAG
                || ((ArrayType) fieldType).getState() != ArrayType.ArrayState.CLOSED) {
            return false;
        }
        Integer index = data.arrayIndexes.peek().get(fieldName);
        return index != null && index >= ((ArrayType) fieldType).getSize();
    }

    // xml:Text, a union of xml:Text and nil, or an array of either: types that hold only an element's text.
    public static boolean isXmlTextType(Type type) {
        Type referredType = TypeUtils.getReferredType(type);
        if (referredType.getTag() == TypeTags.ARRAY_TAG) {
            referredType = TypeUtils.getReferredType(((ArrayType) referredType).getElementType());
        }
        if (referredType.getTag() == TypeTags.UNION_TAG) {
            boolean hasText = false;
            for (Type memberType : ((UnionType) referredType).getMemberTypes()) {
                Type member = TypeUtils.getReferredType(memberType);
                if (member.getTag() == TypeTags.XML_TEXT_TAG) {
                    hasText = true;
                } else if (member.getTag() != TypeTags.NULL_TAG) {
                    return false;
                }
            }
            return hasText;
        }
        return referredType.getTag() == TypeTags.XML_TEXT_TAG;
    }

    // ValueCreator.createXmlText decodes entity references, so the decoded text is escaped again to keep it literal.
    public static BXml createXmlText(String text) {
        return ValueCreator.createXmlText(text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"));
    }

    public static Object getModifiedRecord(BMap<BString, Object> input, BString textFieldName, BTypedesc type,
                                           boolean isXmlValueMap) {
        try {
            return processRecordForXml(input, textFieldName, type, isXmlValueMap);
        } catch (BError e) {
            return DiagnosticLog.toXmlError(e);
        }
    }

    private static Object processRecordForXml(BMap<BString, Object> input, BString textFieldName, BTypedesc type,
                                              boolean isXmlValueMap) {
        Type describingType = type.getDescribingType();
        Type referredType = TypeUtils.getReferredType(describingType);
        String contentFieldName = textFieldName.getValue();

        if (describingType.getTag() == TypeTags.MAP_TAG) {
            Type constraintType = TypeUtils.getReferredType(((MapType) describingType).getConstrainedType());
            switch (constraintType.getTag()) {
                case TypeTags.ARRAY_TAG -> {
                    BMap<BString, Object> arrayValues =
                            processArrayValue(input, (ArrayType) constraintType, contentFieldName);
                    if (arrayValues.getType() != Constants.JSON_MAP_TYPE) {
                        return arrayValues;
                    }
                    // Passed on as it is, as toJson would drop the element names the member map types carry.
                    BArray jsonArray = ValueCreator.createArrayValue(PredefinedTypes.TYPE_JSON_ARRAY);
                    jsonArray.append(arrayValues);
                    jsonArray.append(null);
                    return jsonArray;
                }
                case TypeTags.MAP_TAG -> {
                    BMap<BString, Object> jsonMap =
                            ValueCreator.createMapValue(TypeCreator.createMapType(PredefinedTypes.TYPE_XML));
                    for (Map.Entry<BString, Object> entry : input.entrySet()) {
                        jsonMap.put(entry.getKey(), entry.getValue());
                    }
                    return jsonMap;
                }
                case TypeTags.UNION_TAG -> {
                    return DiagnosticLog.error(DiagnosticErrorCode.UNSUPPORTED_TYPE);
                }
            }
        }
        if (referredType instanceof RecordType &&
                describingType.getFlags() != Constants.DEFAULT_TYPE_FLAG) {
            BArray jsonArray = ValueCreator.createArrayValue(PredefinedTypes.TYPE_JSON_ARRAY);
            BMap<BString, Object> recordField = addFields(input, describingType, contentFieldName);
            BMap<BString, Object> processedRecord = processParentAnnotation(describingType, recordField);
            BString rootTagName = processedRecord.getKeys()[0];
            jsonArray.append(markIfAttributeOnly(input, (RecordType) referredType,
                    (BMap<BString, Object>) processedRecord.get(rootTagName)));
            jsonArray.append(rootTagName);
            return jsonArray;
        }
        Type impliedType = TypeUtils.getImpliedType(describingType);
        if (impliedType instanceof RecordType && !isXmlValueMap) {
            // An anonymous record has no name for the root element, so only its fields are processed. Values
            // the fields leave as they are, such as tables, are converted as before.
            BArray jsonArray = ValueCreator.createArrayValue(PredefinedTypes.TYPE_JSON_ARRAY);
            jsonArray.append(processAnonymousRecordFields(input, (RecordType) impliedType, contentFieldName,
                    (BMap<BString, Object>) convertToJson(addFields(input, impliedType, contentFieldName))));
            jsonArray.append(null);
            return jsonArray;
        }
        return input;
    }

    // Only the input tells whether a lone attribute_ key came from an @Attribute field or is a field named like one.
    private static BMap<BString, Object> markIfAttributeOnly(BMap<BString, Object> input, RecordType recordType,
                                                             BMap<BString, Object> fields) {
        if (fields.size() != 1) {
            return fields;
        }
        BString key = fields.getKeys()[0];
        if (!key.getValue().startsWith(ATTRIBUTE_PREFIX) || !hasAttributeField(recordType)
                || recordType.getFields().containsKey(key.getValue()) && input.get(key) != null) {
            return fields;
        }
        return asRootRecord(fields);
    }

    // Whether the root element is `root` is decided from the fields in the input, nil ones included, as before nil
    // fields were dropped.
    private static BMap<BString, Object> processAnonymousRecordFields(BMap<BString, Object> input,
                                                                      RecordType recordType, String contentFieldName,
                                                                      BMap<BString, Object> fields) {
        if (hasAttributeField(recordType) || input.size() > 1) {
            return asRootRecord(fields);
        }
        if (fields.isEmpty() && input.size() == 1 && input.values().iterator().next() == null) {
            addEmptyElement(input.getKeys()[0], contentFieldName, fields);
        }
        return fields;
    }

    // A lone nil field is still written as an empty element named after the field, as before nil fields were dropped.
    private static void addEmptyElement(BString key, String contentFieldName, BMap<BString, Object> fields) {
        if (!key.getValue().equals(contentFieldName)) {
            fields.put(key, null);
        }
    }

    private static BMap<BString, Object> asRootRecord(BMap<BString, Object> fields) {
        BMap<BString, Object> rootRecord = ValueCreator.createMapValue(ROOT_RECORD_TYPE);
        for (Map.Entry<BString, Object> entry : fields.entrySet()) {
            rootRecord.put(entry.getKey(), entry.getValue());
        }
        return rootRecord;
    }

    public static boolean isRootRecord(Object node) {
        return node instanceof BMap<?, ?> mapNode && mapNode.getType() == ROOT_RECORD_TYPE;
    }

    // JsonUtils.convertToJson copies maps as map<json>, which drops the element names of array members.
    @SuppressWarnings("unchecked")
    private static Object convertToJson(Object value) {
        if (value instanceof BMap<?, ?> mapValue && (mapValue.getType() == Constants.JSON_MAP_TYPE
                || getArrayMemberElementName(mapValue) != null)) {
            BMap<BString, Object> jsonMap = ValueCreator.createMapValue((MapType) mapValue.getType());
            for (Map.Entry<BString, Object> entry : ((BMap<BString, Object>) mapValue).entrySet()) {
                jsonMap.put(entry.getKey(), convertToJson(entry.getValue()));
            }
            return jsonMap;
        }
        if (value instanceof BArray arrayValue && arrayValue.getType() instanceof ArrayType arrayType
                && arrayType.getElementType() == Constants.JSON_ARRAY_TYPE) {
            Object[] members = new Object[arrayValue.size()];
            for (int i = 0; i < members.length; i++) {
                members[i] = convertToJson(arrayValue.get(i));
            }
            return ValueCreator.createArrayValue(members, arrayType);
        }
        return JsonUtils.convertToJson(value);
    }

    private static BMap<BString, Object> mergeOriginalAndCurrentAnnotations(
                                BMap<BString, Object> originalTypeAnnotations, BMap<BString, Object> typeAnnotations) {
        BMap<BString, Object> mergedAnnotations = ValueCreator.createMapValue();
        for (Map.Entry<BString, Object> entry : originalTypeAnnotations.entrySet()) {
            if (!mergedAnnotations.containsKey(entry.getKey())) {
                mergedAnnotations.put(entry.getKey(), entry.getValue());
            }
        }

        for (Map.Entry<BString, Object> entry : typeAnnotations.entrySet()) {
            if (!mergedAnnotations.containsKey(entry.getKey())) {
                mergedAnnotations.put(entry.getKey(), entry.getValue());
            }
        }  
        
        return mergedAnnotations; 
    }

    @SuppressWarnings("unchecked")
    private static BMap<BString, Object> processArrayValue(BMap<BString, Object> input, ArrayType arrayType,
                                                        String contentFieldName) {
        Type elementType = arrayType.getElementType();
        Type referedType = TypeUtils.getReferredType(elementType);
        switch (referedType.getTag()) {
            case TypeTags.RECORD_TYPE_TAG -> {
                BMap<BString, Object> jsonMap = ValueCreator.createMapValue(Constants.JSON_MAP_TYPE);
                for (Map.Entry<BString, Object> entry : input.entrySet()) {
                    List<Object> records = new ArrayList<>();
                    BArray arrayValue = (BArray) entry.getValue();
                    for (int i = 0; i < arrayValue.getLength(); i++) {
                        BMap<BString, Object> record = addFields(((BMap<BString, Object>) arrayValue.get(i)),
                                elementType, contentFieldName);
                        BMap<BString, Object> parentRecord = processParentAnnotation(referedType, record);
                        // Remove parent element
                        records.add(convertToJson(parentRecord.get(parentRecord.getKeys()[0])));
                    }
                    jsonMap.put(entry.getKey(),
                            ValueCreator.createArrayValue(records.toArray(), PredefinedTypes.TYPE_JSON_ARRAY));
                }
                return jsonMap;
            }
            case TypeTags.XML_TAG -> {
                ArrayType xmlArrayType = TypeCreator.createArrayType(PredefinedTypes.TYPE_XML);
                BMap<BString, Object> jsonMap =
                        ValueCreator.createMapValue(TypeCreator.createMapType(xmlArrayType));
                for (Map.Entry<BString, Object> entry : input.entrySet()) {
                    BArray arrayValue = (BArray) entry.getValue();
                    BArray xmlArrayValue = ValueCreator.createArrayValue(xmlArrayType);
                    for (int i = 0; i < arrayValue.getLength(); i++) {
                        xmlArrayValue.append(arrayValue.get(i));
                    }
                    jsonMap.put(entry.getKey(), xmlArrayValue);
                }
                return jsonMap;
            }
            default -> {
                return input;
            }
        }
    }

    private static BMap<BString, Object> addFields(BMap<BString, Object> input, Type type, String contentFieldName) {
        return addFields(input, type, contentFieldName, ValueCreator.createMapValue(Constants.JSON_MAP_TYPE));
    }

    private static BMap<BString, Object> addFields(BMap<BString, Object> input, Type type, String contentFieldName,
                                                   BMap<BString, Object> recordValue) {
        BMap<BString, Object> annotations = ValueCreator.createMapValue();
        BMap<BString, Object> mergedAnnotations;
        if (type instanceof AnnotatableType annotatableType) {
            annotations = annotatableType.getAnnotations();
        }

        RecordType recordType = (RecordType) TypeUtils.getReferredType(type);
        if (type instanceof ReferenceType) {
            mergedAnnotations = mergeOriginalAndCurrentAnnotations(annotations, recordType.getAnnotations());
        } else {
            mergedAnnotations = annotations;
        }

        Map<String, Field> fields = recordType.getFields();
        for (Map.Entry<BString, Object> entry: input.entrySet()) {
            String key = entry.getKey().getValue();
            Object value = entry.getValue();
            if (value == null) {
                continue;
            }
            if (fields.containsKey(key)) {
                processRecordField(fields.get(key).getFieldType(), mergedAnnotations, recordValue, entry, key, value,
                        contentFieldName);
            } else {
                checkAttributeNotWritten(recordValue, entry.getKey());
                recordValue.put(StringUtils.fromString(key), value);
            }
        }
        return recordValue;
    }

    static BString[] getOrderedRecordKeysIfXsdSequencePresent(BMap<BString, Object> input,
                                                              HashMap<String, Integer> xsdSequencePriorityOrder) {
        return getOrderedRecordKeysIfXsdSequencePresent(input, xsdSequencePriorityOrder, null);
    }

    static BString[] getOrderedRecordKeysIfXsdSequencePresent(BMap<BString, Object> input,
                                                              HashMap<String, Integer> xsdSequencePriorityOrder,
                                                              Type recordType) {
        HashMap<String, String> localPartKeys = getLocalPartKeys(input);
        if (xsdSequencePriorityOrder.isEmpty()) {
            return input.getKeys();
        }

        HashMap<String, Integer> anyFieldsWithOrder = new HashMap<>();
        if (recordType instanceof RecordType recType) {
            for (Map.Entry<String, Integer> entry : xsdSequencePriorityOrder.entrySet()) {
                String fieldName = entry.getKey();
                if (isFieldAnnotatedWithAny(recType, fieldName)) {
                    anyFieldsWithOrder.put(fieldName, entry.getValue());
                }
            }
        }

        if (!anyFieldsWithOrder.isEmpty() && recordType instanceof RecordType recType) {
            Set<String> regularFieldNames = recType.getFields().keySet();
            List<Map.Entry<String, Integer>> orderedEntries = new ArrayList<>();

            for (Map.Entry<String, Integer> entry : xsdSequencePriorityOrder.entrySet()) {
                String fieldName = entry.getKey();
                if (anyFieldsWithOrder.containsKey(fieldName)) {
                    if (localPartKeys.containsKey(fieldName)) {
                        orderedEntries.add(new AbstractMap.SimpleEntry<>(fieldName, entry.getValue()));
                    } else {
                        for (String inputKey : localPartKeys.keySet()) {
                            if (!regularFieldNames.contains(inputKey)
                                    && !inputKey.startsWith(ATTRIBUTE_PREFIX)) {
                                orderedEntries.add(new AbstractMap.SimpleEntry<>(inputKey, entry.getValue()));
                            }
                        }
                    }
                } else if (localPartKeys.containsKey(fieldName)) {
                    orderedEntries.add(new AbstractMap.SimpleEntry<>(fieldName, entry.getValue()));
                }
            }
            return orderedEntries.stream()
                    .sorted(Comparator.comparingInt(Map.Entry::getValue))
                    .map(entry -> StringUtils.fromString(localPartKeys.get(entry.getKey())))
                    .toArray(BString[]::new);
        }

        return xsdSequencePriorityOrder.entrySet().stream()
                .filter(entry -> localPartKeys.containsKey(entry.getKey()))
                .sorted(Comparator.comparingInt(Map.Entry::getValue))
                .map(entry -> StringUtils.fromString(localPartKeys.get(entry.getKey())))
                .toArray(BString[]::new);
    }

    private static HashMap<String, String> getLocalPartKeys(BMap<BString, Object> input) {
        HashMap<String, String> localPartKeys = new HashMap<>();
        for (Map.Entry<BString, Object> entry : input.entrySet()) {
            String k = entry.getKey().getValue();
            if (k.contains(ATTRIBUTE_PREFIX)) {
                continue;
            }
            int i = k.indexOf(Constants.COLON);
            if (i != -1) {
                localPartKeys.put(k.substring(i + 1), k);
            } else {
                localPartKeys.put(k, k);
            }
        }
        return localPartKeys;
    }

    private static void processRecordField(Type fieldType, BMap<BString, Object> annotations,
                                           BMap<BString, Object> recordValue, Map.Entry<BString, Object> entry,
                                           String key, Object value, String contentFieldName) {
        fieldType = getTypeFromUnionType(fieldType, value);
        switch (fieldType.getTag()) {
            case TypeTags.RECORD_TYPE_TAG -> processRecord(key, annotations, recordValue, value,
                    (RecordType) fieldType, contentFieldName);
            case TypeTags.ARRAY_TAG -> processArray(fieldType, annotations, recordValue, entry, contentFieldName);
            case TypeTags.TYPE_REFERENCED_TYPE_TAG -> {
                Type referredType = TypeUtils.getReferredType(fieldType);
                if (referredType.getTag() != TypeTags.RECORD_TYPE_TAG) {
                    processRecordField(referredType, annotations, recordValue, entry, key, value, contentFieldName);
                    return;
                }
                processTypeReferenceType(fieldType, annotations, recordValue, key, value, contentFieldName);
            }
            case TypeTags.ANYDATA_TAG, TypeTags.JSON_TAG, TypeTags.UNION_TAG, TypeTags.MAP_TAG -> {
                if (value instanceof BMap) {
                    BMap<BString, Object> mapValue = (BMap<BString, Object>) value;
                    Type valueType = TypeUtils.getReferredType(mapValue.getType());
                    if (valueType.getTag() == TypeTags.RECORD_TYPE_TAG) {
                        processRecord(key, annotations, recordValue, value, (RecordType) valueType,
                                contentFieldName);
                        return;
                    }
                }
                addPrimitiveValue(addFieldNamespaceAnnotation(key, key, annotations, recordValue),
                        annotations, recordValue, value, contentFieldName);
            }
            default -> addPrimitiveValue(addFieldNamespaceAnnotation(key, key, annotations, recordValue),
                    annotations, recordValue, value, contentFieldName);
        }
    }

    @SuppressWarnings("unchecked")
    private static void processTypeReferenceType(Type fieldType, BMap<BString, Object> annotations,
                                                 BMap<BString, Object> recordValue, String key, Object value,
                                                 String contentFieldName) {
        BMap<BString, Object> namespaceAnnotRecord = ValueCreator.createMapValue(Constants.JSON_MAP_TYPE);
        Type referredType = TypeUtils.getReferredType(fieldType);
        RecordType recType = (RecordType) referredType;
        BMap<BString, Object> mergedAnnotations =
                mergeOriginalAndCurrentAnnotations(annotations, (recType).getAnnotations());
        boolean doesNamespaceDefinedInField = false;
        String originalFieldName = key;
        if (!mergedAnnotations.isEmpty()) {
            String fieldName = key;
            key = getKeyNameFromAnnotation(mergedAnnotations, key);
            QName qName = addFieldNamespaceAnnotation(fieldName, key, mergedAnnotations, namespaceAnnotRecord);
            if (!qName.getNamespaceURI().isEmpty()) {
                doesNamespaceDefinedInField = true;
            }
            String localPart = qName.getLocalPart();
            key = qName.getPrefix().isBlank() ? localPart : qName.getPrefix() + ":" + localPart;
        }

        BMap<BString, Object> annotationRecord = ValueCreator.createMapValue(Constants.JSON_MAP_TYPE);

        if (!doesNamespaceDefinedInField) {
            BMap<BString, Object> subRecordAnnotations = recType.getAnnotations();
            if (!isFieldAnnotatedWithAnyFromAnnotations(annotations, originalFieldName)) {
                key = getElementName(subRecordAnnotations, key);
            } else {
                key = getElementName(subRecordAnnotations, recType.getName());
            }
            processSubRecordAnnotation(subRecordAnnotations, annotationRecord);
        }

        BMap<BString, Object> subRecordValue = addFields(((BMap<BString, Object>) value), referredType,
                contentFieldName);
        addNamespaceToSubRecord(key, namespaceAnnotRecord, subRecordValue);
        if (!annotationRecord.isEmpty()) {
            subRecordValue.put(annotationRecord.getKeys()[0], annotationRecord.get(annotationRecord.getKeys()[0]));
        }
        checkAttributeNotWritten(recordValue, StringUtils.fromString(key));
        recordValue.put(StringUtils.fromString(key), subRecordValue);
    }

    @SuppressWarnings("unchecked")
    private static void addNamespaceToSubRecord(String key, BMap<BString, Object> namespaceAnnotRecord,
                                                BMap<BString, Object> subRecord) {
        if (namespaceAnnotRecord.isEmpty()) {
            return;
        }

        Object value = namespaceAnnotRecord.get(StringUtils.fromString(key));
        if (value == null) {
            return;
        }

        for (Map.Entry<BString, Object> nsAnnotEntry : ((BMap<BString, Object>) value).entrySet()) {
            subRecord.put(nsAnnotEntry.getKey(), nsAnnotEntry.getValue());
        }
    }

    @SuppressWarnings("unchecked")
    private static QName addFieldNamespaceAnnotation(String fieldName, String key, BMap<BString, Object> annotations,
                                                     BMap<BString, Object> recordValue) {
        BString annotationKey = StringUtils.fromString(Constants.FIELD
                + (fieldName.replaceAll(Constants.RECORD_FIELD_NAME_ESCAPE_CHAR_REGEX, "\\\\$0")));
        boolean isAttributeField = isAttributeField(annotationKey, annotations);
        if (annotations.containsKey(annotationKey)) {
            BMap<BString, Object> annotationValue = (BMap<BString, Object>) annotations.get(annotationKey);
            for (BString fieldKey : annotationValue.getKeys()) {
                if (isNamespaceAnnotationKey(fieldKey.getValue())) {
                    return processFieldNamespaceAnnotation(annotationValue, key, fieldKey, recordValue,
                            isAttributeField);
                }
            }
        }
        return new QName("", key, "");
    }

    private static boolean hasAttributeField(RecordType recordType) {
        BMap<BString, Object> annotations = recordType.getAnnotations();
        for (String fieldName : recordType.getFields().keySet()) {
            if (isAttributeField(StringUtils.fromString(Constants.FIELD + fieldName.replaceAll(
                    Constants.RECORD_FIELD_NAME_ESCAPE_CHAR_REGEX, "\\\\$0")), annotations)) {
                return true;
            }
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    public static boolean isAttributeField(BString annotationKey, BMap<BString, Object> annotations) {
        if (!annotations.containsKey(annotationKey)) {
            return false;
        }

        BMap<BString, Object> annotationValue = (BMap<BString, Object>) annotations.get(annotationKey);
        for (BString fieldKey : annotationValue.getKeys()) {
            if (isAttributeAnnotationKey(fieldKey.getValue())) {
                return true;
            }
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    private static BMap<BString, Object> getFieldNamespaceAndNameAnnotations(String key,
                                                                             BMap<BString, Object> parentAnnotations) {
        BMap<BString, Object> nsFieldAnnotation = ValueCreator.createMapValue(Constants.JSON_MAP_TYPE);
        BString annotationKey =
                StringUtils.fromString((Constants.FIELD
                        + (key.replaceAll(Constants.RECORD_FIELD_NAME_ESCAPE_CHAR_REGEX, "\\\\$0"))));
        if (!parentAnnotations.containsKey(annotationKey)) {
            return nsFieldAnnotation;
        }

        BMap<BString, Object> annotationValue = (BMap<BString, Object>) parentAnnotations.get(annotationKey);
        for (BString fieldKey : annotationValue.getKeys()) {
            String keyName = fieldKey.getValue();
            if (isNamespaceAnnotationKey(keyName) || isNameAnnotationKey(keyName)) {
                nsFieldAnnotation.put(fieldKey, annotationValue.get(fieldKey));
            }
        }
        return nsFieldAnnotation;
    }

    @SuppressWarnings("unchecked")
    private static void processRecord(String key, BMap<BString, Object> parentAnnotations,
                                      BMap<BString, Object> record, Object value, RecordType childType,
                                      String contentFieldName) {
        BMap<BString, Object> parentRecordAnnotations = ValueCreator.createMapValue(Constants.JSON_MAP_TYPE);
        // A copy, as the annotations of the field would otherwise stay on the record type for later calls.
        BMap<BString, Object> annotation = ValueCreator.createMapValue();
        for (Map.Entry<BString, Object> entry : childType.getAnnotations().entrySet()) {
            annotation.put(entry.getKey(), entry.getValue());
        }
        if (!parentAnnotations.isEmpty()) {
            annotation.merge(getFieldNamespaceAndNameAnnotations(key, parentAnnotations), true);
            processSubRecordAnnotation(parentAnnotations, parentRecordAnnotations);
        }
        BMap<BString, Object> subRecord = addFields(((BMap<BString, Object>) value), childType, contentFieldName);
        if (!annotation.isEmpty()) {
            processSubRecordAnnotation(annotation, subRecord);
        }
        if (isFieldAnnotatedWithAnyFromAnnotations(parentAnnotations, key)) {
            key = getElementName(annotation, childType.getName());
        } else {
            key = getElementName(annotation, key);
        }
        checkAttributeNotWritten(record, StringUtils.fromString(key));
        record.put(StringUtils.fromString(key), subRecord);

        if (!parentRecordAnnotations.isEmpty()) {
            record.put(parentRecordAnnotations.getKeys()[0],
                    parentRecordAnnotations.get(parentRecordAnnotations.getKeys()[0]));
        }
    }

    @SuppressWarnings("unchecked")
    private static void addPrimitiveValue(QName qName, BMap<BString, Object> annotations,
                                          BMap<BString, Object> record, Object value, String contentFieldName) {
        BString localPart = StringUtils.fromString(qName.getLocalPart());
        BString key = qName.getPrefix().isBlank() ?
                localPart : StringUtils.fromString(qName.getPrefix() + ":" + localPart);
        BString annotationKey = StringUtils.fromString(Constants.FIELD
                + (localPart.getValue().replaceAll(Constants.RECORD_FIELD_NAME_ESCAPE_CHAR_REGEX, "\\\\$0")));
        BMap<BString, Object> currentValue;
        BString prevKey = key;
        // A namespaced field's element holds its namespace declarations before its value is added as the text. An
        // attribute has no such element.
        if (record.get(key) instanceof BMap && !isAttributeField(annotationKey, annotations)) {
            currentValue = (BMap<BString, Object>) record.get(key);
            prevKey = key;
            key = StringUtils.fromString(contentFieldName);
        } else {
            currentValue = record;
        }

        if (annotations.containsKey(annotationKey)) {
            BMap<BString, Object> annotationValue = (BMap<BString, Object>) annotations.get(annotationKey);
            String keyName = processFieldAnnotation(annotationValue, prevKey.getValue());
            String prevKeyValue = prevKey.getValue(); 
            BString formattedKeyName = StringUtils.fromString(keyName);
            BString formattedContentFieldName = StringUtils.fromString(contentFieldName); 
            if (key.getValue().equals(contentFieldName)) {
                currentValue.put(formattedContentFieldName, value);
                if (!keyName.equals(prevKeyValue)) {
                    checkAttributeNotWritten(record, formattedKeyName);
                    record.put(formattedKeyName, record.remove(prevKey));
                }
            } else {
                checkAttributeNotWritten(currentValue, formattedKeyName);
                currentValue.put(formattedKeyName, value);
            }
        } else {
            checkAttributeNotWritten(currentValue, key);
            currentValue.put(key, value);
        }
    }

    // Namespace declarations are not checked, as fields with the same namespace each declare it.
    private static boolean isNamespaceDeclaration(String attributeKey) {
        String name = attributeKey.substring(ATTRIBUTE_PREFIX.length());
        return name.equals("xmlns") || name.startsWith("xmlns:");
    }

    private static void checkAttributeNotWritten(BMap<BString, Object> record, BString key) {
        String name = key.getValue();
        if (name.startsWith(ATTRIBUTE_PREFIX) && !isNamespaceDeclaration(name) && record.containsKey(key)) {
            throw DiagnosticLog.createXmlError("more than one field gives the attribute '"
                    + name.substring(ATTRIBUTE_PREFIX.length()) + "'");
        }
    }

    @SuppressWarnings("unchecked")
    private static void processArray(Type childType, BMap<BString, Object> annotations,
                                     BMap<BString, Object> record, Map.Entry<BString, Object> entry,
                                     String contentFieldName) {
        Type elementType = ((ArrayType) childType).getElementType();
        Type referedType = TypeUtils.getReferredType(elementType);
        BMap<BString, Object>  annotationRecord = ValueCreator.createMapValue(Constants.JSON_MAP_TYPE);
        String fieldName = entry.getKey().getValue();
        String keyName = fieldName;
        if (!annotations.isEmpty()) {
            keyName = getKeyNameFromAnnotation(annotations, keyName);
            processSubRecordAnnotation(annotations, annotationRecord);
        }
        BMap<BString, Object> fieldNamespace = getFieldNamespaceAnnotation(annotations, fieldName);
        BMap<BString, Object> namespaceDeclaration = ValueCreator.createMapValue(Constants.JSON_MAP_TYPE);
        String namespacedName = fieldNamespace == null ? null
                : addNamespaceDeclaration(fieldNamespace, keyName, namespaceDeclaration);
        boolean isUnionArray = referedType.getTag() == TypeTags.UNION_TAG;
        boolean nameEachMember = isUnionArray || fieldNamespace != null;
        Map<String, MapType> memberTypes = new HashMap<>();
        BArray arrayValue = (BArray) entry.getValue();
        List<Object> members = new ArrayList<>();
        List<String> memberNames = new ArrayList<>();
        for (int i = 0; i < arrayValue.getLength(); i++) {
            Object member = arrayValue.get(i);
            Type memberType = referedType.getTag() == TypeTags.RECORD_TYPE_TAG ? elementType
                    : isUnionArray && member instanceof BMap<?, ?> mapMember ? mapMember.getType() : null;
            String memberName;
            BMap<BString, Object> memberValue;
            if (memberType != null && TypeUtils.getReferredType(memberType).getTag() == TypeTags.RECORD_TYPE_TAG) {
                RecordType memberRecordType = (RecordType) TypeUtils.getReferredType(memberType);
                memberName = namespacedName != null ? namespacedName
                        : getElementName(memberRecordType.getAnnotations(), keyName);
                memberValue = addFields((BMap<BString, Object>) member, memberType, contentFieldName,
                        createArrayMember(memberName, nameEachMember || isRenamed(memberName, keyName),
                                memberTypes));
                if (namespacedName == null) {
                    processParentAnnotation(memberRecordType, memberValue);
                }
            } else if (namespacedName != null && member instanceof BMap<?, ?> mapMember) {
                memberName = namespacedName;
                memberValue = createArrayMember(memberName, true, memberTypes);
                for (Map.Entry<?, ?> memberEntry : mapMember.entrySet()) {
                    memberValue.put((BString) memberEntry.getKey(), memberEntry.getValue());
                }
            } else if (namespacedName != null && member != null && !(member instanceof BArray)
                    && !(member instanceof BXml)) {
                memberName = namespacedName;
                memberValue = createArrayMember(memberName, true, memberTypes);
                memberValue.put(StringUtils.fromString(contentFieldName), member);
            } else {
                memberNames.add(member == null ? null : keyName);
                members.add(member);
                continue;
            }
            for (Map.Entry<BString, Object> declaration : namespaceDeclaration.entrySet()) {
                memberValue.put(declaration.getKey(), declaration.getValue());
            }
            memberNames.add(memberName);
            members.add(memberValue);
        }

        String firstName = memberNames.stream().filter(Objects::nonNull).findFirst().orElse(keyName);
        // A union array keeps the field name, so that its type can still be found, and each member carries its own.
        // A record type's @Name renames only the members, as the field name finds the field's type.
        boolean sameName = !isUnionArray && !isRenamed(firstName, keyName)
                && memberNames.stream().allMatch(name -> name == null || name.equals(firstName));
        BString arrayKey = StringUtils.fromString(sameName ? firstName : keyName);
        checkAttributeNotWritten(record, arrayKey);
        record.put(arrayKey, ValueCreator.createArrayValue(
                members.toArray(), TypeCreator.createArrayType(Constants.JSON_ARRAY_TYPE)));
        if (!annotationRecord.isEmpty()) {
            record.put(annotationRecord.getKeys()[0],
                    annotationRecord.get(annotationRecord.getKeys()[0]));
        }
    }

    @SuppressWarnings("unchecked")
    private static BMap<BString, Object> getFieldNamespaceAnnotation(BMap<BString, Object> annotations,
                                                                     String fieldName) {
        BString annotationKey = StringUtils.fromString(Constants.FIELD
                + (fieldName.replaceAll(Constants.RECORD_FIELD_NAME_ESCAPE_CHAR_REGEX, "\\\\$0")));
        if (!(annotations.get(annotationKey) instanceof BMap<?, ?> fieldAnnotation)) {
            return null;
        }
        BMap<BString, Object> namespaceAnnotation = null;
        for (Object annotationName : fieldAnnotation.getKeys()) {
            String name = annotationName.toString();
            if (name.endsWith(Constants.SEQUENCE) || name.endsWith(Constants.CHOICE)
                    || isAttributeAnnotationKey(name) || isAnyAnnotationKey(name)) {
                // These fields have no element of their own, or name their members after the member record types.
                return null;
            }
            if (isNamespaceAnnotationKey(name)) {
                namespaceAnnotation = (BMap<BString, Object>) fieldAnnotation.get(annotationName);
            }
        }
        return namespaceAnnotation;
    }

    private static String addNamespaceDeclaration(BMap<BString, Object> namespaceAnnotation, String name,
                                                  BMap<BString, Object> element) {
        return addAttributeToRecord((BString) namespaceAnnotation.get(Constants.PREFIX),
                (BString) namespaceAnnotation.get(Constants.URI), name, element);
    }

    private static boolean isRenamed(String elementName, String fieldName) {
        return !elementName.substring(elementName.indexOf(Constants.COLON) + 1)
                .equals(fieldName.substring(fieldName.indexOf(Constants.COLON) + 1));
    }

    private static BMap<BString, Object> createArrayMember(String elementName, boolean isNamed,
                                                           Map<String, MapType> memberTypes) {
        if (!isNamed) {
            return ValueCreator.createMapValue(Constants.JSON_MAP_TYPE);
        }
        return ValueCreator.createMapValue(memberTypes.computeIfAbsent(elementName,
                name -> TypeCreator.createMapType(name, PredefinedTypes.TYPE_JSON, ARRAY_MEMBER_MODULE)));
    }

    static String getArrayMemberElementName(Object member) {
        return member instanceof BMap<?, ?> mapMember && mapMember.getType() instanceof MapType mapType
                && mapType.getPackage() == ARRAY_MEMBER_MODULE ? mapType.getName() : null;
    }

    @SuppressWarnings("unchecked")
    private static String getKeyNameFromAnnotation(BMap<BString, Object> annotations, String keyName) {
        BString annotationKey = StringUtils.fromString(Constants.FIELD
                + (keyName.replaceAll(Constants.RECORD_FIELD_NAME_ESCAPE_CHAR_REGEX, "\\\\$0")));
        if (annotations.containsKey(annotationKey)) {
            BMap<BString, Object> annotationValue = (BMap<BString, Object>) annotations.get(annotationKey);
            return processFieldAnnotation(annotationValue, keyName);
        }
        return keyName;
    }

    public static Type getTypeFromUnionType(Type childType, Object value) {
        if (childType instanceof UnionType bUnionType) {
            String valueClassName = value.getClass().getName().toUpperCase(Locale.ROOT);
            for (Type memberType : bUnionType.getMemberTypes()) {
                String memberName = memberType.getName().toUpperCase(Locale.ROOT);
                if (valueClassName.contains(memberName)) {
                    if (memberType.getTag() == TypeTags.ARRAY_TAG &&
                            TypeUtils.getType(value).getTag() != TypeTags.ARRAY_TAG) {
                        continue;
                    }
                    if (memberType.getTag() == TypeTags.XML_TAG &&
                            (TypeUtils.getType(value).getTag() == TypeTags.MAP_TAG
                                    || TypeUtils.getType(value).getTag() == TypeTags.RECORD_TYPE_TAG)) {
                        continue;
                    }
                    childType = TypeUtils.getReferredType(memberType);
                }
            }
        }
        return childType;
    }

    private static BMap<BString, Object> processParentAnnotation(Type type, BMap<BString, Object> record) {
        BMap<BString, Object> annotations = ValueCreator.createMapValue();
        BMap<BString, Object> mergedAnnotations;
        if (type instanceof AnnotatableType annotatableType) {
            annotations = annotatableType.getAnnotations();
        }
        Type referedType = TypeUtils.getReferredType(type);
        if (type instanceof ReferenceType) {
            mergedAnnotations =
                    mergeOriginalAndCurrentAnnotations(annotations, ((RecordType) referedType).getAnnotations());
        } else {
            mergedAnnotations = annotations;
        }

        BMap<BString, Object> parentRecord = ValueCreator.createMapValue(Constants.JSON_MAP_TYPE);
        BMap<BString, Object> namespaces = ValueCreator.createMapValue(Constants.JSON_MAP_TYPE);
        BString rootName = processAnnotation(mergedAnnotations, type.getName(), namespaces);
        if (!namespaces.isEmpty()) {
            for (Map.Entry<BString, Object> namespace : namespaces.entrySet()) {
                record.put(namespace.getKey(), namespace.getValue());
            }
        }
        parentRecord.put(rootName, record);
        return parentRecord;
    }

    @SuppressWarnings("unchecked")
    private static String processFieldAnnotation(BMap<BString, Object> annotation, String key) {
        for (BString value : annotation.getKeys()) {
            String stringValue = value.getValue();
            if (isNameAnnotationKey(stringValue)) {
                BMap<BString, Object> names = (BMap<BString, Object>) annotation.get(value);
                String name = names.get(StringUtils.fromString(VALUE)).toString();
                if (key.contains(Constants.COLON)) {
                    key = key.substring(0, key.indexOf(Constants.COLON) + 1) + name;
                } else if (key.contains(ATTRIBUTE_PREFIX)) {
                    key = key.substring(0, key.indexOf(Constants.UNDERSCORE) + 1) + name;
                } else {
                    key = name;
                }
            }
            if (isAttributeAnnotationKey(stringValue)) {
                key = ATTRIBUTE_PREFIX.concat(key);
            }
        }
        return key;
    }

    private static BString processAnnotation(BMap<BString, Object> annotation, String key,
                                             BMap<BString, Object> namespaces) {
        boolean hasNamespaceAnnotation = false;
        for (BString value : annotation.getKeys()) {
            if (!value.getValue().contains(Constants.FIELD)) {
                String stringValue = value.getValue();
                if (isNameAnnotationKey(stringValue)) {
                    key = processNameAnnotation(annotation, key, value, hasNamespaceAnnotation);
                }
                if (isNamespaceAnnotationKey(stringValue)) {
                    hasNamespaceAnnotation = true;
                    key = processNamespaceAnnotation(annotation, key, value, namespaces);
                }
            }
        }
        return StringUtils.fromString(key);
    }

    private static void processSubRecordAnnotation(BMap<BString, Object> annotation, BMap<BString, Object> subRecord) {
        BString[] keys = annotation.getKeys();
        for (BString value : keys) {
            if (isNamespaceAnnotationKey(value.getValue())) {
                processNamespaceAnnotation(annotation, "", value, subRecord);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static String getElementName(BMap<BString, Object> annotation, String key) {
        BString[] keys = annotation.getKeys();
        boolean hasNamespaceAnnotation = false;
        for (BString value : keys) {
            if (isNamespaceAnnotationKey(value.getValue())) {
                hasNamespaceAnnotation = true;
                BMap<BString, Object> namespaceAnnotation = (BMap<BString, Object>) annotation.get(value);
                BString prefix = (BString) namespaceAnnotation.get(Constants.PREFIX);
                if (prefix != null) {
                    key = prefix.getValue().concat(Constants.COLON).concat(key);
                }
            }
        }

        for (BString value : keys) {
            if (isNameAnnotationKey(value.getValue())) {
                key = processNameAnnotation(annotation, key, value, hasNamespaceAnnotation);
            }
        }
        return key;
    }

    @SuppressWarnings("unchecked")
    private static String processNameAnnotation(BMap<BString, Object> annotation, String key, BString value,
                                                boolean hasNamespaceAnnotation) {
        String nameValue = ((BMap<BString, Object>) annotation.get(value)).
                get(StringUtils.fromString(VALUE)).toString();
        if (hasNamespaceAnnotation) {
            return key.substring(0, key.indexOf(Constants.COLON) + 1) + nameValue;
        } else {
            return nameValue;
        }
    }

    @SuppressWarnings("unchecked")
    private static String processNamespaceAnnotation(BMap<BString, Object> annotation, String key, BString value,
                                                     BMap<BString, Object> subRecord) {
        BMap<BString, Object> namespaceAnnotation = (BMap<BString, Object>) annotation.get(value);
        BString uri = (BString) namespaceAnnotation.get(Constants.URI);
        BString prefix = (BString) namespaceAnnotation.get(Constants.PREFIX);
        if (prefix == null) {
            subRecord.put(StringUtils.fromString(ATTRIBUTE_PREFIX + "xmlns"), uri);
        } else {
            subRecord.put(StringUtils.fromString(ATTRIBUTE_PREFIX + "xmlns:" + prefix), uri);
            key = prefix.getValue().concat(Constants.COLON).concat(key);
        }
        return key;
    }

    @SuppressWarnings("unchecked")
    private static QName processFieldNamespaceAnnotation(BMap<BString, Object> annotation, String key, BString value,
                                                         BMap<BString, Object> subRecord, boolean isAttributeField) {
        BMap<BString, Object> namespaceAnnotation = (BMap<BString, Object>) annotation.get(value);
        BString uri = (BString) namespaceAnnotation.get(Constants.URI);
        BString prefix = (BString) namespaceAnnotation.get(Constants.PREFIX);
        QName qName = new QName(uri == null ? "" : uri.getValue(), key, prefix == null ? "" : prefix.getValue());
        if (isAttributeField) {
            addAttributeToRecord(prefix, uri, key, subRecord);
        } else {
            BMap<BString, Object> nextMapValue = ValueCreator.createMapValue(Constants.JSON_MAP_TYPE);
            key = addAttributeToRecord(prefix, uri, key, nextMapValue);
            checkAttributeNotWritten(subRecord, StringUtils.fromString(key));
            subRecord.put(StringUtils.fromString(key), nextMapValue);
        }
        return qName;
    }

    private static String addAttributeToRecord(BString prefix, BString uri, String key,
                                               BMap<BString, Object> subRecord) {
        if (prefix == null) {
            subRecord.put(StringUtils.fromString(ATTRIBUTE_PREFIX + "xmlns"), uri);
            return key;
        }
        subRecord.put(StringUtils.fromString(ATTRIBUTE_PREFIX + "xmlns:" + prefix), uri);
        return prefix.getValue().concat(Constants.COLON).concat(key);
    }

    public static boolean isRegExpType(Type type) {
        Module module = type.getPackage();
        if (module == null) {
            return false;
        }

        String moduleName = module.getName();
        String typeName = type.getName();
        if (typeName == null || moduleName == null) {
            return false;
        }
        if (moduleName.equals(Constants.REGEXP_MODULE_NAME) && typeName.equals(Constants.REGEXP_TYPE_NAME)) {
            return true;
        }

        if (type.getTag() == TypeTags.TYPE_REFERENCED_TYPE_TAG) {
            return isRegExpType(((ReferenceType) type).getReferredType());
        }
        return false;
    }

    private static boolean isNamespaceAnnotationKey(String key) {
        return key.startsWith(Constants.MODULE_NAME) && key.endsWith(Constants.NAMESPACE);
    }

    public static boolean isNameAnnotationKey(String key) {
        return key.startsWith(Constants.MODULE_NAME) && key.endsWith(Constants.NAME);
    }

    private static boolean isAttributeAnnotationKey(String key) {
        return key.startsWith(Constants.MODULE_NAME) && key.endsWith(Constants.ATTRIBUTE);
    }

    public static boolean isAnyAnnotationKey(String key) {
        return key.startsWith(Constants.MODULE_NAME) && key.endsWith(ANY);
    }

    public static boolean isFieldAnnotatedWithAny(Type type, String fieldName) {
        BString annotationKey = StringUtils.fromString(Constants.FIELD
                + (fieldName.replaceAll(Constants.RECORD_FIELD_NAME_ESCAPE_CHAR_REGEX, "\\\\$0")));

        Type referredType = TypeUtils.getReferredType(type);
        if (referredType.getTag() != TypeTags.RECORD_TYPE_TAG) {
            return false;
        }
        BMap<BString, Object> annotations = ((RecordType) referredType).getAnnotations();
        if (type.getTag() == TypeTags.TYPE_REFERENCED_TYPE_TAG
                || type.getTag() == TypeTags.ANNOTATION_TAG) {
            annotations = mergeOriginalAndCurrentAnnotations(((AnnotatableType) type).getAnnotations(), annotations);
        }
        if (!annotations.containsKey(annotationKey)) {
            return false;
        }
        BMap<BString, Object> fieldAnnotation = (BMap<BString, Object>) annotations.get(annotationKey);
        for (BString annotKey : fieldAnnotation.getKeys()) {
            if (isAnyAnnotationKey(annotKey.getValue())) {
                return true;
            }
        }
        return false;
    }

    private static boolean isFieldAnnotatedWithAnyFromAnnotations(BMap<BString, Object> annotations, String fieldName) {
        BString annotationKey = StringUtils.fromString(Constants.FIELD
                + (fieldName.replaceAll(Constants.RECORD_FIELD_NAME_ESCAPE_CHAR_REGEX, "\\\\$0")));

        if (!annotations.containsKey(annotationKey)) {
            return false;
        }

        BMap<BString, Object> fieldAnnotation = (BMap<BString, Object>) annotations.get(annotationKey);
        for (BString annotKey : fieldAnnotation.getKeys()) {
            if (isAnyAnnotationKey(annotKey.getValue())) {
                return true;
            }
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    public static QualifiedName getQualifiedNameFromRecordAnnotation(RecordType recordType,
                                                                      boolean useSemanticEquality) {
        BMap<BString, Object> annotations = recordType.getAnnotations();
        String localName = recordType.getName();
        String uri = Constants.NS_ANNOT_NOT_DEFINED;
        String prefix = "";

        for (BString annotationsKey : annotations.getKeys()) {
            if (isNameAnnotationKey(annotationsKey.getValue())) {
                localName = ((BMap<BString, Object>) annotations.get(annotationsKey))
                        .get(Constants.VALUE).toString();
            }
            if (isNamespaceAnnotationKey(annotationsKey.getValue())) {
                Map<BString, Object> namespaceAnnotation =
                        ((Map<BString, Object>) annotations.get(annotationsKey));
                BString uriValue = (BString) namespaceAnnotation.get(Constants.URI);
                BString prefixValue = (BString) namespaceAnnotation.get(Constants.PREFIX);
                uri = uriValue == null ? "" : uriValue.getValue();
                prefix = prefixValue == null ? "" : prefixValue.getValue();
            }
        }
        return QualifiedNameFactory.createQualifiedName(uri, localName, prefix, useSemanticEquality);
    }

    public static Object validateConstraints(Object convertedValue, BTypedesc typed, boolean requireValidation) {
        if (!requireValidation) {
            return convertedValue;
        }

        Object result = Constraints.validate(convertedValue, typed);
        if (result instanceof BError bError) {
            return DiagnosticLog.createXmlError(getPrintableErrorMsg(bError));
        }
        return convertedValue;
    }

    static String getPrintableErrorMsg(BError err) {
        String errorMsg = err.getMessage() != null ? err.getMessage() : "";
        Object details = err.getDetails();
        if (details != null && !details.toString().equals("{}")) {
            errorMsg += ", " + details;
        }
        return errorMsg;
    }

    public static boolean isEqualQualifiedName(QualifiedName firstQName, QualifiedName secondQName) {
        if (firstQName == null || secondQName == null) {
            return false;
        }

        if (firstQName.equals(secondQName)) {
            return true;
        }

        return firstQName.getLocalPart().equals(secondQName.getLocalPart())
                && (firstQName.getNamespaceURI().equals(Constants.NS_ANNOT_NOT_DEFINED)
                || secondQName.getNamespaceURI().equals(Constants.NS_ANNOT_NOT_DEFINED));
    }

    // True when every value of the type is a single simple value, so an element with attributes or children cannot
    // be one. Unlike isSimpleType, a union or array qualifies only if all its member types do.
    public static boolean isSimpleValueType(Type type) {
        return isSimpleValueType(type, Collections.newSetFromMap(new IdentityHashMap<>()));
    }

    private static boolean isSimpleValueType(Type type, Set<Type> visitedTypes) {
        Type referredType = TypeUtils.getReferredType(type);
        if (!visitedTypes.add(referredType)) {
            return true;
        }
        return switch (referredType.getTag()) {
            case TypeTags.UNION_TAG -> ((UnionType) referredType).getMemberTypes().stream()
                    .allMatch(memberType -> isSimpleValueType(memberType, visitedTypes));
            case TypeTags.ARRAY_TAG -> isSimpleValueType(((ArrayType) referredType).getElementType(), visitedTypes);
            default -> {
                int tag = referredType.getTag();
                yield tag == TypeTags.NULL_TAG || tag == TypeTags.BOOLEAN_TAG || tag == TypeTags.FLOAT_TAG
                        || tag == TypeTags.DECIMAL_TAG || tag == TypeTags.FINITE_TYPE_TAG
                        || TypeTags.isIntegerTypeTag(tag) || TypeTags.isStringTypeTag(tag);
            }
        };
    }

    public static boolean isDeclaredField(BMap<BString, Object> node, BString key) {
        return TypeUtils.getReferredType(node.getType()) instanceof RecordType recordType
                && recordType.getFields().containsKey(key.getValue());
    }

    public static boolean isSimpleType(Type type) {
        return switch (type.getTag()) {
            case TypeTags.JSON_TAG, TypeTags.ANYDATA_TAG, TypeTags.MAP_TAG, TypeTags.OBJECT_TYPE_TAG,
                 TypeTags.RECORD_TYPE_TAG, TypeTags.XML_TAG -> false;
            case TypeTags.ARRAY_TAG -> isSimpleType(((ArrayType) type).getElementType());
            case TypeTags.TYPE_REFERENCED_TYPE_TAG -> isSimpleType(((ReferenceType) type).getReferredType());
            default -> true;
        };
    }

    public static String generateStringFromXmlReader(Reader reader) throws IOException {
        StringBuilder builder = new StringBuilder();
        char[] buffer = new char[1024];
        int numCharsRead;
        while ((numCharsRead = reader.read(buffer)) != -1) {
            builder.append(buffer, 0, numCharsRead);
        }
        return builder.toString();
    }

    public static boolean isSupportedTypeForAttributes(Type fieldType) {
        if (TypeTags.isIntegerTypeTag(fieldType.getTag())) {
            return true;
        }

        if (TypeTags.isStringTypeTag(fieldType.getTag())) {
            return true;
        }

        if (TypeTags.isXMLTypeTag(fieldType.getTag())) {
            return false;
        }

        return switch (fieldType.getTag()) {
            case TypeTags.FLOAT_TAG, TypeTags.BOOLEAN_TAG, TypeTags.NULL_TAG,
                    TypeTags.DECIMAL_TAG, TypeTags.BYTE_TAG, TypeTags.UNION_TAG, TypeTags.ANYDATA_TAG,
                    TypeTags.ANY_TAG, TypeTags.JSON_TAG -> true;
            default -> false;
        };
    }

    // A closed array whose only other member is nil, such as T[N]?, which the streaming parser reads as the array.
    public static ArrayType getNilableClosedArrayMember(Type fieldType) {
        if (!(TypeUtils.getReferredType(fieldType) instanceof UnionType unionType)) {
            return null;
        }
        ArrayType arrayMember = null;
        for (Type memberType : unionType.getMemberTypes()) {
            Type member = TypeUtils.getReferredType(memberType);
            if (member.getTag() == TypeTags.NULL_TAG) {
                continue;
            }
            if (arrayMember != null || !(member instanceof ArrayType arrayType)
                    || arrayType.getState() != ArrayType.ArrayState.CLOSED
                    || TypeUtils.getReferredType(arrayType.getElementType()).getTag() == TypeTags.UNION_TAG) {
                return null;
            }
            arrayMember = arrayType;
        }
        return arrayMember;
    }

    // Choosing between an array member and another member needs every element of the field, which only the tree
    // gives. A plain T[]? or T[N]? stays on the streaming parser.
    private static boolean needsAllElementsToChooseMember(Type fieldType) {
        Type referredType = TypeUtils.getReferredType(fieldType);
        if (referredType.getTag() != TypeTags.UNION_TAG) {
            return false;
        }
        UnionType unionType = (UnionType) referredType;
        boolean hasArrayMember = false;
        int nonNilMembers = 0;
        for (Type memberType : unionType.getMemberTypes()) {
            Type member = TypeUtils.getReferredType(memberType);
            if (member.getTag() == TypeTags.NULL_TAG) {
                continue;
            }
            if (member.getTag() == TypeTags.TUPLE_TAG || member.getTag() == TypeTags.ARRAY_TAG
                    && ((ArrayType) member).getState() == ArrayType.ArrayState.CLOSED
                    && getNilableClosedArrayMember(referredType) == null) {
                return true;
            }
            hasArrayMember |= member.getTag() == TypeTags.ARRAY_TAG;
            nonNilMembers++;
        }
        return hasArrayMember && nonNilMembers > 1;
    }

    public static boolean requiresXmlTree(Type expType) {
        return requiresXmlTree(expType, Collections.newSetFromMap(new IdentityHashMap<>()))
                || hasAnyFieldAndXml(expType);
    }

    // Only the tree conversion maps elements to @Any fields. A type with xml in it took that route before xml
    // fields could be streamed, so such a type still takes it if it has an @Any field anywhere.
    private static boolean hasAnyFieldAndXml(Type expType) {
        boolean[] found = new boolean[2];
        findAnyFieldAndXml(expType, Collections.newSetFromMap(new IdentityHashMap<>()), found);
        return found[0] && found[1];
    }

    private static void findAnyFieldAndXml(Type type, Set<Type> visitedTypes, boolean[] found) {
        if (type == null || found[0] && found[1]) {
            return;
        }
        Type referredType = TypeUtils.getReferredType(type);
        if (isXmlTreeType(referredType)) {
            found[1] = true;
            return;
        }
        if (!visitedTypes.add(referredType)) {
            return;
        }
        switch (referredType.getTag()) {
            case TypeTags.RECORD_TYPE_TAG -> {
                RecordType recordType = (RecordType) referredType;
                for (Field field : recordType.getFields().values()) {
                    found[0] |= isFieldAnnotatedWithAny(type, field.getFieldName());
                    findAnyFieldAndXml(field.getFieldType(), visitedTypes, found);
                }
                findAnyFieldAndXml(recordType.getRestFieldType(), visitedTypes, found);
            }
            case TypeTags.ARRAY_TAG -> findAnyFieldAndXml(((ArrayType) referredType).getElementType(), visitedTypes,
                    found);
            case TypeTags.MAP_TAG -> findAnyFieldAndXml(((MapType) referredType).getConstrainedType(), visitedTypes,
                    found);
            case TypeTags.UNION_TAG -> ((UnionType) referredType).getMemberTypes()
                    .forEach(memberType -> findAnyFieldAndXml(memberType, visitedTypes, found));
            case TypeTags.TUPLE_TAG -> {
                ((TupleType) referredType).getTupleTypes()
                        .forEach(memberType -> findAnyFieldAndXml(memberType, visitedTypes, found));
                findAnyFieldAndXml(((TupleType) referredType).getRestType(), visitedTypes, found);
            }
            default -> {
            }
        }
    }

    private static boolean isXmlTreeType(Type type) {
        return switch (type.getTag()) {
            case TypeTags.XML_TAG, TypeTags.XML_ELEMENT_TAG, TypeTags.XML_COMMENT_TAG, TypeTags.XML_PI_TAG -> true;
            default -> false;
        };
    }

    // A field of such a type takes the whole element as its value.
    public static boolean isXmlElementValueType(Type type) {
        return isXmlElementValueType(type, true, Collections.newSetFromMap(new IdentityHashMap<>()));
    }

    // An array member is allowed only at the top, since an element is added directly to the array of the field.
    private static boolean isXmlElementValueType(Type type, boolean allowArray, Set<Type> visitedTypes) {
        type = TypeUtils.getReferredType(type);
        if (isXmlTreeType(type)) {
            return true;
        }
        // Only the types on the current path are tracked, so a type reached again through another member counts.
        if (!visitedTypes.add(type)) {
            return false;
        }
        boolean result = switch (type.getTag()) {
            case TypeTags.ARRAY_TAG -> allowArray
                    && isXmlElementValueType(((ArrayType) type).getElementType(), false, visitedTypes);
            case TypeTags.UNION_TAG -> {
                boolean hasXmlMember = false;
                for (Type memberType : ((UnionType) type).getMemberTypes()) {
                    if (TypeUtils.getReferredType(memberType).getTag() == TypeTags.NULL_TAG) {
                        continue;
                    }
                    if (!isXmlElementValueType(memberType, allowArray, visitedTypes)) {
                        yield false;
                    }
                    hasXmlMember = true;
                }
                yield hasXmlMember;
            }
            default -> false;
        };
        visitedTypes.remove(type);
        return result;
    }

    private static boolean containsXmlTreeType(Type type) {
        return containsXmlTreeType(type, Collections.newSetFromMap(new IdentityHashMap<>()));
    }

    private static boolean containsXmlTreeType(Type type, Set<Type> visitedTypes) {
        if (type == null) {
            return false;
        }
        type = TypeUtils.getReferredType(type);
        if (isXmlTreeType(type)) {
            return true;
        }
        if (!visitedTypes.add(type)) {
            return false;
        }
        return switch (type.getTag()) {
            case TypeTags.ARRAY_TAG -> containsXmlTreeType(((ArrayType) type).getElementType(), visitedTypes);
            case TypeTags.UNION_TAG -> ((UnionType) type).getMemberTypes().stream()
                    .anyMatch(memberType -> containsXmlTreeType(memberType, visitedTypes));
            case TypeTags.TUPLE_TAG -> ((TupleType) type).getTupleTypes().stream()
                    .anyMatch(memberType -> containsXmlTreeType(memberType, visitedTypes))
                    || containsXmlTreeType(((TupleType) type).getRestType(), visitedTypes);
            default -> false;
        };
    }

    // The streaming parser builds xml values only for fields whose types are wholly xml (see isXmlElementValueType).
    // xml mixed with other types, or as a rest or map member type, needs the element tree.
    private static boolean requiresXmlTree(Type expType, Set<Type> visitedTypes) {
        if (expType == null) {
            return false;
        }
        expType = TypeUtils.getReferredType(expType);
        if (!visitedTypes.add(expType)) {
            return false;
        }
        if (expType.getTag() == TypeTags.UNION_TAG && !isXmlElementValueType(expType)) {
            for (Type memberType : ((UnionType) expType).getMemberTypes()) {
                if (!isSimpleType(memberType)) {
                    return true;
                }
            }
        }

        if (expType.getTag() == TypeTags.ARRAY_TAG) {
            Type memberType = TypeUtils.getReferredType(((ArrayType) expType).getElementType());
            return requiresXmlTree(memberType, visitedTypes);
        }

        if (expType.getTag() == TypeTags.MAP_TAG) {
            Type memberType = TypeUtils.getReferredType(((MapType) expType).getConstrainedType());
            return containsXmlTreeType(memberType) || requiresXmlTree(memberType, visitedTypes);
        }

        if (expType.getTag() == TypeTags.TUPLE_TAG) {
            TupleType tupleType = (TupleType) expType;
            for (Type type : tupleType.getTupleTypes()) {
                if (requiresXmlTree(type, visitedTypes)) {
                    return true;
                }
            }
            return requiresXmlTree(tupleType.getRestType(), visitedTypes);
        }

        if (expType.getTag() == TypeTags.RECORD_TYPE_TAG) {
            RecordType recordType = (RecordType) expType;
            for (Field field : recordType.getFields().values()) {
                Type fieldType = field.getFieldType();
                if (needsAllElementsToChooseMember(fieldType)
                        || (containsXmlTreeType(fieldType) && !isXmlElementValueType(fieldType))
                        || requiresXmlTree(fieldType, visitedTypes)) {
                    return true;
                }
            }
            Type restType = recordType.getRestFieldType();
            return restType != null && (containsXmlTreeType(restType) || requiresXmlTree(restType, visitedTypes));
        }
        return false;
    }


    public static Collection<String> getXmlElementNames(RecordType fieldType) {
        HashSet<String> elementNames = new HashSet<>(fieldType.getFields().keySet());
        BMap<BString, Object> annotations = fieldType.getAnnotations();
        for (BString annotationKey : annotations.getKeys()) {
            String key = annotationKey.getValue();
            if (key.contains(Constants.FIELD)) {
                String fieldName = key.split(Constants.FIELD_REGEX)[1].replaceAll("\\\\", "");
                Map<BString, Object> fieldAnnotation = (Map<BString, Object>) annotations.get(annotationKey);
                for (BString fieldAnnotationKey : fieldAnnotation.keySet()) {
                    updateFieldSetWithName(fieldAnnotation, elementNames, fieldAnnotationKey, fieldName);
                }
            }
        }
        return elementNames;
    }

    private static void updateFieldSetWithName(Map<BString, Object> fieldAnnotation, Set<String> elementNames,
                                               BString fieldAnnotationKey, String fieldName) {
        String fieldAnnotationKeyStr = fieldAnnotationKey.getValue();
        if (fieldAnnotationKeyStr.startsWith(Constants.MODULE_NAME)) {
            if (fieldAnnotationKeyStr.endsWith(Constants.NAME)) {
                BMap<BString, Object> fieldAnnotationValue =
                        (BMap<BString, Object>) fieldAnnotation.get(fieldAnnotationKey);
                String xmlElementName = StringUtils.getStringValue(fieldAnnotationValue
                        .getStringValue(Constants.VALUE));
                elementNames.remove(fieldName);
                elementNames.add(xmlElementName);
            }
        }
    }

    public static HashMap<String, String> getXmlElementNameMap(RecordType fieldType) {
        HashMap<String, String> elementMap = new HashMap<>();
        BMap<BString, Object> annotations = fieldType.getAnnotations();
        for (BString annotationKey : annotations.getKeys()) {
            String key = annotationKey.getValue();
            if (key.contains(Constants.FIELD)) {
                String fieldName = key.split(Constants.FIELD_REGEX)[1].replaceAll("\\\\", "");
                Map<BString, Object> fieldAnnotation = (Map<BString, Object>) annotations.get(annotationKey);
                for (BString fieldAnnotationKey : fieldAnnotation.keySet()) {
                    getXmlElementNameFromFieldAnnotation(fieldAnnotation, fieldAnnotationKey, fieldName, elementMap);
                }
            }
        }
        return elementMap;
    }

    private static void getXmlElementNameFromFieldAnnotation(Map<BString, Object> fieldAnnotation,
                                               BString fieldAnnotationKey, String fieldName,
                                               HashMap<String, String> xmlElementNameMap) {
        String fieldAnnotationKeyStr = fieldAnnotationKey.getValue();
        if (fieldAnnotationKeyStr.startsWith(Constants.MODULE_NAME)) {
            if (fieldAnnotationKeyStr.endsWith(Constants.NAME)) {
                BMap<BString, Object> fieldAnnotationValue =
                        (BMap<BString, Object>) fieldAnnotation.get(fieldAnnotationKey);
                String xmlElementName = StringUtils.getStringValue(fieldAnnotationValue
                        .getStringValue(Constants.VALUE));
                xmlElementNameMap.remove(fieldName);
                xmlElementNameMap.put(xmlElementName, fieldName);
            }
        }
    }

    public static void popMappingTypeStacks(XmlAnalyzerMetaData xmlParserData) {
        xmlParserData.fieldHierarchy.pop();
        xmlParserData.visitedFieldHierarchy.pop();
        xmlParserData.restTypes.pop();
    }

    public static HashMap<String, Integer> getXsdSequencePriorityOrder(RecordType fieldType) {
        return getXsdSequencePriorityOrder(fieldType, false);
    }

    public static HashMap<String, Integer> getXsdSequencePriorityOrder(Type type, boolean isSequenceElements) {
        if (type.getTag() != TypeTags.RECORD_TYPE_TAG) {
            return new HashMap<>();
        }

        RecordType fieldType = (RecordType) type;
        HashMap<String, Integer> elementPriorityOrder = new HashMap<>();
        if (!isSequenceElements) {
            return elementPriorityOrder;
        }
        BMap<BString, Object> annotations = fieldType.getAnnotations();
        for (BString annotationKey : annotations.getKeys()) {
            String key = annotationKey.getValue();
            if (!key.contains(Constants.FIELD)) {
                continue;
            }

            String fieldName = key.split(Constants.FIELD_REGEX)[1].replaceAll("\\\\", "");
            Map<BString, Object> fieldAnnotation = (Map<BString, Object>) annotations.get(annotationKey);
            for (BString fieldAnnotationKey : fieldAnnotation.keySet()) {
                String fieldAnnotationKeyStr = fieldAnnotationKey.getValue();
                if (!fieldAnnotationKeyStr.startsWith(Constants.MODULE_NAME)) {
                    continue;
                }
                if (fieldAnnotationKeyStr.endsWith(Constants.ORDER)) {
                    BMap<BString, Object> fieldAnnotationValue =
                            (BMap<BString, Object>) fieldAnnotation.get(fieldAnnotationKey);
                    elementPriorityOrder.put(fieldName,
                            fieldAnnotationValue.getIntValue(Constants.VALUE).intValue());
                }
            }
        }
        return elementPriorityOrder;
    }

    public static HashMap<String, ModelGroupInfo> getFieldNamesWithModelGroupAnnotations(RecordType fieldType,
                           HashMap<FieldAnnotationValue, String> elementNamesMap) {
        HashMap<String, ModelGroupInfo> fieldNamesWithModelGroupAnnotations = new HashMap<>();
        BMap<BString, Object> annotations = fieldType.getAnnotations();
        for (BString annotationKey : annotations.getKeys()) {
            String key = annotationKey.getValue();
            if (!key.contains(Constants.FIELD)) {
                continue;
            }

            String fieldName = key.split(Constants.FIELD_REGEX)[1].replaceAll("\\\\", "");
            if (elementNamesMap.containsKey(fieldName)) {
                fieldName = elementNamesMap.get(fieldName);
            }

            Map<BString, Object> fieldAnnotation = (Map<BString, Object>) annotations.get(annotationKey);
            for (BString fieldAnnotationKey : fieldAnnotation.keySet()) {
                String fieldAnnotationKeyStr = fieldAnnotationKey.getValue();
                if (!fieldAnnotationKeyStr.startsWith(Constants.MODULE_NAME)) {
                    continue;
                }
                if (fieldAnnotationKeyStr.endsWith(Constants.SEQUENCE)) {
                    SequenceInfo sequenceInfo = new SequenceInfo(fieldName,
                            (BMap<BString, Object>) fieldAnnotation.get(fieldAnnotationKey),
                            fieldType, null);
                    fieldNamesWithModelGroupAnnotations.put(fieldName, sequenceInfo);
                }

                if (fieldAnnotationKeyStr.endsWith(Constants.CHOICE)) {
                    ChoiceInfo choiceInfo = new ChoiceInfo(fieldName,
                            (BMap<BString, Object>) fieldAnnotation.get(fieldAnnotationKey),
                            fieldType, null, false);
                    fieldNamesWithModelGroupAnnotations.put(fieldName, choiceInfo);
                }
            }
        }
        return fieldNamesWithModelGroupAnnotations;
    }

    public static HashMap<String, ElementInfo> getFieldNamesWithElementGroupAnnotations(RecordType fieldType) {
        HashMap<String, ElementInfo> fieldNamesWithElementInfoAnnotations = new HashMap<>();
        BMap<BString, Object> annotations = fieldType.getAnnotations();
        for (BString annotationKey : annotations.getKeys()) {
            String key = annotationKey.getValue();
            if (!key.contains(Constants.FIELD)) {
                continue;
            }

            String fieldName = key.split(Constants.FIELD_REGEX)[1].replaceAll("\\\\", "");
            Map<BString, Object> fieldAnnotation = (Map<BString, Object>) annotations.get(annotationKey);
            for (BString fieldAnnotationKey : fieldAnnotation.keySet()) {
                String fieldAnnotationKeyStr = fieldAnnotationKey.getValue();
                if (!fieldAnnotationKeyStr.startsWith(Constants.MODULE_NAME)) {
                    continue;
                }

                if (fieldAnnotationKeyStr.endsWith(Constants.ELEMENT)) {
                    ElementInfo elementInfo = new ElementInfo(null, fieldName,
                            (BMap<BString, Object>) fieldAnnotation.get(fieldAnnotationKey));
                    fieldNamesWithElementInfoAnnotations.put(fieldName, elementInfo);
                }
            }
        }
        return fieldNamesWithElementInfoAnnotations;
    }


    public static ArrayList<String> getFieldNamesWithSequenceAnnotations(RecordType fieldType) {
        ArrayList<String> fieldNamesWithModelGroupAnnotations = new ArrayList<>();
        BMap<BString, Object> annotations = fieldType.getAnnotations();
        for (BString annotationKey : annotations.getKeys()) {
            String key = annotationKey.getValue();
            if (!key.contains(Constants.FIELD)) {
                continue;
            }

            String fieldName = key.split(Constants.FIELD_REGEX)[1].replaceAll("\\\\", "");
            Map<BString, Object> fieldAnnotation = (Map<BString, Object>) annotations.get(annotationKey);
            for (BString fieldAnnotationKey : fieldAnnotation.keySet()) {
                String fieldAnnotationKeyStr = fieldAnnotationKey.getValue();
                if (!fieldAnnotationKeyStr.startsWith(Constants.MODULE_NAME)) {
                    continue;
                }

                if (fieldAnnotationKeyStr.endsWith(Constants.SEQUENCE)) {
                    fieldNamesWithModelGroupAnnotations.add(fieldName);
                }
            }
        }
        return fieldNamesWithModelGroupAnnotations;
    }

    public static HashMap<FieldAnnotationValue, String> getElementNameMap(Type type) {
        HashMap<FieldAnnotationValue, String> names = new HashMap<>();
        if (type instanceof RecordType recordType) {
            BMap<BString, Object> annotations = recordType.getAnnotations();
            for (BString annotationKey : annotations.getKeys()) {
                String key = annotationKey.getValue();
                if (!key.contains(Constants.FIELD)) {
                    continue;
                }
                String fieldName = key.split(Constants.FIELD_REGEX)[1].replaceAll("\\\\", "");
                Map<BString, Object> fieldAnnotation = (Map<BString, Object>) annotations.get(annotationKey);
                String xmlElementName = null;
                String xmlElementNamespaceUri = null;
                for (BString fieldAnnotationKey : fieldAnnotation.keySet()) {
                    String fieldAnnotationKeyStr = fieldAnnotationKey.getValue();
                    if (!fieldAnnotationKeyStr.startsWith(Constants.MODULE_NAME)) {
                        continue;
                    }

                    if (fieldAnnotationKeyStr.endsWith(Constants.NAME)) {
                        BMap<BString, Object> fieldAnnotationValue =
                                (BMap<BString, Object>) fieldAnnotation.get(fieldAnnotationKey);
                        xmlElementName = StringUtils.getStringValue(fieldAnnotationValue
                                .getStringValue(Constants.VALUE));
                    }

                    if (fieldAnnotationKeyStr.endsWith(Constants.NAMESPACE)) {
                        BMap<BString, Object> fieldAnnotationValue =
                                (BMap<BString, Object>) fieldAnnotation.get(fieldAnnotationKey);
                        xmlElementNamespaceUri = StringUtils.getStringValue(fieldAnnotationValue
                                .getStringValue(Constants.URI));
                    }
                }
                names.put(new FieldAnnotationValue(xmlElementName, xmlElementNamespaceUri), fieldName);
            }
            return names;
        }
        return names;
    }

    /**
     * Holds data required for the processing.
     *
     * @since 1.1.0
     */
    public static class XmlAnalyzerMetaData {
        public Stack<QualifiedNameMap<Field>> attributeHierarchy = new Stack<>();
        public Stack<HashMap<String, Integer>> arrayIndexes = new Stack<>();
        public Stack<HashMap<String, ElementInfo>> xmlElementInfo = new Stack<>();
        public Stack<HashMap<String, ModelGroupInfo>> xsdModelGroupInfo = new Stack<>();
        public Stack<ModelGroupInfo> modelGroupStack = new Stack<>();

        public Stack<Object> nodesStack = new Stack<>();
        public Stack<QualifiedNameMap<Field>> fieldHierarchy = new Stack<>();
        public Stack<QualifiedNameMap<Field>> visitedFieldHierarchy = new Stack<>();
        public Stack<Type> restTypes = new Stack<>();
        public RecordType rootRecord;
        public Field currentField;
        public boolean allowDataProjection;
        public boolean useSemanticEquality;
        public String attributePrefix;
        public String textFieldName;
        public BMap<BString, Object> currentNode;
        public final Stack<RecordType> recordTypeStack = new Stack<>();
    }

    /**
     * Holds data required for the traversing.
     *
     * @since 0.1.0
     */
    public static class XmlAnalyzerData extends XmlAnalyzerMetaData {
        public boolean matchNamespaceByUriOnly;
        public boolean namespacePrefixMismatched;
        // Union fields of each record value being built, shared by every snapshot of a traversal.
        public final Map<BMap<BString, Object>, Map<String, UnionFieldState>> unionFields;
        // Settles the union fields of a record value once all of its elements are read, such as when a model
        // group closes.
        public final BiConsumer<BMap<BString, Object>, XmlAnalyzerData> unionFieldsCompleter;

        public XmlAnalyzerData(BiConsumer<BMap<BString, Object>, XmlAnalyzerData> unionFieldsCompleter) {
            this(new IdentityHashMap<>(), unionFieldsCompleter);
        }

        private XmlAnalyzerData(Map<BMap<BString, Object>, Map<String, UnionFieldState>> unionFields,
                                BiConsumer<BMap<BString, Object>, XmlAnalyzerData> unionFieldsCompleter) {
            this.unionFields = unionFields;
            this.unionFieldsCompleter = unionFieldsCompleter;
        }

        @SuppressWarnings("unchecked")
        public static XmlAnalyzerData copy(XmlAnalyzerData analyzerData) {
            XmlAnalyzerData data = new XmlAnalyzerData(analyzerData.unionFields, analyzerData.unionFieldsCompleter);
            data.currentNode = analyzerData.currentNode;
            data.nodesStack = (Stack<Object>) analyzerData.nodesStack.clone();
            data.fieldHierarchy = cloneWithCopiedFrames(analyzerData.fieldHierarchy, XmlAnalyzerData::copyFieldMap);
            data.visitedFieldHierarchy =
                    cloneWithCopiedFrames(analyzerData.visitedFieldHierarchy, XmlAnalyzerData::copyFieldMap);
            data.attributeHierarchy =
                    cloneWithCopiedFrames(analyzerData.attributeHierarchy, XmlAnalyzerData::copyFieldMap);
            data.restTypes = (Stack<Type>) analyzerData.restTypes.clone();
            data.arrayIndexes = cloneWithCopiedFrames(analyzerData.arrayIndexes, HashMap::new);
            data.rootRecord = analyzerData.rootRecord;
            data.currentField = analyzerData.currentField;
            data.attributePrefix = analyzerData.attributePrefix;
            data.textFieldName = analyzerData.textFieldName;
            data.allowDataProjection = analyzerData.allowDataProjection;
            data.useSemanticEquality = analyzerData.useSemanticEquality;
            data.matchNamespaceByUriOnly = analyzerData.matchNamespaceByUriOnly;
            data.xmlElementInfo = (Stack<HashMap<String, ElementInfo>>) analyzerData.xmlElementInfo.clone();
            data.xsdModelGroupInfo = (Stack<HashMap<String, ModelGroupInfo>>) analyzerData.xsdModelGroupInfo.clone();
            data.modelGroupStack = (Stack<ModelGroupInfo>) analyzerData.modelGroupStack.clone();
            data.recordTypeStack.addAll(analyzerData.recordTypeStack);

            return data;
        }

        // A failed attempt can close a record and write to the frame below it, so every frame is copied.
        private static <T> Stack<T> cloneWithCopiedFrames(Stack<T> stack, UnaryOperator<T> copier) {
            Stack<T> clone = new Stack<>();
            for (T frame : stack) {
                clone.push(copier.apply(frame));
            }
            return clone;
        }

        private static QualifiedNameMap<Field> copyFieldMap(QualifiedNameMap<Field> fieldMap) {
            return new QualifiedNameMap<>(new LinkedHashMap<>(fieldMap.getMembers()));
        }

        // Restores a fresh copy of the snapshot, so that a later failed attempt cannot change the snapshot itself.
        public void resetFrom(XmlAnalyzerData snapshot) {
            XmlAnalyzerData analyzerData = copy(snapshot);
            this.recordTypeStack.clear();
            this.recordTypeStack.addAll(analyzerData.recordTypeStack);
            this.currentNode = analyzerData.currentNode;
            this.nodesStack = analyzerData.nodesStack;
            this.fieldHierarchy = analyzerData.fieldHierarchy;
            this.visitedFieldHierarchy = analyzerData.visitedFieldHierarchy;
            this.attributeHierarchy = analyzerData.attributeHierarchy;
            this.restTypes = analyzerData.restTypes;
            this.arrayIndexes = analyzerData.arrayIndexes;
            this.rootRecord = analyzerData.rootRecord;
            this.currentField = analyzerData.currentField;
            this.attributePrefix = analyzerData.attributePrefix;
            this.textFieldName = analyzerData.textFieldName;
            this.allowDataProjection = analyzerData.allowDataProjection;
            this.useSemanticEquality = analyzerData.useSemanticEquality;
            this.matchNamespaceByUriOnly = analyzerData.matchNamespaceByUriOnly;
            this.xmlElementInfo = analyzerData.xmlElementInfo;
            this.xsdModelGroupInfo = analyzerData.xsdModelGroupInfo;
            this.modelGroupStack = analyzerData.modelGroupStack;
        }
    }

    /**
     * The elements read so far for a union-typed field and the member chosen for them.
     */
    public static class UnionFieldState {
        public final List<BXmlItem> elements = new ArrayList<>();
        public List<Type> members;
        public Object conversion;
        public int memberIndex = -1;
        public boolean projected = false;
        public boolean chosenForText = false;
    }

    /**
     * Holds data required for the parsing.
     *
     * @since 0.1.1
     */
    public static class XmlParserData extends XmlAnalyzerMetaData {
        public final Stack<QualifiedName> restFieldsPoints = new Stack<>();
        public final Stack<QualifiedNameMap<Boolean>> parents = new Stack<>();
        public final Stack<Integer> parentDepths = new Stack<>();
        public QualifiedNameMap<Boolean> siblings = new QualifiedNameMap<>(new LinkedHashMap<>());
        public final Map<BArray, Integer> closedRestArrayLengths = new IdentityHashMap<>();
    }

    record FieldAnnotationValue(String elementName, String namespaceUri) {
    }
}
