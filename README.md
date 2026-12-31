# Teamviewer — WebRTC demo

A two-person browser demo for video calls and screen sharing. V2 uses React for the interface and Spring Boot for room-scoped signaling. WebRTC media is sent directly between browsers; the server only relays session descriptions and ICE candidates.

## Requirements

- Java 21 or newer
- Maven 3.9+
- Node.js 22 or newer and npm

## Run in development

Start the Spring Boot signaling server:

```sh
mvn spring-boot:run
```

In another terminal, install frontend dependencies and start Vite:

```sh
cd client
npm install
npm run dev
```

Open the Vite URL shown in the terminal (normally <http://127.0.0.1:5173>) in two browser windows. Enter the same room code in both windows and choose **Start video** or **Share screen**. Or create a room and use **Copy invite link** to share it.

To build the React app into Spring Boot's static resources and run the packaged app:

```sh
cd client
npm install
npm run build
cd ..
mvn package
java -jar target/teamviewer-2.0.0.jar
```

Open <http://localhost:8080> in two browser windows. Camera, microphone, and display capture require permission. These browser APIs require a secure context: `localhost` is supported for local development; hosted use requires HTTPS/WSS. Set `ALLOWED_ORIGINS` to the frontend origin when deploying.

## V1 → V2 comparison

| Area | V1 | V2 |
| --- | --- | --- |
| Backend | Java EE 7 WAR, Java 7 source target, JSF/Facelets, PrimeFaces, and an application server | Spring Boot 4, Java 21+, embedded HTTP/WebSocket server |
| Frontend | Two separate XHTML pages with inline styles and duplicated scripts | React 19 single-page UI, Vite development server, and separate responsive CSS |
| Signaling | Every connected socket received every other socket's messages; no room boundary or participant limit | Room-code scoped WebSocket relay, two participants per room, validated signaling message types, and bounded payloads |
| WebRTC flow | Legacy callback APIs, fixed startup delays, and weak offer/candidate handling | Promise-based WebRTC APIs, explicit session setup, queued early ICE candidates, and camera/screen-share controls |
| Setup | Maven build and compatible Java EE server required | Spring Boot for the backend; Vite for frontend development and production assets |
| Deployment | Container-specific WAR | Self-contained Spring Boot JAR, suitable for deployment behind HTTPS/WSS |

## V2 scope and limitations

- This is a demo, not a production remote-support product. Room codes are not authentication; there is no user identity, moderation, persistence, or access control.
- Media is peer-to-peer. The signaling service forwards only WebRTC negotiation data to the other participant in the same room.
- A public STUN server is configured, but no TURN relay is included, so peers behind restrictive networks may fail to connect.
- There is no recording, chat, or multi-party conferencing. Hosted use should configure HTTPS, an explicit `ALLOWED_ORIGINS` value, and a TURN service.

## Project layout

```text
src/main/java/                 Spring Boot application and WebSocket signaling
client/src/                    React UI and WebRTC client
client/vite.config.js          Development proxy and production asset output
```
