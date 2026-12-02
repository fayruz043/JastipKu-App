# JastipKu — Step-by-Step Technical Coding Workflow for ISAD

This document provides a comprehensive technical audit and step-by-step coding workflow of the **JastipKu** Android application for Information Systems Analysis and Design (ISAD) academic presentation and documentation.

---

## 1. Android Project Initialization

When bootstrapping JastipKu, several foundational build and configuration files were established:

- **`settings.gradle.kts`**: Defines root project configuration (`rootProject.name = "JastipKu"`) and repository dependency resolution management (`google()`, `mavenCentral()`, `gradlePluginPortal()`).
- **`build.gradle.kts` (Root)**: Configures global plugins using version catalog aliases (Android application, Kotlin Compose, KSP, Roborazzi, Secrets, Google Services) without hardcoded version strings.
- **`app/build.gradle.kts`**: Manages module-level dependencies, Android SDK versions (`compileSdk = 36`, `minSdk = 24`, `targetSdk = 36`), application ID (`com.aistudio.jastipresu.wkqz`), signing configurations (`debugConfig`, `release`), and build features (`compose = true`, `buildConfig = true`).
- **`gradle/libs.versions.toml`**: Centralized Version Catalog containing library versions (Compose BOM, Firebase BOM, Room, Retrofit, MapLibre, WebRTC) converted to dot-notation in Gradle.
- **`AndroidManifest.xml`**: Declares package namespace (`com.jastipresu`), hardware permissions (`INTERNET`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `CAMERA`, `RECORD_AUDIO`, `POST_NOTIFICATIONS`), and application activities (`MainActivity`, `IncomingCallActivity`).
- **`MainActivity.kt`**: The single entry point activity hosting the Jetpack Compose navigation graph and managing edge-to-edge window insets (`enableEdgeToEdge()`).

---

## 2. Configuration Before Kotlin Feature Development

Before writing UI or business logic, the following backend and build integrations must be configured:

1. **Gradle Dependencies & Version Catalog:** Declaring BOMs (`libs.androidx.compose.bom`, `libs.firebase.bom`) and libraries (`firebase-auth`, `firebase-firestore`, `firebase-messaging`, `maplibre-android-sdk`, `stream.webrtc.android`).
2. **Android SDK & Build Features:** Ensuring Java 11 compatibility, Compose compiler flags, and BuildConfig generation.
3. **`google-services.json`:** Placed in the app root to link Firebase services (Auth, Firestore, FCM) to the Android project.
4. **Firebase Authentication:** Configured via Google Sign-In (`CredentialManager`) restricting users to President University institutional emails (`@student.president.ac.id`).
5. **Firebase Firestore:** Document database provisioning with dedicated database ID (`(default)` or custom region database).
6. **Firestore Security Rules:** Zero-trust security rules ensuring authenticated access and valid participant checks.

> **Note on Backend Isolation:** Cloudflare Workers or external relay servers are separate auxiliary components and are not part of the initial Android client boot sequence.

---

## 3. Kotlin Coding Order

### A. Actual JastipKu Development Sequence
1. Project bootstrapping and Gradle dependency configuration.
2. Material 3 theme design (`Theme.kt`, `Color.kt`, `Type.kt`).
3. Navigation graph and screen routing (`MainAppScreen.kt`).
4. Data models (`ActiveJastiper`, `JastipOrder`, `JastiperTrip`, `ChatMessage`, `Conversation`).
5. Repositories (`FirestoreJastipRepository.kt`, `UserRepository.kt`, `VoiceCallRepository.kt`).
6. ViewModels managing reactive `StateFlow` (`ExploreViewModel.kt`, `OrdersViewModel.kt`, `MessagesViewModel.kt`, `VoiceCallViewModel.kt`).
7. Jetpack Compose UI screens (`ExploreScreen.kt`, `OrdersScreen.kt`, `MessagesScreen.kt`, `ProfileScreen.kt`, `HomeScreen.kt`).
8. Real-time Firebase Firestore binding and snapshot listeners.
9. Advanced peripheral integrations (MapLibre GPS radar, WebRTC voice call, Cloudinary image uploads).
10. UI polishing, multilingual support (`strings.xml`), and physical device testing.

### B. Recommended ISAD Pedagogical Coding Workflow
1. **Requirements & Entity Modeling:** Define data classes and Firestore schemas.
2. **Data Layer & Repositories:** Implement Firestore data fetching and mutation methods.
3. **State Management (ViewModels):** Expose reactive UI states using `StateFlow`.
4. **UI Components & Screens:** Build stateless and stateful Jetpack Compose composables.
5. **Navigation & Integration:** Connect screens via type-safe routes and test end-to-end user journeys.

---

