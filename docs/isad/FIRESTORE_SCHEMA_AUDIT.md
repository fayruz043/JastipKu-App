# JastipKu — ISAD Phase 1: Firestore Schema Audit & ERD Mapping

**Project Name:** JastipKu  
**Context:** Information Systems Analysis and Design (ISAD) Capstone Project  
**Audit Scope:** Source Code Analysis (`app/src/main/java/` & `firestore.rules`)  
**Disclaimer:** *This audit report is derived strictly from static analysis of Kotlin models, repositories, and Firestore security rules. Final confirmation against live Firestore production data must be performed directly via the Firebase Console.*

---

## 1. Executive Summary
JastipKu utilizes **Google Cloud Firestore** as a NoSQL document database combined with Firebase Authentication (Google Sign-In via Credential Manager). For academic ISAD requirements, this audit documents the exact document schemas, path structures, relationships, cardinalities, and security rules currently enforced in code to construct a faithful Academic Entity Relationship Diagram (ERD).

---

## 2. Firestore Collections & Subcollections Inventory

| Collection Path | Scope | Primary Document ID | Key References / Foreign Keys | Repository / Model |
| :--- | :--- | :--- | :--- | :--- |
| `users/{userId}` | Global User Profile | Auth UID (`userId`) | None (Root entity) | `UserRepository`, `User` |
| `users/{userId}/addresses/{addressId}` | User Delivery Addresses | UUID / Address ID | `userId` | `UserAddressRepository`, `UserAddress` |
| `users/{userId}/fcm_tokens/{deviceId}` | Device Push Tokens | Device ID (`deviceId`) | `userId` | `FirestoreFcmTokenRepository` |
| `jastiper_qris/{jastiperId}` | Private Jastiper Payment QRIS | Jastiper UID (`jastiperId`) | `jastiperId` | `JastipDataRepository`, `JastiperQris` |
| `jastiper_qris/{jastiperId}/authorized_buyers/{buyerId}` | Order-Gated QRIS Access Grant | Buyer UID (`buyerId`) | `jastiperId`, `buyerId`, `orderId` | `JastipDataRepository` |
| `trips/{tripId}` | Jastiper Shopping Trips | Trip ID (`tripId`) | `jastiperId`, `destinationId` | `JastipDataRepository`, `JastiperTrip` |
| `orders/{orderId}` | Jastip Purchase Orders | Order ID (`orderId`) | `buyerId`, `jastiperId`, `tripId` | `JastipDataRepository`, `JastipOrder` |
| `conversations/{conversationId}` | Chat & Call Threads | Conversation ID (`convId`) | `participantIds` | `FirestoreJastipRepository`, `Conversation` |
| `conversations/{conversationId}/messages/{messageId}` | Chat Messages & Attachments | Message ID (`messageId`) | `conversationId`, `senderId`, `receiverId` | `FirestoreJastipRepository`, `ChatMessage` |
| `conversations/{conversationId}/calls/{callId}` | Voice Call Sessions | Call ID (`callId`) | `conversationId`, `callerId`, `calleeId` | `VoiceCallRepository`, `VoiceCallSession` |
| `conversations/{conversationId}/calls/{callId}/candidates/{candidateId}` | WebRTC ICE Candidates | Candidate ID | `senderId` | `VoiceCallRepository`, `WebRtcIceCandidateModel` |
| `jastiper_locations/{userId}` | Live GPS Tracking for Radar | Jastiper UID (`userId`) | `userId`, `tripId` | `FirestoreJastipRepository`, `JastiperLiveLocation` |

---

## 3. Detailed Schema Documentation

### A. `users/{userId}`
- **Document ID:** Firebase Auth UID (String)
- **Fields & Types:**
  - `id` (String) — Document identifier matching `userId`.
  - `fullName` (String) — Full name of the student.
  - `studentEmail` (String) — President University email (`*@student.president.ac.id`).
  - `currentMode` (Enum String) — `'BUYER'` or `'JASTIPER'`.
  - `defaultDropOff` (Enum String) — Drop-off point (`SBH`, `NBH`, `ELVIS`, `MONROE`).
  - `photoUrl` (String, Optional) — Profile picture URL (max 1024 chars).
  - `defaultJastipFee` (String, Optional) — Default jastip fee label.
  - `defaultJastipFeeAmount` (Integer, Optional) — Fee amount in IDR.
  - `hasQris` (Boolean, Optional) — Indicates if Jastiper has uploaded QRIS.
