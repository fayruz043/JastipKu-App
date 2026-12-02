# JastipKu — ISAD Development History & Application Development Process Audit

This document serves as the official Information Systems Analysis and Design (ISAD) development history and application development process audit for **JastipKu**, a modern Android-based Order Management System and peer-to-peer jastip (jasa titip) marketplace tailored for university students.

---

## 1. Project Overview

### 1.1 Development Purpose & Objectives
JastipKu was engineered to modernize and formalize the campus "jasa titip" (delivery and personal shopping assistant) ecosystem. Traditionally, campus jastip relied heavily on unstructured WhatsApp groups, manual chat coordination, unsecured peer-to-peer money transfers, and uncertain delivery schedules. JastipKu provides a structured Order Management System (OMS) that bridges **Buyers** (students seeking items from specific shopping spots or malls) and **Jastipers** (student couriers/shoppers traveling to those spots).

### 1.2 Problems Addressed in Legacy Systems
- **Lack of Tracking & Transparency:** WhatsApp chats get lost, making it difficult to track order status (Ordered, Shopping, Drop-off, Completed).
- **Communication Chaos:** Mixing casual chat with transaction details led to missed items, incorrect pricing, and disputes over delivery locations.
- **Safety & Verification Gaps:** No standard user authentication, leading to anonymity and trust issues.
- **Geospatial Isolation:** Buyers had no real-time visibility into whether a Jastiper was currently active or where they were located on campus.

### 1.3 Stakeholder Roles
1. **Buyer:** Browses active shopping trips, requests items, communicates via real-time chat, tracks order progress, and confirms delivery receipt.
2. **Jastiper:** Creates travel trips, sets shopping destinations, reviews incoming orders, accepts/rejects requests, executes shopping, updates status, and shares GPS telemetry.

### 1.4 Core & Supporting Features
- **Core Features:** Role Switching (Buyer ↔ Jastiper), Active Trip Management, Order Request Workflow, Real-Time Chat (`Firestore`), Voice Calls (`WebRTC`), GPS Radar (`MapLibre`/`OpenFreeMap`), and Cloud-backed Firestore persistence.
- **Supporting Features:** Multi-language support (Bahasa Indonesia & English), Cloudinary media attachments, adaptive Material 3 UI with dynamic theming, and local notifications.

---

## 2. Initial Project Setup

### 2.1 Project Initialization
The Android project was bootstrapped using modern Android development tools with Kotlin DSL (`build.gradle.kts`) and Jetpack Compose.
- **Package Name / Namespace:** `com.jastipresu`
- **Application ID:** `com.aistudio.jastipresu.wkqz` (unique per build configuration)
- **Min SDK:** 24 (Android 7.0)
- **Target / Compile SDK:** 36 (Android 15+)

### 2.2 Tech Stack & Frameworks
- **Language:** Kotlin 1.9+ / 2.0 with Coroutines and Flow for asynchronous operations.
- **UI Framework:** Jetpack Compose with Material Design 3 (M3).
- **Architecture:** MVVM (Model-View-ViewModel) with unidirectional data flow and `StateFlow`.
- **Database & Backend:** Firebase Firestore, Firebase Authentication (Google Sign-In via Credential Manager), and Cloud Storage / Cloudinary.
- **Mapping & Location:** MapLibre Android SDK with OpenFreeMap vector styles and Google Play Services Location.
- **Real-Time Communication:** WebRTC (`stream.webrtc.android`) for peer-to-peer voice calling.

---

## 3. Development Stages — From Beginning to Current Version

Chronological reconstruction based on codebase structure, documentation, and version history:

