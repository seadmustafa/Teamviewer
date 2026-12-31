# Teamviewer · WebRTC demo

**Meet face to face. Share what matters.**

A small, two-person browser demo for video calls and screen sharing. V2 pairs a React interface with a Spring Boot signaling service: browsers exchange WebRTC negotiation messages through a room-scoped WebSocket, then send media directly to each other.

[![Java](https://img.shields.io/badge/Java-21%2B-ED8B00?logo=openjdk&logoColor=white)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2.1-6DB33F?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![React](https://img.shields.io/badge/React-19-149ECA?logo=react&logoColor=white)](https://react.dev/)
[![Vite](https://img.shields.io/badge/Vite-8-646CFF?logo=vite&logoColor=white)](https://vite.dev/)
[![WebRTC](https://img.shields.io/badge/WebRTC-peer--to--peer-333333?logo=webrtc&logoColor=white)](https://webrtc.org/)
[![WebSocket](https://img.shields.io/badge/WebSocket-signaling-4353FF)](https://developer.mozilla.org/en-US/docs/Web/API/WebSocket)
[![Maven](https://img.shields.io/badge/Maven-build-C71A36?logo=apachemaven&logoColor=white)](https://maven.apache.org/)

[Explore the app](#the-experience) · [Architecture](#architecture) · [V1 vs V2](#v1--v2) · [Get started](#get-started)

> **Demo, not a production remote-support product.** Room codes are not authentication, and a public STUN server is configured without a TURN relay. See [limitations](#scope--limitations) before deploying.

## About

Teamviewer explores real-time communication in the browser without accounts or an application-server installation. Create or enter a room code, share an invite link, and start a camera call or screen share with one other participant. The UI shows local and guest video, connection status, and a control to leave the call.

### The experience

**Desktop · session ready**

![V2 desktop interface showing the guest and local video placeholders and room controls](images/v2-desktop.png)

<details>
<summary><strong>See the responsive mobile layout</strong></summary>
<br>
<img src="images/v2-mobile.png" alt="V2 mobile interface with stacked video stage and room controls" width="390">
</details>

Screenshots show the initial state of the V2 app; no camera feed or active call is simulated.

## Technologies used

| Layer | Technology | Role |
| --- | --- | --- |
| Interface | React 19, JavaScript, CSS | Responsive session controls and video UI |
| Frontend tooling | Vite 8, npm | Development server, proxy and production assets |
| Real-time media | WebRTC, browser media capture APIs, STUN | Capture, peer negotiation and direct media transport |
| Signaling | WebSocket, Spring Boot 4 | Room-scoped exchange of offers, answers and ICE candidates |
| Runtime & build | Java 21+, Maven | Backend runtime, tests and executable JAR |

## Architecture

```mermaid
flowchart LR
    A["Browser A<br/>React + WebRTC"]
    B["Browser B<br/>React + WebRTC"]
    S["Spring Boot<br/>WebSocket signaling"]
    STUN["Public STUN server"]
    A <-->|"Offers, answers, ICE<br/>via room-scoped WebSocket"| S
    S <-->|"Offers, answers, ICE<br/>via room-scoped WebSocket"| B
    A <-->|"Direct peer-to-peer media"| B
    A -. "ICE discovery" .-> STUN
    B -. "ICE discovery" .-> STUN
```

The signaling server relays negotiation data, not video or audio. A room accepts at most two participants; the server validates signal types and limits message size. The frontend uses a public STUN server to help discover network paths, but has no TURN relay fallback.

### A session at a glance

```mermaid
sequenceDiagram
    participant A as Browser A
    participant S as Signaling server
    participant B as Browser B
    A->>S: Join room
    B->>S: Join same room
    S-->>A: Peer joined
    A->>S: Offer
    S->>B: Offer
    B->>S: Answer
    S->>A: Answer
    A->>S: ICE candidates
    S->>B: ICE candidates
    B->>S: ICE candidates
    S->>A: ICE candidates
    A-->>B: Direct WebRTC media when connected
    B-->>A: Direct WebRTC media when connected
```

## V1 → V2

| | V1 · Java EE demo | V2 · Modernized demo |
| :--- | :--- | :--- |
| **Experience** | Separate camera and screen-sharing pages | One responsive interface with room and session controls |
| **Frontend** | JSF/Facelets, PrimeFaces, XHTML and page scripts | React 19, Vite and separate CSS |
| **Backend** | Java EE 7 WebSocket endpoint; Java 7 source target | Spring Boot 4 WebSocket service; Java 21+ |
| **Signaling** | Broadcast to connected sockets without room boundaries | Room-scoped relay, two-person limit, validated message types and bounded payloads |
| **WebRTC** | Callback-style APIs and fixed startup delays | Promise-based negotiation and queued early ICE candidates |
| **Getting started** | Maven WAR and a compatible Java EE application server | Spring Boot server and Vite frontend; executable JAR for packaging |
| **Deployment** | Application-server-specific WAR | Self-contained JAR; deploy behind HTTPS/WSS |

V1 screenshots remain in the [`images/`](images/) directory for historical reference.

## Get started

### Prerequisites

- Java 21 or newer
- Maven 3.9+
- Node.js 22.12 or newer and npm
- A browser with WebRTC and camera, microphone or screen-capture support

### Development

Start the signaling server:

```sh
mvn spring-boot:run
```

In another terminal, start the frontend:

```sh
cd client
npm ci
npm run dev
```

Open the Vite URL (normally <http://127.0.0.1:5173>) in two browser windows. Create or enter the same room code in both, or share it using **Copy invite link**. Choose **Start video** or **Share screen** and grant the requested permissions.

### Build and run the JAR

Build the frontend first so its assets are included in the Spring Boot package:

```sh
cd client
npm ci
npm run build
cd ..
mvn package
java -jar target/teamviewer-2.0.0.jar
```

Open <http://localhost:8080> in two browser windows. Set `PORT` to change the server port and `ALLOWED_ORIGINS` to a comma-separated list of permitted frontend origins when deploying.

## Scope & limitations

- **Privacy and access:** Room codes are not authentication. There is no user identity, moderation, persistence or access control.
- **Network connectivity:** Media is peer-to-peer; restrictive networks may prevent a connection because no TURN service is included.
- **Secure contexts:** Camera, microphone and screen capture require browser permission and a secure context. `localhost` works for local development; hosted use requires HTTPS/WSS.
- **Product scope:** There is no recording, chat or multi-party conferencing. Production use requires additional security, deployment and operational work, including explicit allowed origins and a TURN service.

## Project layout

```text
client/src/                    React UI and WebRTC client
client/vite.config.js          Development proxy and production asset output
src/main/java/                 Spring Boot application and WebSocket signaling
src/test/java/                 Signaling tests
images/                        V2 screenshots and legacy V1 screenshots
```
