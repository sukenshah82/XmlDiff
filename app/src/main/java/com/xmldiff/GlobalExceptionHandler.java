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
package com.xmldiff;

import com.xmldiff.exception.InvalidXmlException;
import com.xmldiff.exception.XmlDiffException;
import io.micronaut.context.annotation.Requires;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.annotation.Produces;
import io.micronaut.http.server.exceptions.ExceptionHandler;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.Map;

/**
 * Global exception handler for XML diff operations.
 * Provides consistent error responses across all endpoints.
 */
@Produces
@Singleton
@Requires(classes = {XmlDiffException.class, ExceptionHandler.class})
public class GlobalExceptionHandler implements ExceptionHandler<Exception, HttpResponse<Map<String, Object>>> {

    private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @Override
    public HttpResponse<Map<String, Object>> handle(HttpRequest request, Exception exception) {
        if (exception instanceof InvalidXmlException) {
            return handleInvalidXmlException((InvalidXmlException) exception);
        } else if (exception instanceof XmlDiffException) {
            return handleXmlDiffException((XmlDiffException) exception);
        } else {
            return handleGenericException(exception);
        }
    }

    private HttpResponse<Map<String, Object>> handleInvalidXmlException(InvalidXmlException exception) {
        LOG.error("Invalid XML: {}", exception.getMessage(), exception);
        
        Map<String, Object> errorResponse = Map.of(
                "status", "error",
                "message", "Invalid XML: " + exception.getMessage(),
                "timestamp", Instant.now().toString(),
                "errorType", "INVALID_XML"
        );
        
        return HttpResponse.status(HttpStatus.BAD_REQUEST).body(errorResponse);
    }

    private HttpResponse<Map<String, Object>> handleXmlDiffException(XmlDiffException exception) {
        LOG.error("XML Diff Error: {}", exception.getMessage(), exception);
        
        Map<String, Object> errorResponse = Map.of(
                "status", "error",
                "message", exception.getMessage(),
                "timestamp", Instant.now().toString(),
                "errorType", "XML_DIFF_ERROR"
        );
        
        return HttpResponse.status(HttpStatus.BAD_REQUEST).body(errorResponse);
    }

    private HttpResponse<Map<String, Object>> handleGenericException(Exception exception) {
        LOG.error("Unexpected error", exception);
        
        Map<String, Object> errorResponse = Map.of(
                "status", "error",
                "message", "An unexpected error occurred: " + exception.getMessage(),
                "timestamp", Instant.now().toString(),
                "errorType", "INTERNAL_ERROR"
        );
        
        return HttpResponse.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
    }
}

