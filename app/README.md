# XML Diff Service - Batch Processing REST API

A production-ready Micronaut REST API for XML diff generation and batch processing with comprehensive error handling.

## 🚀 Technology Stack

- **Framework:** Micronaut 4.10.0
- **Java:** 21
- **XML Processing:** XMLUnit 2.10.0
- **Build Tool:** Maven
- **Runtime:** Netty
- **Testing:** JUnit 5

## 📋 Features

### Core Capabilities
- ✅ **Two-Way Diff Generation** - Compare original and modified XMLs
- ✅ **Three-Way Diff with Conflict Detection** - Handle existing diffs and detect conflicts
- ✅ **Batch Processing** - Process multiple trades in single API call
- ✅ **Selective Apply/Reject** - Apply or reject specific diffs per trade
- ✅ **XPath Ignore Patterns** - Filter out non-relevant fields (version, timestamps, audit metadata)
- ✅ **Batch Apply All** - Quick apply/reject all diffs without specifying IDs
- ✅ **Error Resilience** - Individual trade failures don't stop batch processing
- ✅ **Performance Optimized** - Single HTTP request for multiple trades

### Key Features
- Comprehensive validation with Jakarta Bean Validation
- Global exception handling with consistent error responses
- Configurable diff options (ignore whitespace, comments, etc.)
- RESTful API with JSON request/response
- Production-ready logging with SLF4J
- Comprehensive integration test suite

## 🏗️ Project Structure

```
app/
├── src/
│   ├── main/
│   │   ├── java/com/xmldiff/
│   │   │   ├── Application.java                    # Main entry point
│   │   │   ├── GlobalExceptionHandler.java         # Global error handling
│   │   │   ├── controller/
│   │   │   │   └── XmlDiffController.java         # REST endpoints
│   │   │   ├── service/
│   │   │   │   ├── XmlDiffService.java            # Service interface
│   │   │   │   └── XmlDiffServiceImpl.java        # Core business logic
│   │   │   ├── model/                             # DTOs and models (13 classes)
│   │   │   │   ├── DiffOperation.java
│   │   │   │   ├── XmlDiff.java
│   │   │   │   ├── DiffSummary.java
│   │   │   │   ├── XmlDiffResult.java
│   │   │   │   ├── DiffOptions.java
│   │   │   │   ├── GenerateDiffRequest.java
│   │   │   │   ├── ApplyDiffRequest.java
│   │   │   │   ├── XmlPair.java                   # Batch support
│   │   │   │   ├── TradeXmlResult.java            # Batch support
│   │   │   │   ├── BatchDiffRequest.java          # Batch support
│   │   │   │   ├── BatchDiffResponse.java         # Batch support
│   │   │   │   ├── BatchApplyRequest.java         # Batch support
│   │   │   │   └── BatchApplyResponse.java        # Batch support
│   │   │   └── exception/
│   │   │       ├── XmlDiffException.java
│   │   │       └── InvalidXmlException.java
│   │   └── resources/
│   │       └── application.properties              # Configuration
│   └── test/
│       └── java/com/xmldiff/
│           └── XmlDiffBatchIntegrationTest.java   # Comprehensive tests
├── pom.xml                                         # Maven dependencies
└── README.md                                       # This file
```

## 🔌 API Endpoints

### 1. Health Check
```bash
GET /api/xml/health
```

**Response:**
```json
{
  "status": "UP",
  "service": "XML Diff Service (Batch Enabled)",
  "version": "1.0.0"
}
```

### 2. Generate Diffs (Batch)
```bash
POST /api/xml/diff/batch
Content-Type: application/json
```

**Request:**
```json
{
  "xmlPairs": [
    {
      "tradeId": "trade1",
      "originalXml": "<trade><id>1</id><status>pending</status></trade>",
      "modifiedXml": "<trade><id>1</id><status>approved</status></trade>"
    },
    {
      "tradeId": "trade2",
      "originalXml": "<trade><id>2</id><status>pending</status></trade>",
      "modifiedXml": "<trade><id>2</id><status>rejected</status></trade>"
    }
  ],
  "options": {
    "ignoreWhitespace": true,
    "ignoreComments": true,
    "ignoreAttributeOrder": true
  }
}
```

