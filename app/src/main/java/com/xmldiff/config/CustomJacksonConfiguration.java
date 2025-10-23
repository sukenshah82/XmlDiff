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
package com.xmldiff.config;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonParser;
import io.micronaut.context.annotation.Factory;
import io.micronaut.context.annotation.Replaces;
import jakarta.inject.Singleton;

/**
 * Jackson configuration to allow pretty-formatted XML with newlines in JSON requests.
 * This enables users to paste formatted XML directly without escaping newlines.
 */
@Factory
public class CustomJacksonConfiguration {

    /**
     * Configure JsonFactory to allow unquoted control characters (newlines).
     * This replaces the default JsonFactory bean in Micronaut.
     */
    @Singleton
    @Replaces(JsonFactory.class)
    public JsonFactory jsonFactory() {
        JsonFactory factory = new JsonFactory();
        
        // Allow unquoted control characters (like newlines) in JSON strings
        factory.configure(JsonParser.Feature.ALLOW_UNQUOTED_CONTROL_CHARS, true);
        
        // Allow backslash escaping any character
        factory.configure(JsonParser.Feature.ALLOW_BACKSLASH_ESCAPING_ANY_CHARACTER, true);
        
        return factory;
    }
}
