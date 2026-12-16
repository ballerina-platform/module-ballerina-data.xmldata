/*
 * Copyright (c) 2026, WSO2 LLC. (https://www.wso2.com).
 *
 * WSO2 LLC. licenses this file to you under the Apache License,
 * Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package io.ballerina.lib.data.xmldata.io;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.IllegalCharsetNameException;
import java.nio.charset.StandardCharsets;
import java.nio.charset.UnsupportedCharsetException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Decodes XML bytes in the encoding given by the byte order mark or the XML declaration, as XML 1.0 section 4.3.3
 * and Appendix F describe, defaulting to UTF-8. Bytes that are not valid in that encoding are reported.
 *
 * @since 1.7.2
 */
public class XmlCharsetReader extends InputStreamReader {

    private static final int PROLOG_LENGTH = 1024;
    private static final Pattern ENCODING_DECLARATION =
            Pattern.compile("^<\\?xml\\s[^>]*?\\bencoding\\s*=\\s*([\"'])([A-Za-z][A-Za-z0-9._-]*)\\1");

    private final Charset charset;

    private XmlCharsetReader(InputStream inputStream, Charset charset) {
        super(inputStream, charset.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT));
        this.charset = charset;
    }

    public static XmlCharsetReader of(InputStream inputStream) throws IOException {
        BufferedInputStream buffered = new BufferedInputStream(inputStream, PROLOG_LENGTH);
        buffered.mark(PROLOG_LENGTH);
        byte[] prolog = buffered.readNBytes(PROLOG_LENGTH);
        buffered.reset();
        return new XmlCharsetReader(buffered, detectCharset(prolog));
    }

    static Charset detectCharset(byte[] prolog) throws IOException {
        if (startsWith(prolog, 0x00, 0x00, 0xFE, 0xFF) || startsWith(prolog, 0x00, 0x00, 0x00, 0x3C)) {
            return Charset.forName("UTF-32BE");
        }
        if (startsWith(prolog, 0xFF, 0xFE, 0x00, 0x00) || startsWith(prolog, 0x3C, 0x00, 0x00, 0x00)) {
            return Charset.forName("UTF-32LE");
        }
        if (startsWith(prolog, 0xFE, 0xFF) || startsWith(prolog, 0x00, 0x3C, 0x00, 0x3F)) {
            return StandardCharsets.UTF_16BE;
        }
        if (startsWith(prolog, 0xFF, 0xFE) || startsWith(prolog, 0x3C, 0x00, 0x3F, 0x00)) {
            return StandardCharsets.UTF_16LE;
        }
        if (startsWith(prolog, 0xEF, 0xBB, 0xBF)) {
            return StandardCharsets.UTF_8;
        }
        Matcher matcher = ENCODING_DECLARATION.matcher(new String(prolog, StandardCharsets.ISO_8859_1));
        if (!matcher.find()) {
            return StandardCharsets.UTF_8;
        }
        String name = matcher.group(2);
        Charset declared;
        try {
            declared = Charset.forName(name);
        } catch (IllegalCharsetNameException | UnsupportedCharsetException e) {
            throw new IOException("Unsupported encoding '" + name + "'");
        }
        // The bytes read so far are ASCII-compatible, so a declared 16- or 32-bit encoding cannot be right.
        return isAsciiCompatible(declared) ? declared : StandardCharsets.UTF_8;
    }

    private static boolean isAsciiCompatible(Charset charset) {
        if (!charset.canEncode()) {
            return true;
        }
        byte[] encoded = "<?xml".getBytes(charset);
        return encoded.length == 5 && new String(encoded, StandardCharsets.ISO_8859_1).equals("<?xml");
    }

    private static boolean startsWith(byte[] bytes, int... prefix) {
        if (bytes.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if ((bytes[i] & 0xFF) != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    @Override
    public int read() throws IOException {
        try {
            return super.read();
        } catch (CharacterCodingException e) {
            throw invalidByteSequence(e);
        }
    }

    @Override
    public int read(char[] buffer, int offset, int length) throws IOException {
        try {
            return super.read(buffer, offset, length);
        } catch (CharacterCodingException e) {
            throw invalidByteSequence(e);
        }
    }

    private IOException invalidByteSequence(CharacterCodingException e) {
        return new IOException("Invalid byte sequence for the " + charset.name() + " encoding", e);
    }
}
