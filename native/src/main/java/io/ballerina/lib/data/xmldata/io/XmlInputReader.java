/*
 *  Copyright (c) 2026, WSO2 LLC. (https://www.wso2.com).
 *
 *  WSO2 LLC. licenses this file to you under the Apache License,
 *  Version 2.0 (the "License"); you may not use this file except
 *  in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing,
 *  software distributed under the License is distributed on an
 *  "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 *  KIND, either express or implied.  See the License for the
 *  specific language governing permissions and limitations
 *  under the License.
 */
package io.ballerina.lib.data.xmldata.io;

import java.io.FilterReader;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.CharacterCodingException;

/**
 * Reads the XML source, rejecting the noncharacters U+FFFE and U+FFFF, which XML 1.0 excludes, and counting the
 * characters read.
 *
 * @since 1.7.2
 */
public class XmlInputReader extends FilterReader {

    private static final char BYTE_ORDER_MARK = '\uFEFF';
    private static final String INVALID_ENCODING = "Invalid byte sequence for the UTF-8 encoding";
    private long charactersRead = 0;
    private boolean atStart = true;

    public XmlInputReader(Reader reader) {
        super(reader);
    }

    @Override
    public int read() throws IOException {
        int character;
        try {
            character = super.read();
        } catch (CharacterCodingException e) {
            throw new IOException(INVALID_ENCODING, e);
        }
        if (atStart) {
            atStart = false;
            if (character == BYTE_ORDER_MARK) {
                return read();
            }
        }
        if (character != -1) {
            validate((char) character);
            charactersRead++;
        }
        return character;
    }

    @Override
    public int read(char[] buffer, int offset, int length) throws IOException {
        int count;
        try {
            count = super.read(buffer, offset, length);
        } catch (CharacterCodingException e) {
            throw new IOException(INVALID_ENCODING, e);
        }
        if (atStart && count > 0) {
            atStart = false;
            if (buffer[offset] == BYTE_ORDER_MARK) {
                System.arraycopy(buffer, offset + 1, buffer, offset, count - 1);
                count--;
                if (count == 0) {
                    return read(buffer, offset, length);
                }
            }
        }
        for (int i = offset; i < offset + count; i++) {
            validate(buffer[i]);
        }
        if (count > 0) {
            charactersRead += count;
        }
        return count;
    }

    public long getCharactersRead() {
        return charactersRead;
    }

    private static void validate(char character) throws IOException {
        if (character == '\uFFFE' || character == '\uFFFF') {
            throw new IOException(String.format("Illegal XML character U+%04X", (int) character));
        }
    }
}
