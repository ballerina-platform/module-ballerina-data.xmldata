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

package io.ballerina.lib.data.xmldata;

import io.ballerina.lib.data.xmldata.utils.DataUtils;
import io.ballerina.lib.data.xmldata.utils.DiagnosticErrorCode;
import io.ballerina.lib.data.xmldata.utils.DiagnosticLog;
import io.ballerina.runtime.api.creators.TypeCreator;
import io.ballerina.runtime.api.creators.ValueCreator;
import io.ballerina.runtime.api.types.FiniteType;
import io.ballerina.runtime.api.types.PredefinedTypes;
import io.ballerina.runtime.api.types.ReferenceType;
import io.ballerina.runtime.api.types.Type;
import io.ballerina.runtime.api.types.TypeTags;
import io.ballerina.runtime.api.types.UnionType;
import io.ballerina.runtime.api.utils.StringUtils;
import io.ballerina.runtime.api.utils.TypeUtils;
import io.ballerina.runtime.api.values.BDecimal;
import io.ballerina.runtime.api.values.BError;
import io.ballerina.runtime.api.values.BString;
import io.ballerina.runtime.api.values.BTypedesc;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static io.ballerina.runtime.api.constants.RuntimeConstants.BBYTE_MAX_VALUE;
import static io.ballerina.runtime.api.constants.RuntimeConstants.BBYTE_MIN_VALUE;

/**
 * Native implementation of data:fromStringWithType(string).
 *
 * @since 0.1.0
 */
public class FromString {

    private static final List<Integer> TYPE_PRIORITY_ORDER = List.of(
            TypeTags.INT_TAG,
            TypeTags.FLOAT_TAG,
            TypeTags.DECIMAL_TAG,
            TypeTags.NULL_TAG,
            TypeTags.BOOLEAN_TAG,
            TypeTags.JSON_TAG,
            TypeTags.STRING_TAG
    );

    private static final List<Type> BASIC_JSON_MEMBER_TYPES = List.of(
            PredefinedTypes.TYPE_NULL,
            PredefinedTypes.TYPE_BOOLEAN,
            PredefinedTypes.TYPE_INT,
            PredefinedTypes.TYPE_FLOAT,
            PredefinedTypes.TYPE_DECIMAL,
            PredefinedTypes.TYPE_STRING
    );
    private static final UnionType JSON_TYPE_WITH_BASIC_TYPES = TypeCreator.createUnionType(BASIC_JSON_MEMBER_TYPES);

    public static Object fromStringWithType(BString string, BTypedesc typed) {
        Type expType = typed.getDescribingType();

        try {
            return fromStringWithType(string, expType);
        } catch (NumberFormatException e) {
            return returnError(string.getValue(), expType.toString());
        }
    }

    public static Object fromStringWithType(BString string, Type expType) {
        String value = string.getValue();
        int tag = expType.getTag();

        try {
            if (TypeTags.isStringTypeTag(tag)) {
                return string;
            }

            switch (tag) {
                case TypeTags.INT_TAG:
                    return stringToInt(value);
                case TypeTags.BYTE_TAG:
                    return stringToByte(value);
                case TypeTags.SIGNED8_INT_TAG, TypeTags.SIGNED16_INT_TAG, TypeTags.SIGNED32_INT_TAG,
                     TypeTags.UNSIGNED8_INT_TAG, TypeTags.UNSIGNED16_INT_TAG, TypeTags.UNSIGNED32_INT_TAG:
                    return stringToIntSubtype(value, tag);
                case TypeTags.FLOAT_TAG:
                    return stringToFloat(value);
                case TypeTags.DECIMAL_TAG:
                    return stringToDecimal(value);
                case TypeTags.BOOLEAN_TAG:
                    return stringToBoolean(value);
                case TypeTags.NULL_TAG:
                    return stringToNull(value);
                case TypeTags.UNION_TAG:
                    return stringToUnion(string, (UnionType) expType);
                case TypeTags.JSON_TAG:
                    return stringToUnion(string, JSON_TYPE_WITH_BASIC_TYPES);
                case TypeTags.TYPE_REFERENCED_TYPE_TAG:
                    return fromStringWithType(string, ((ReferenceType) expType).getReferredType());
                case TypeTags.FINITE_TYPE_TAG:
                    return stringToFiniteType(value, (FiniteType) expType);
                case TypeTags.XML_TEXT_TAG:
                    return DataUtils.createXmlText(value);
                default:
                    return returnError(value, expType.toString());
            }
        } catch (NumberFormatException e) {
            return returnError(value, expType.toString());
        }
    }

