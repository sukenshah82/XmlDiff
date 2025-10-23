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
 * Base exception for XML diff operations.
 * This is a runtime exception used to indicate errors during XML diff generation,
 * application, or rejection operations.
 */
public class XmlDiffException extends RuntimeException {

    /**
     * Constructs a new XmlDiffException with the specified detail message.
     *
     * @param message the detail message
     */
    public XmlDiffException(String message) {
        super(message);
    }

    /**
     * Constructs a new XmlDiffException with the specified detail message and cause.
     *
     * @param message the detail message
     * @param cause the cause of this exception
     */
    public XmlDiffException(String message, Throwable cause) {
        super(message, cause);
    }
}

