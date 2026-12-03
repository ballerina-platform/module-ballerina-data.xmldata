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

import io.ballerina.runtime.api.Module;
import io.ballerina.runtime.api.creators.ErrorCreator;
import io.ballerina.runtime.api.utils.StringUtils;
import io.ballerina.runtime.api.values.BError;

import java.text.MessageFormat;
import java.util.Locale;
import java.util.ResourceBundle;

/**
 * Diagnostic log for data module.
 *
 * @since 0.1.0
 */
public class DiagnosticLog {
    public static final String PARSE_ERROR = "failed to parse xml";
    public static final String PARSE_ERROR_PREFIX = PARSE_ERROR + ": ";
    private static final String ERROR_PREFIX = "error";
    private static final String ERROR = "Error";
    private static final ResourceBundle MESSAGES = ResourceBundle.getBundle("error", Locale.getDefault());

    public static BError error(DiagnosticErrorCode code, Object... args) {
        String msg = formatMessage(code, args);
        return createXmlError(msg);
    }

    public static BError errorWithCause(DiagnosticErrorCode code, BError cause, Object... args) {
        return createXmlError(formatMessage(code, args), cause);
    }

    private static String formatMessage(DiagnosticErrorCode code, Object[] args) {
        String msgKey = MESSAGES.getString(ERROR_PREFIX + "." + code.messageKey());
        return MessageFormat.format(msgKey, args);
    }

    public static BError toXmlError(BError error) {
        Module errorModule = error.getType().getPackage();
        if (errorModule != null && errorModule.equals(ModuleUtils.getModule())) {
            return error;
        }
        return createXmlError(DataUtils.getPrintableErrorMsg(error), error);
    }

    public static BError toParseError(BError error) {
        String message = error.getMessage();
        return createXmlError(message.startsWith(PARSE_ERROR) ? message
                : PARSE_ERROR_PREFIX + message, error);
    }

    public static BError createXmlError(String message) {
        return createXmlError(message, null);
    }

    public static BError createXmlError(String message, BError cause) {
        return ErrorCreator.createError(ModuleUtils.getModule(), ERROR, StringUtils.fromString(message),
                cause, null);
    }
}