    private static Object stringToFiniteType(String value, FiniteType finiteType) {
        return finiteType.getValueSpace().stream()
                .filter(finiteValue -> !(convertToSingletonValue(value, finiteValue) instanceof BError))
                .findFirst()
                .orElseGet(() -> returnError(value, finiteType.toString()));
    }

    private static Object convertToSingletonValue(String str, Object singletonValue) {
        String singletonStr = String.valueOf(singletonValue);
        Type type = TypeUtils.getType(singletonValue);

        if (singletonValue instanceof BDecimal decimalValue) {
            BigDecimal bigDecimal = decimalValue.decimalValue();
            if (bigDecimal.compareTo(new BigDecimal(str)) == 0) {
                return fromStringWithType(StringUtils.fromString(str), type);
            }
            return returnError(str, singletonStr);
        }

        if (singletonValue instanceof Double doubleValue) {
            if (doubleValue.compareTo(Double.valueOf(str)) == 0) {
                return fromStringWithType(StringUtils.fromString(str), type);
            }
            return returnError(str, singletonStr);
        }

        if (str.equals(singletonStr)) {
            return fromStringWithType(StringUtils.fromString(str), type);
        }
        return returnError(str, singletonStr);
    }

    private static Long stringToInt(String value) throws NumberFormatException {
        return Long.parseLong(value);
    }

    private static int stringToByte(String value) throws NumberFormatException {
        long number = Long.parseLong(value);
        if (isByteLiteral(number)) {
            return (int) number;
        }
        throw new NumberFormatException();
    }

    private static Long stringToIntSubtype(String value, int tag) throws NumberFormatException {
        long number = Long.parseLong(value);
        boolean inRange = switch (tag) {
            case TypeTags.SIGNED8_INT_TAG -> number >= Byte.MIN_VALUE && number <= Byte.MAX_VALUE;
            case TypeTags.SIGNED16_INT_TAG -> number >= Short.MIN_VALUE && number <= Short.MAX_VALUE;
            case TypeTags.SIGNED32_INT_TAG -> number >= Integer.MIN_VALUE && number <= Integer.MAX_VALUE;
            case TypeTags.UNSIGNED8_INT_TAG -> number >= 0 && number <= 0xFFL;
            case TypeTags.UNSIGNED16_INT_TAG -> number >= 0 && number <= 0xFFFFL;
            default -> number >= 0 && number <= 0xFFFFFFFFL;
        };
        if (inRange) {
            return number;
        }
        throw new NumberFormatException();
    }

    private static boolean isByteLiteral(long longValue) {
        return (longValue >= BBYTE_MIN_VALUE && longValue <= BBYTE_MAX_VALUE);
    }

    private static Double stringToFloat(String value) throws NumberFormatException {
        if (hasFloatOrDecimalLiteralSuffix(value)) {
            throw new NumberFormatException();
        }
        return Double.parseDouble(value);
    }

    private static BDecimal stringToDecimal(String value) throws NumberFormatException {
        return ValueCreator.createDecimalValue(value);
    }

    private static Object stringToBoolean(String value) throws NumberFormatException {
        if ("true".equalsIgnoreCase(value) || "1".equalsIgnoreCase(value)) {
            return true;
        }

        if ("false".equalsIgnoreCase(value) || "0".equalsIgnoreCase(value)) {
            return false;
        }
        return returnError(value, "boolean");
    }

    private static Object stringToNull(String value) throws NumberFormatException {
        if ("null".equalsIgnoreCase(value) || "()".equalsIgnoreCase(value)) {
            return null;
        }
        return returnError(value, "()");
    }

    private static Object stringToUnion(BString string, UnionType expType) throws NumberFormatException {
        List<Type> memberTypes = new ArrayList<>(expType.getMemberTypes());
        memberTypes.sort(Comparator.comparingInt(t -> TYPE_PRIORITY_ORDER.indexOf(
                TypeUtils.getReferredType(t).getTag())));
        for (Type memberType : memberTypes) {
            try {
                Object result = fromStringWithType(string, memberType);
                if (result instanceof BError) {
                    continue;
                }
                return result;
            } catch (Exception e) {
                // Skip
            }
        }
        return returnError(string.getValue(), expType.toString());
    }

    private static boolean hasFloatOrDecimalLiteralSuffix(String value) {
        int length = value.length();
        if (length == 0) {
            return false;
        }

        switch (value.charAt(length - 1)) {
            case 'F':
            case 'f':
            case 'D':
            case 'd':
                return true;
            default:
                return false;
        }
    }

    private static BError returnError(String string, String expType) {
        return DiagnosticLog.error(DiagnosticErrorCode.CANNOT_CONVERT_TO_EXPECTED_TYPE,
                PredefinedTypes.TYPE_STRING.getName(), string, expType);
    }
}
