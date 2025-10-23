/*
 * Copyright 2017-2025 original authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.xmldiff.exception;

/**
 * Exception thrown when XML parsing or validation fails.
 * This exception extends XmlDiffException and is used specifically for
 * invalid or malformed XML input.
 */
public class InvalidXmlException extends XmlDiffException {

    /**
     * Constructs a new InvalidXmlException with the specified detail message.
     *
     * @param message the detail message
     */
    public InvalidXmlException(String message) {
        super(message);
    }

    /**
     * Constructs a new InvalidXmlException with the specified detail message and cause.
     *
     * @param message the detail message
     * @param cause the cause of this exception
     */
    public InvalidXmlException(String message, Throwable cause) {
        super(message, cause);
    }
}