1. **Project Scaffold & Architecture Setup:** Establishment of Gradle modules, Kotlin DSL, navigation routes, and M3 theme (`Theme.kt`, `Color.kt`, `Type.kt`).
2. **Authentication & Profile Management:** Integration of Firebase Auth and Google Sign-In with institutional email verification (`@student.president.ac.id`), plus user profile setup (`ProfileViewModel.kt`).
3. **Role Switching Mechanism:** Implementation of dual-mode architecture allowing users to seamlessly toggle between Buyer and Jastiper modes.
4. **Home & Explore Modules:** Development of discovery screens (`ExploreScreen.kt`, `HomeScreen.kt`) showcasing active trips and shopping spots.
5. **Trip Management:** Jastiper capability to schedule trips, set destinations, and publish active travel statuses.
6. **Order Lifecycle Workflow:** Creation of order request forms, tracking states from pending, accepted, shopping, drop-off, to completed.
7. **Firestore Database Integration:** Migration from local state to robust cloud Firestore collections (`users`, `trips`, `orders`, `conversations`, `messages`, `calls`).
8. **Real-Time Messaging:** Implementation of chat infrastructure (`MessagesScreen.kt`, `MessagesViewModel.kt`) with snapshot listeners.
9. **Media Uploads via Cloudinary:** Integration of image compression and upload utilities for item photos and chat attachments.
10. **Geospatial & GPS Tracking:** MapLibre integration displaying live Jastiper locations and shopping hotspots.
11. **WebRTC Voice Calling:** Peer-to-peer voice call signaling and audio streaming using Firestore signaling collections.
12. **Notification & Background Handlers:** Setup of local notification channels (`NotificationManagerCompat`) and foreground broadcast handlers.
13. **UI Polish & Exhibition Bug Fixes:** Refinement of multilingual strings, touch targets, edge-to-edge insets, and Explore self-listing filters.
14. **Current Stable State:** Production-ready APK supporting full end-to-end jastip operations across physical devices.

---

## 4. Application Architecture

### 4.1 Data Flow Pattern
```
Android UI (Jetpack Compose) 
  ↕ collectAsStateWithLifecycle()
ViewModel (StateFlow / MutableStateFlow)
  ↕ suspending functions & Flows
Repository (FirestoreJastipRepository / UserRepository)
  ↕
Firebase Firestore / Firebase Auth / Cloudinary / MapLibre / WebRTC
```

### 4.2 Key Architectural Components
- **UI Layer:** Compose screens in `com.jastipresu.ui.*` observing immutable UI states from ViewModels in `com.jastipresu.viewmodel.*`.
- **Domain & Data Layer:** Repositories in `com.jastipresu.data.repository.*` abstracting data sources (Firestore, Auth, Cloudinary, WebRTC).
- **Active Services:**
  - **Firebase Auth & Firestore:** Active cloud persistence and authentication.
  - **Cloudinary:** Active image hosting for chat and profile avatars.
  - **MapLibre SDK:** Active vector map rendering for radar and trip routes.
  - **WebRTC:** Active peer-to-peer audio communication.

---

## 5. Order Management Workflow

The core business process of JastipKu follows a strict state machine:

1. **Trip Creation:** Jastiper creates a trip (`TripStatus.ACTIVE`) specifying destination and departure time.
2. **Discovery & Request:** Buyer discovers the trip on Explore, views shopping spots, and submits an order (`OrderStatus.PENDING`).
3. **Acceptance / Rejection:** Jastiper reviews the order in Orders/Home and accepts (`OrderStatus.ACCEPTED`) or rejects it.
4. **Shopping & Fulfillment:** Jastiper purchases items (`OrderStatus.SHOPPING`, `OrderStatus.READY_FOR_DROPOFF`).
5. **Handover & Completion:** Upon delivery handover, Buyer confirms receipt, transitioning the order to `COMPLETED` and automatically archiving associated conversations.

---

## 6. Database Development (Firestore Schema)

The Firestore database is structured around five primary collections:
1. **`users` (Document ID: `uid`):** Stores user profile, email, role mode (`BUYER`/`JASTIPER`), default drop-off, and photo URL.
2. **`trips` (Document ID: `tripId`):** Stores Jastiper travel itineraries, destinations, status, and GPS sharing flags.
3. **`orders` (Document ID: `orderId`):** Stores order details, buyerId, jastiperId, tripId, item descriptions, price, and `OrderStatus`.
4. **`conversations` (Document ID: `conversationId`):** Links participants (`participantIds`), order reference, and last message timestamp.
5. **`messages` (Subcollection under conversations):** Stores chat messages, senderId, text content, image URL, and timestamps.
6. **`calls` (Document ID: `callId`):** Manages WebRTC signaling states (offer, answer, ICE candidates, call status).

---

## 7. Testing and Bug Fixing

