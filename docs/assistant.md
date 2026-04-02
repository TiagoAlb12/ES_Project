# VPMS Conversational Assistant - Architecture & Implementation

## Overview

The **VPMS Conversational Assistant** is an AI-powered chatbot
integrated into the Vehicle Parking Management System, designed to
provide users with real-time assistance for parking-related queries and
operations.

------------------------------------------------------------------------

## Architecture

### Backend Components

#### 1. Controller Layer (`AssistantController.java`)

**REST Endpoints** 
- `POST /api/assistant/message` -- Process user
messages and return AI responses
- `GET /api/assistant/enabled` -- Admin endpoint to check feature
status
- `GET /api/assistant/status` -- Frontend endpoint to check chat
availability

**Security Integration** - JWT-based authentication using Spring
Security
- Role-based access control (`@PreAuthorize`)
- Feature flag integration for gradual rollout

#### 2. Service Layer (`AssistantService` Interface & `GeminiAssistantServiceImpl`)

**AI Integration** - Google Gemini 2.5 Flash model

**Real-time Data Aggregation** - User profile and balance information
- Vehicle details and management
- Parking reservations and passes
- Payment history
- Parking zone availability

#### 3. Data Sources

-   **Static Knowledge:** VPMS documentation (`vpms-dump.txt`)
-   **Dynamic Data:** Real-time user context from various services
-   **External AI:** Google Gemini API

------------------------------------------------------------------------

## Frontend Components

### Chatbot Widget (`ChatbotWidget.jsx`)

-   Floating interface with expandable button
-   Real-time messaging with smooth UI and auto-scroll
-   Automatic chat availability detection
-   Hidden for admin users

------------------------------------------------------------------------

## Integration Strategy

### Security Model

-   Authentication required: JWT tokens

### Data Flow

1.  User Message → Frontend Widget → Backend Controller
2.  Context Aggregation → User Data + System Knowledge → AI Prompt
3.  AI Processing → Gemini API → Structured Response
4.  Response Delivery → Backend → Frontend → User

------------------------------------------------------------------------

## Design Rationale

### 1. Conversational Interface Choice

-   Modern, intuitive chat-based interaction
-   Easy access via floating button
-   Personalized responses from user context

### 2. Hybrid Knowledge Approach

-   Static documentation for consistent knowledge
-   Dynamic real-time context
-   Graceful fallback when unavailable

------------------------------------------------------------------------

## Conversation Flow

### Basic Interaction Example

**User:** "How many parking zones are available?"
→ System aggregates zone data
→ AI forms response
→ **Response:** "Currently there are X available parking zones..."

### Context-Aware Example

**User:** "Show me my current reservations"
→ System fetches user's reservations
→ AI outputs structured list

### Knowledge-Based Example

**User:** "How do I add a car to my account?"
→ System references documentation
→ AI provides step-by-step instructions

------------------------------------------------------------------------

## Technical Implementation

### Prompt Engineering

The system uses a structured prompt to: - Enforce English-only
responses
- Maintain formatting
- Combine static + dynamic data
- Provide fallback logic

### Response Formatting Rules

-   No Markdown (plain text)
-   Structured lists
-   Explicit context markers
-   Consistent terminology

### Error Handling

-   User-friendly API error messages
-   Clear communication on missing data
-   Proper authentication handling