- **Subcollections:**
  - `/addresses/{addressId}`: `id`, `userId`, `label`, `recipientName`, `phoneNumber`, `fullAddress`, `landmark`, `latitude`, `longitude`, `isPrimary`, `updatedAt`.
  - `/fcm_tokens/{deviceId}`: `token`, `deviceId`, `platform` (`'android'`), `updatedAt`.

### B. `jastiper_qris/{jastiperId}`
- **Document ID:** Jastiper UID (String)
- **Fields & Types:**
  - `jastiperId` (String) — Owner Jastiper UID.
  - `qrisImageUrl` (String) — Cloudinary/Storage URL of payment QRIS.
  - `updatedAt` (Timestamp) — Last update time.
- **Subcollections:**
  - `/authorized_buyers/{buyerId}`: `buyerId`, `jastiperId`, `orderId`, `updatedAt`.

### C. `trips/{tripId}`
- **Document ID:** Trip ID string (e.g. `trip_...`)
- **Fields & Types:**
  - `id` (String) — Trip identifier.
  - `jastiperId` (String) — Jastiper UID managing the trip.
  - `jastiperName` (String) — Jastiper display name.
  - `destinationId` (String) — Destination identifier (e.g. `aeon`, `summarecon`).
  - `destinationName` (String) — Destination display name.
  - `status` (Enum String) — `EN_ROUTE`, `AT_DESTINATION`, `RETURNING`, `COMPLETED`, `CANCELLED`.
  - `maxOrders` (Integer) — Maximum order capacity.
  - `currentOrdersCount` (Integer) — Current accepted orders count.
  - `jastiperPhotoUrl` (String, Optional) — Jastiper avatar.

### D. `orders/{orderId}`
- **Document ID:** Order ID string (UUID or timestamp-based)
- **Fields & Types:**
  - `id` (String) — Order identifier.
  - `buyerId` (String) — Buyer UID.
  - `jastiperId` (String) — Jastiper UID.
  - `tripId` (String) — Associated trip ID.
  - `destinationName` (String) — Destination name.
  - `itemName` (String) — Requested item name.
  - `quantity` (Integer) — Item quantity.
  - `status` (Enum String) — `PENDING`, `ACCEPTED`, `SHOPPING`, `READY`, `COMPLETED`, `CANCELLED`, `REJECTED`.
  - `dropOffLocation` (String) — Drop-off location code.
  - `deliveryPoint` (String, Optional) — Detailed delivery note.
  - `deliveryAddress` (Map, Optional) — Snapshot of delivery address (`addressId`, `label`, `recipientName`, `phoneNumber`, `fullAddress`, `landmark`, `latitude`, `longitude`).
  - `jastipFeeAmount` (Integer, Optional) — Fee amount.
  - `actualProductPrice` (Integer, Optional) — Verified product price.
  - `totalPrice` (Integer, Optional) — Total price.
  - `isArchived` (Boolean) — Archive flag.
  - `handoverConfirmedByJastiper` (Boolean) — Jastiper handover confirmation.
  - `handoverConfirmedByBuyer` (Boolean) — Buyer handover confirmation.
  - `isConfirmedByBuyer` (Boolean) — Final receipt confirmation.
  - `receivedConfirmedBy` (String, Optional) — UID of confirming user.

### E. `conversations/{conversationId}`
- **Document ID:** Conversation ID string (composed of participant UIDs)
- **Fields & Types:**
  - `id` (String) — Conversation identifier.
  - `participantIds` (List<String>) — Exactly 2 UIDs.
  - `participantNames` (Map<String, String>) — UID to name mapping.
  - `participantPhotos` (Map<String, String>) — UID to photo URL mapping.
  - `latestMessage` (String) — Preview text of latest message.
  - `timestamp` (String) — Formatted time string.
  - `timestampEpoch` (Number) — Epoch milliseconds for sorting.
  - `unreadCounts` (Map<String, Int>) — Unread count per participant.
  - `orderContext` (String) — Context badge text.
  - `relatedOrderId` (String, Optional) — Associated order ID.
  - `activeCallId` (String, Optional) — Active voice call session ID.