- **Local Unit Testing:** Roborazzi and JUnit test suites under `src/test/` for critical ViewModel logic.
- **Physical Device Testing:** Validated across multiple physical Android smartphones in exhibition mode.
- **Key Bug Fixes Resolved:**
  - Fixed Explore self-listing bug where Jastipers saw their own trips in active lists.
  - Resolved duplicate notification triggers and background listener lifecycle preservation.
  - Implemented secure token verification and automatic conversation archiving upon order completion.

---

## 8. ISAD Methodology Mapping

Applying Kendall & Kendall (2020) Systems Development Life Cycle (SDLC) framework:
1. **Observation:** Identifying campus delivery inefficiencies on WhatsApp.
2. **Problem Identification:** Lack of tracking, trust, and real-time coordination.
3. **Information Gathering:** Surveying student buyer and jastiper workflows.
4. **System Analysis:** Defining functional requirements for Orders, Trips, Chat, and GPS.
5. **System Design:** Designing MVVM architecture, Firestore schema, and Material 3 UI.
6. **Development:** Implementing Jetpack Compose UI, Kotlin repositories, and Firebase integration.
7. **Testing & Evaluation:** Conducting unit tests and physical multi-device validation.

---

## 9. Evidence and Limitations

| Development Phase | Supporting Artifacts / Files | Implementation Status | Verification Method |
|---|---|---|---|
| Auth & Profile | `SignInScreen.kt`, `UserRepository.kt` | Fully Implemented | Verified from Code & Physical Test |
| Explore & Radar | `ExploreScreen.kt`, `ExploreViewModel.kt` | Fully Implemented | Verified from Code & Physical Test |
| Trip Management | `HomeViewModel.kt`, `JastiperTrip` model | Fully Implemented | Verified from Code & Physical Test |
| Order Workflow | `OrdersScreen.kt`, `FirestoreJastipRepository.kt` | Fully Implemented | Verified from Code & Physical Test |
| Real-Time Chat | `MessagesScreen.kt`, `MessagesViewModel.kt` | Fully Implemented | Verified from Code & Physical Test |
| WebRTC Voice Call | `VoiceCallViewModel.kt`, `VoiceCallRepository.kt` | Fully Implemented | Verified from Physical Test |

---

## 10. Output for ISAD Report

### A. Development Timeline
| Phase | Key Activity | Core Technologies | Verification Status |
|---|---|---|---|
| Phase 1 | Project setup & theme design | Kotlin, Jetpack Compose, Material 3 | Verified |
| Phase 2 | Authentication & user profiles | Firebase Auth, Credential Manager | Verified |
| Phase 3 | Buyer / Jastiper mode switching | ViewModel, StateFlow | Verified |
| Phase 4 | Explore & active trip discovery | Firestore, MapLibre SDK | Verified |
| Phase 5 | Order request & management workflow | Firestore `orders` collection | Verified |
| Phase 6 | Real-time chat & media attachments | Firestore `conversations`, Cloudinary | Verified |
| Phase 7 | GPS radar & live Jastiper tracking | Location Services, MapLibre | Verified |
| Phase 8 | WebRTC voice calling | WebRTC, Firestore signaling | Verified |
| Phase 9 | UI polish, multi-language & bug fixes | Compose, Localized Strings | Verified |

### B. Application Development Process (Academic Summary)
The development of JastipKu followed an iterative prototyping methodology within an MVVM architectural pattern. Initial requirements gathering focused on student pain points in peer-to-peer delivery coordination. System design emphasized loose coupling between the Jetpack Compose presentation layer and the Firebase Firestore data layer via reactive repositories. Continuous testing on physical devices ensured robustness in real-world campus network conditions.

### C. Technical Architecture & Feature Mapping
| Feature Module | Primary Kotlin File | Supporting Service | Firestore Collection |
|---|---|---|---|
| Authentication | `SignInScreen.kt` | Firebase Auth | `users` |
| Explore & Trips | `ExploreScreen.kt` | MapLibre SDK | `trips` |
| Order Management | `OrdersScreen.kt` | Firestore Repository | `orders` |
| Real-Time Chat | `MessagesScreen.kt` | Cloudinary / Firestore | `conversations`, `messages` |
| Voice Call | `VoiceCallViewModel.kt` | WebRTC | `calls` |