**Response:**
```json
{
  "status": "success",
  "totalTrades": 2,
  "successfulTrades": 2,
  "failedTrades": 0,
  "totalDiffs": 2,
  "results": [
    {
      "tradeId": "trade1",
      "status": "success",
      "xmlWithDiffs": "<trade>...<XmlDiffs>...</XmlDiffs></trade>",
      "diffCount": 1,
      "diffSummary": {
        "added": 0,
        "modified": 1,
        "removed": 0,
        "conflicts": 0
      },
      "diffs": [...]
    },
    ...
  ]
}
```

### 3. Apply/Reject Diffs (Batch)
```bash
PUT /api/xml/apply-diffs/batch
Content-Type: application/json
```

**Request (Apply):**
```json
{
  "action": "APPLY",
  "trades": [
    {
      "tradeId": "trade1",
      "xmlWithDiffs": "<trade>...<XmlDiffs>...</XmlDiffs></trade>",
      "selectedDiffIds": ["uuid-1"]  // Optional: null = all diffs
    }
  ]
}
```

**Response:**
```json
{
  "status": "success",
  "action": "APPLY",
  "totalTrades": 1,
  "successfulTrades": 1,
  "failedTrades": 0,
  "totalApplied": 1,
  "results": [
    {
      "tradeId": "trade1",
      "status": "success",
      "resultXml": "<trade><id>1</id><status>approved</status></trade>",
      "appliedCount": 1
    }
  ]
}
```

## 🎯 Advanced Features

### XPath Ignore Patterns

Exclude specific XPath patterns from diff comparison to reduce noise from non-business-relevant fields.

#### Default Ignore Patterns
Default patterns are loaded from `src/main/resources/xpath-ignore-patterns.txt`:
```text
# Version attributes
/trade[1]/@version
/document[1]/@version

# Timestamp fields
/trade[1]/lastModified[1]/text()
/trade[1]/createdDate[1]/text()

# Audit information
/trade[1]/auditInfo[1]
```

#### API Override/Extension
Provide additional patterns via `DiffOptions.ignoreXpaths`:

```json
{
  "xmlPairs": [...],
  "options": {
    "ignoreWhitespace": true,
    "ignoreXpaths": [
      "/trade[1]/@version",
      "/trade[1]/sequenceId[1]/text()",
      "//lastModified[1]/text()"
    ]
  }
}
```

**How it works:**
- Default patterns from file are loaded at startup
- API patterns are merged with defaults (union)
- XPath matches are exact (case-sensitive)
- Ignored diffs don't appear in results

**Common Use Cases:**
- Ignore version attributes that auto-increment
- Skip timestamp fields (lastModified, createdDate)
- Exclude audit metadata (modifiedBy, createdBy)
- Filter out system-generated fields

### Batch Apply All Diffs

Quickly apply ALL diffs for trades without specifying individual diff IDs.

#### Apply All Diffs (Recommended)
Simply omit the `selectedDiffIds` field:

```json
{
  "action": "APPLY",
  "trades": [
    {
      "tradeId": "trade1",
      "xmlWithDiffs": "<trade>...<XmlDiffs>...</XmlDiffs></trade>"
      // No selectedDiffIds = apply ALL diffs
    },
    {
      "tradeId": "trade2",
      "xmlWithDiffs": "<trade>...<XmlDiffs>...</XmlDiffs></trade>"
    }
  ]
}
```

#### Apply Specific Diffs
Provide list of diff IDs to apply only those:

```json
{
  "action": "APPLY",
  "trades": [
    {
      "tradeId": "trade1",
      "xmlWithDiffs": "<trade>...<XmlDiffs>...</XmlDiffs></trade>",
      "selectedDiffIds": ["uuid-1", "uuid-2"]
    }
  ]
}
```

**Tip:** The same applies to `REJECT` action - omit `selectedDiffIds` to reject all diffs.

## 🚀 Getting Started

### Prerequisites
- Java 21 or higher
- Maven 3.9+

### Build the Project
```bash
cd app
mvn clean compile
```

### Run Tests
```bash
mvn test
```

Expected output:
```
Tests run: 9, Failures: 0, Errors: 0, Skipped: 0
```