- **Subcollections:**
  - `/messages/{messageId}`: `id`, `conversationId`, `senderId`, `receiverId`, `text`, `messageType` (`TEXT`, `IMAGE`, `CALL`), `status` (`UPLOADING`, `SENT`, `FAILED`), `createdAt`, `imageUrl`, `storagePath`.
  - `/calls/{callId}`: `callId`, `conversationId`, `callerId`, `calleeId`, `callerName`, `calleeName`, `status` (`OFFERING`, `RINGING`, `CONNECTED`, `REJECTED`, `ENDED`, `MISSED`, `BUSY`), `sdpOffer`, `sdpAnswer`, `durationSeconds`, `endReason`.
    - `/candidates/{candidateId}`: `id`, `senderId`, `sdpMid`, `sdpMLineIndex`, `sdp`, `createdAt`.

### F. `jastiper_locations/{userId}`
- **Document ID:** Jastiper UID (`userId`)
- **Fields & Types:**
  - `userId` (String) — Jastiper UID.
  - `displayName` (String) — Jastiper display name.
  - `latitude` (Number) — GPS Latitude.
  - `longitude` (Number) — GPS Longitude.
  - `isSharingLocation` (Boolean) — Active sharing toggle.
  - `tripId` (String, Optional) — Associated trip ID.
  - `accuracyMeters` (Number, Optional) — GPS accuracy radius.
  - `updatedAt` (Timestamp) — Server timestamp.

---

## 4. Entity Relationship Mapping & Cardinality

1. **User (Buyer/Jastiper) to UserAddress**: One-to-Many (`1 : N`)  
   - One user document has a subcollection of multiple delivery addresses.
2. **User (Jastiper) to JastiperTrip**: One-to-Many (`1 : N`)  
   - One Jastiper can create multiple shopping trips.
3. **JastiperTrip to JastipOrder**: One-to-Many (`1 : N`)  
   - One trip can contain multiple purchase orders.
4. **User (Buyer) to JastipOrder**: One-to-Many (`1 : N`)  
   - One buyer can place multiple orders across trips.
5. **User (Jastiper) to JastipOrder**: One-to-Many (`1 : N`)  
   - One Jastiper can fulfill multiple orders.
6. **JastipOrder to Conversation**: Many-to-One or One-to-One (`N : 1`)  
   - Orders reference a conversation via `relatedOrderId` or share participants.
7. **Conversation to ChatMessage**: One-to-Many (`1 : N`)  
   - One conversation contains multiple chat messages.
8. **Conversation to VoiceCallSession**: One-to-Many (`1 : N`)  
   - One conversation can have multiple historical voice call sessions.
9. **VoiceCallSession to WebRtcIceCandidate**: One-to-Many (`1 : N`)  
   - One call session contains ICE candidate signaling sub-documents.

---

## 5. Field Provenance

- **Proven from Source (High Confidence):** All fields documented above are strictly defined in Kotlin data classes (`User`, `JastipOrder`, `JastiperTrip`, `Conversation`, `ChatMessage`, `VoiceCallSession`, `JastiperLiveLocation`, `UserAddress`) and validated in `firestore.rules`.
- **Optional Fields:** `landmark`, `latitude`, `longitude` in addresses; `jastipFeeAmount`, `actualProductPrice`, `deliveryPoint` in orders; `photoUrl`, `defaultJastipFee` in users; `activeCallId` in conversations.
- **Unverified / External:** Payment gateway transaction logs (Stripe/Midtrans) are not stored in Firestore; JastipKu relies on manual QRIS transfer verification and in-app price confirmation between Buyer and Jastiper.

---

## 6. ISAD Academic Gaps & Recommendations