## 4. Actual Files Audit Table

| Development Step | File Path | File Type | Purpose | Depends On | Used By |
|---|---|---|---|---|---|
| Initialization | `app/build.gradle.kts` | Gradle Kotlin DSL | App module dependencies & SDK config | Version Catalog (`libs.versions.toml`) | Gradle Build System |
| Entry Point | `src/main/java/com/jastipresu/MainActivity.kt` | Kotlin Source | Host activity & edge-to-edge window insets | Jetpack Compose, NavGraph | Android OS |
| Theming | `src/main/java/com/jastipresu/ui/theme/Theme.kt` | Kotlin Source | Material 3 ColorScheme & Typography | Compose Material3 | All UI Screens |
| Data Model | `src/main/java/com/jastipresu/domain/model/JastipOrder.kt` | Kotlin Source | Order entity data structure & Firestore mapper | Kotlin Kotlinx Serialization / Map | Repositories & ViewModels |
| Repository | `src/main/java/com/jastipresu/data/repository/FirestoreJastipRepository.kt` | Kotlin Source | Firestore CRUD operations & real-time snapshot listeners | Firebase Firestore, Auth | ViewModels |
| ViewModel | `src/main/java/com/jastipresu/viewmodel/ExploreViewModel.kt` | Kotlin Source | Explore UI state management & order submission logic | `JastipDataRepository`, `UserRepository` | `ExploreScreen.kt` |
| UI Screen | `src/main/java/com/jastipresu/ui/ExploreScreen.kt` | Kotlin Source | Explore discovery & order request dialog UI | `ExploreViewModel`, Compose Material 3 | `MainAppScreen.kt` |

---

## 5. Concrete Example: Order Submission Workflow

Tracing the execution flow when a Buyer submits a Jastip order:

1. **Compose Screen (`ExploreScreen.kt`):** User fills out the order request form (Item name, quantity, notes, drop-off location) and clicks the submit button, invoking `exploreViewModel.submitJastipRequest(...)`.
2. **ViewModel (`ExploreViewModel.kt`):** Calls `dataRepository.createJastipOrder(...)` with trip, jastiper, and delivery parameters, then updates `_uiState` with `submittedOrderSuccess`.
3. **Repository (`FirestoreJastipRepository.kt`):** 
   - Generates a unique order ID (`JP-123`).
   - Constructs a `JastipOrder` object with `status = OrderStatus.PENDING`.
   - Executes a Firestore transaction on the `trips` document to verify slot capacity (`currentOrdersCount < maxOrders`), increment order count, and writes the document to the `orders` collection.
4. **Firestore Database (`orders` collection):** Stored fields include:
   - `buyerId`: String (Current user UID)
   - `jastiperId`: String (Target Jastiper UID)
   - `tripId`: String (Associated trip ID)
   - `status`: String (`PENDING`)
   - `quantity`: Int (Item quantity)
   - `itemName`, `destinationName`, `jastipFee`, `timestamp`, `dropOffLocation`.
5. **Result & UI Update:** The reactive flow emits the updated order list, and the UI displays success feedback to the Buyer.

---

## 6. Visual Coding Flow & Technical Architecture

### A. Coding Workflow Flowchart
```mermaid
graph TD
    A[Project Initialization] --> B[Configure Gradle & Version Catalog]
    B --> C[Setup Material 3 Theme & Typography]
    C --> D[Define Domain Models & Firestore Mappers]
    D --> E[Implement Repositories (FirestoreJastipRepository)]
    E --> F[Implement ViewModels with StateFlow]
    F --> G[Build Jetpack Compose UI Screens]
    G --> H[Integrate MapLibre GPS & WebRTC Voice Call]
    H --> I[Physical Device Testing & APK Build]
```

### B. Technical Architecture Diagram (MVVM)
```mermaid
graph LR
    UI[Jetpack Compose UI\n(ExploreScreen, OrdersScreen)] -->|Observes StateFlow| VM[ViewModel\n(ExploreViewModel, OrdersViewModel)]
    VM -->|Invokes suspending functions| Repo[Repository\n(FirestoreJastipRepository)]
    Repo -->|Reads/Writes Real-time Data| FS[(Firebase Firestore)]
    Repo -->|Authenticates| Auth[(Firebase Auth)]
```

---

## 7. Historical Facts vs. Recommended Workflow

- **Actual JastipKu History:** Developed iteratively by building core authentication and role switching first, followed by Firestore repository binding, real-time chat, MapLibre GPS radar, WebRTC voice calling, and finally exhibition bug hardening.
- **Recommended Workflow:** A structured top-down approach starting with data modeling, repository implementation, ViewModel state management, and UI construction, which provides optimal clarity for ISAD academic documentation and presentations.
