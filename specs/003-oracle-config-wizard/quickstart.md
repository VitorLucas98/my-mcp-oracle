# Quickstart & Validation Guide: Oracle MCP Configuration Wizard

**Feature**: [Specification 003 — Oracle MCP Configuration Wizard](spec.md)  
**Branch**: `003-oracle-config-wizard`  
**Date**: 2026-09-01  

## Overview

This guide describes how to run and validate the Oracle MCP Configuration Wizard end-to-end.

---

## 1. Prerequisites

- Java 21 JDK installed (`java -version`)
- Maven 3.9+ or local `./mvnw`
- (Optional for live DB test) Docker & Docker Compose running (`docker compose up -d oracle-db`)
- (Optional for live local LLM) Ollama running locally on `http://localhost:11434`

---

## 2. Launching the Application

Start the application locally:

```bash
./mvnw spring-boot:run
```

The server starts and listens on default port `8080` (or `SERVER_PORT` if specified).

---

## 3. End-to-End Validation Walkthrough

### Step 1: Open Setup Wizard
1. Open your browser at `http://localhost:8080`.
2. Verify automatic redirect to `http://localhost:8080/setup` and then `http://localhost:8080/setup/database`.
3. Verify the wizard displays the 3-step progress bar (1. Database, 2. LLM Provider, 3. Complete) with Step 1 active.

### Step 2: Configure & Test Oracle Database Connection
1. Fill in Oracle form fields:
   - **Connection Name**: `Local Test DB`
   - **Host**: `localhost`
   - **Port**: `1521`
   - **Connection Type**: `Service Name`
   - **Service Name**: `FREEPDB1`
   - **Username**: `mcp_user`
   - **Password**: `mcp_password`
   - **Schema**: `HR`
2. Click **"Test Connection"**:
   - Verify connection feedback is displayed within 5 seconds without page crash.
   - Verify non-secret fields remain populated and password is not shown in plain text.
3. Click **"Save & Continue"**:
   - Verify successful transition to Step 2: `http://localhost:8080/setup/llm`.

### Step 3: Configure & Test LLM Provider
1. On `http://localhost:8080/setup/llm`:
2. Select **"Ollama (Local LLM)"** from the provider dropdown:
   - Verify the API Key field is hidden/optional and Base URL defaults to `http://localhost:11434`.
   - Select or enter model `llama3.2`.
3. Select **"OpenAI"** from the provider dropdown:
   - Verify the API Key field becomes visible and marked required, while Base URL is hidden.
4. Select your desired provider, provide configuration, and click **"Test Configuration"**:
   - Verify status message confirms connectivity or displays safe failure feedback.
5. Click **"Save & Continue"**:
   - Verify navigation to Step 3: `http://localhost:8080/setup/complete`.

### Step 4: Complete Setup & Verify Status
1. On `http://localhost:8080/setup/complete`:
2. Verify safe summary cards:
   - Oracle Database: Connected (Shows Host, Port, Service Name, Username; NO password).
   - LLM Provider: Configured (Shows Provider Name, Model; NO API Key).
   - Status: `READY`.
3. Click **"Finish Setup"**:
   - Verify completion confirmation.
4. Verify REST endpoint `curl -s http://localhost:8080/api/v1/setup/status | jq` returns `setupState: "READY"` with no secrets.

### Step 5: Verify Navigation Guards
1. Open a new incognito window (unconfigured session).
2. Attempt direct navigation to `http://localhost:8080/setup/complete` or `http://localhost:8080/setup/llm`.
3. Verify automatic redirect back to `http://localhost:8080/setup/database`.

---

## 4. Automated Verification Commands

Run unit tests:
```bash
./mvnw test
```

Run full build and integration test suite (including Testcontainers):
```bash
./mvnw clean verify
```