### Start the Application
```bash
mvn mn:run
```

The application will start on `http://localhost:8080`

### Verify It's Running
```bash
curl http://localhost:8080/api/xml/health
```

## 📊 Test Coverage

The integration test suite covers:
- ✅ Health endpoint check
- ✅ Successful batch diff generation (multiple trades)
- ✅ Single trade in batch request
- ✅ Partial failure handling (some succeed, some fail)
- ✅ Batch apply diffs
- ✅ Batch reject diffs
- ✅ Large batch performance (10 trades)
- ✅ Diff options respected (ignore whitespace)
- ✅ Three-way diff with conflict detection

## 🔧 Configuration

Edit `src/main/resources/application.properties`:

```properties
# Server configuration
micronaut.server.port=8080

# Logging
logger.levels.com.xmldiff=DEBUG

# File upload limits (for batch processing)
micronaut.server.max-request-size=50MB
micronaut.server.multipart.max-file-size=50MB

# Thread pool for batch processing (optional)
micronaut.executors.batch.type=fixed
micronaut.executors.batch.n-threads=10
```

## 🎯 How It Works

### XML Diff Format

The service embeds diffs into the original XML as an `<XmlDiffs>` section:

```xml
<trade>
  <id>1</id>
  <status>pending</status>
  <amount>1000</amount>
  
  <!-- Diff section appended at end -->
  <XmlDiffs version="1.0" count="2">
    <change id="uuid-1" xpath="/trade/status" op="MODIFY" 
            old="pending" new="approved" source="new"/>
    <change id="uuid-2" xpath="/trade/amount" op="MODIFY" 
            old="1000" new="1500" source="new"/>
  </XmlDiffs>
</trade>
```

### Operations
- **ADD** - Element or attribute added
- **MODIFY** - Element or attribute modified
- **REMOVE** - Element or attribute removed

### Conflict Detection (Three-Way Diff)
When existing diffs are present and new changes overlap:
```xml
<change id="uuid-1" xpath="/trade/status" op="MODIFY" 
        old="pending" new="approved" source="existing"/>
<change id="uuid-2" xpath="/trade/status" op="MODIFY" 
        old="pending" new="rejected" source="new"
        conflict="true" conflictsWith="uuid-1"/>
```

## 🛠️ Development

### Code Structure
- **Models** - DTOs with validation (`@Serdeable`, `@NotBlank`)
- **Service Layer** - Business logic with XMLUnit integration
- **Controller Layer** - REST endpoints with validation
- **Exception Handling** - Global error handler for consistent responses

### Key Design Decisions
- **Batch Processing** - Wraps single operations with individual error handling
- **Partial Success** - Individual trade failures don't fail entire batch
- **Stateless** - No database persistence (can be added as enhancement)
- **Performance** - Sequential processing (parallel can be added for large batches)

## 📈 Performance

**Batch Processing Benefits:**
- Reduced network overhead (single HTTP request)
- Connection pooling for all trades
- Transaction efficiency
- Better error handling (partial success)

**Benchmarks:**
- 10 trades: < 1 second
- 20 trades: < 5 seconds (tested)

## 🔜 Future Enhancements (V2)

- ⏳ **Parallel Processing** - CompletableFuture for 100+ trade batches
- 📤 **File Upload** - Multipart endpoints for XML files
- 📋 **Postman Collection** - Pre-configured API tests
- 📊 **Metrics** - Performance tracking, throughput monitoring
- 🔄 **Retry Mechanism** - Auto-retry failed trades
- 💾 **Database Persistence** - Store diff sessions for audit trail
- 🔐 **Authentication** - JWT/OAuth2 security
- 📈 **Progress Tracking** - WebSocket for real-time batch updates

## 📚 References

- [XMLUnit Documentation](https://github.com/xmlunit/xmlunit)
- [Micronaut Documentation](https://docs.micronaut.io/4.10.0/guide/)
- [Implementation Guide](../ai_docs/tasks/xml_diff_implementation_batch.md)

## 📝 License

Copyright 2017-2025 original authors

Licensed under the Apache License, Version 2.0

---

**Built with ❤️ using Micronaut 4.10.0 + Java 21**