1. **Denormalized References:** Firestore relies on relational IDs (`buyerId`, `jastiperId`, `tripId`, `relatedOrderId`) rather than hard foreign key constraints. Referential integrity is strictly enforced at the application layer and via Firestore Security Rules (`exists(...)`, `get(...)`).
2. **Payment Entity:** There is no dedicated `payments` collection. Payment proof and QRIS image URLs are stored directly inside `jastiper_qris` and order actual price fields. For academic ERD presentation, a conceptual `Payment` entity linked to `Order` is recommended.
3. **Address Snapshot:** Orders store a point-in-time snapshot of `deliveryAddress` rather than a live pointer to `users/{userId}/addresses/{addressId}`, ensuring historical immutability if a user edits their address later.

---

## 7. Security Rules Compliance Audit
Firestore security rules (`firestore.rules`) enforce zero-trust rules matching the ERD entities:
- **Authentication:** All write operations require PresUniv student email (`*@student.president.ac.id`).
- **Ownership:** Users can only modify their own user document, addresses, FCM tokens, and location broadcasts.
- **Order Isolation:** Only participants (`buyerId` or `jastiperId`) can read/write orders.

---

## 8. ERD Entity → Firebase Collection Mapping Table

| ERD Entity Name | Firebase Collection Path | Document ID Scheme | Key Reference Fields |
| :--- | :--- | :--- | :--- |
| **User (Buyer / Jastiper)** | `users/{userId}` | Auth UID | None |
| **Address** | `users/{userId}/addresses/{addressId}` | UUID | `userId` |
| **Trip** | `trips/{tripId}` | Custom String ID | `jastiperId` |
| **Order** | `orders/{orderId}` | Custom String ID | `buyerId`, `jastiperId`, `tripId` |
| **Conversation** | `conversations/{conversationId}` | Custom String ID | `participantIds` |
| **Message** | `conversations/{conversationId}/messages/{messageId}` | Message ID | `conversationId`, `senderId` |
| **VoiceCall** | `conversations/{conversationId}/calls/{callId}` | Call ID | `conversationId`, `callerId`, `calleeId` |
| **JastiperLocation** | `jastiper_locations/{userId}` | Jastiper UID | `userId`, `tripId` |

---

## 9. Conceptual Mermaid ERD Draft

```mermaid
erDiagram
    USER {
        string id PK
        string fullName
        string studentEmail
        string currentMode
        string defaultDropOff
        string photoUrl
    }

    ADDRESS {
        string id PK
        string userId FK
        string label
        string recipientName
        string phoneNumber
        string fullAddress
        boolean isPrimary
    }

    TRIP {
        string id PK
        string jastiperId FK
        string destinationId
        string destinationName
        string status
        int maxOrders
        int currentOrdersCount
    }

    ORDER {
        string id PK
        string buyerId FK
        string jastiperId FK
        string tripId FK
        string itemName
        int quantity
        string status
        int totalPrice
        boolean isConfirmedByBuyer
    }

    CONVERSATION {
        string id PK
        string latestMessage
        string relatedOrderId FK
    }

    MESSAGE {
        string id PK
        string conversationId FK
        string senderId FK
        string text
        string messageType
    }

    VOICE_CALL {
        string callId PK
        string conversationId FK
        string callerId FK
        string calleeId FK
        string status
    }

    JASTIPER_LOCATION {
        string userId PK
        string tripId FK
        float latitude
        float longitude
        boolean isSharingLocation
    }

    USER ||--o{ ADDRESS : "has"
    USER ||--o{ TRIP : "jastiper creates"
    USER ||--o{ ORDER : "buyer places"
    USER ||--o{ ORDER : "jastiper fulfills"
    TRIP ||--o{ ORDER : "contains"
    ORDER ||--o| CONVERSATION : "associates with"
    CONVERSATION ||--o{ MESSAGE : "contains"
    CONVERSATION ||--o{ VOICE_CALL : "has"
    USER ||--o| JASTIPER_LOCATION : "broadcasts"
```

---
*End of Report. Findings based strictly on source code analysis of JastipKu v1.0. Final academic verification against live Firestore data console remains required.*
