import { useEffect, useRef, useState } from "react";

const ROOM_PATTERN = /^[a-zA-Z0-9-]{4,32}$/;
const ICE_SERVERS = [{ urls: "stun:stun.l.google.com:19302" }];

function getInitialRoom() {
  const room = new URLSearchParams(window.location.search).get("room");
  return room && ROOM_PATTERN.test(room) ? room : "";
}

function makeRoomCode() {
  return crypto.randomUUID().replaceAll("-", "").slice(0, 8);
}

export default function App() {
  const [room, setRoom] = useState(getInitialRoom);
  const [status, setStatus] = useState("Choose a room to get started");
  const [error, setError] = useState("");
  const [inCall, setInCall] = useState(false);
  const [sharingScreen, setSharingScreen] = useState(false);
  const [remoteReady, setRemoteReady] = useState(false);
  const localVideo = useRef(null);
  const remoteVideo = useRef(null);
  const socket = useRef(null);
  const peer = useRef(null);
  const localStream = useRef(null);
  const pendingCandidates = useRef([]);

  useEffect(() => {
    if (localVideo.current) localVideo.current.srcObject = localStream.current;
  }, [inCall]);

  function updateRoom(value) {
    setRoom(value);
    setError("");
    const url = new URL(window.location.href);
    if (value) url.searchParams.set("room", value);
    else url.searchParams.delete("room");
    window.history.replaceState({}, "", url);
  }

  function sendSignal(type, data) {
    if (socket.current?.readyState === WebSocket.OPEN) {
      socket.current.send(JSON.stringify({ type, data }));
    }
  }

  function createPeerConnection() {
    const connection = new RTCPeerConnection({ iceServers: ICE_SERVERS });
    peer.current = connection;
    localStream.current?.getTracks().forEach((track) => {
      connection.addTrack(track, localStream.current);
    });
    connection.onicecandidate = ({ candidate }) => {
      if (candidate) sendSignal("candidate", candidate.toJSON());
    };
    connection.ontrack = ({ streams }) => {
      if (remoteVideo.current && streams[0]) {
        remoteVideo.current.srcObject = streams[0];
        setRemoteReady(true);
      }
    };
    connection.onconnectionstatechange = () => {
      if (connection.connectionState === "connected") {
        setStatus("Connected");
      } else if (connection.connectionState === "failed") {
        setStatus("Connection failed — this network may need a TURN relay");
      }
    };
    return connection;
  }

  async function handleSignal(message) {
    if (message.type === "room-ready") {
      setStatus(message.peerCount === 1 ? "Waiting for someone to join…" : "Connecting…");
      return;
    }
    if (message.type === "peer-joined") {
      setStatus("Connecting…");
      const connection = peer.current ?? createPeerConnection();
      const offer = await connection.createOffer();
      await connection.setLocalDescription(offer);
      sendSignal("offer", connection.localDescription);
      return;
    }
    if (message.type === "peer-left") {
      peer.current?.close();
      peer.current = null;
      pendingCandidates.current = [];
      if (remoteVideo.current) remoteVideo.current.srcObject = null;
      setRemoteReady(false);
      setStatus("Your guest left — waiting for someone else…");
      return;
    }

    const connection = peer.current ?? createPeerConnection();
    if (message.type === "offer") {
      await connection.setRemoteDescription(message.data);
      for (const candidate of pendingCandidates.current) {
        await connection.addIceCandidate(candidate);
      }
      pendingCandidates.current = [];
      const answer = await connection.createAnswer();
      await connection.setLocalDescription(answer);
      sendSignal("answer", connection.localDescription);
    } else if (message.type === "answer") {
      await connection.setRemoteDescription(message.data);
      for (const candidate of pendingCandidates.current) {
        await connection.addIceCandidate(candidate);
      }
      pendingCandidates.current = [];
    } else if (message.type === "candidate") {
      const candidate = new RTCIceCandidate(message.data);
      if (connection.remoteDescription) {
        await connection.addIceCandidate(candidate);
      } else {
        pendingCandidates.current.push(candidate);
      }
    }
  }

  function leaveCall() {
    socket.current?.close();
    socket.current = null;
    peer.current?.close();
    peer.current = null;
    localStream.current?.getTracks().forEach((track) => track.stop());
    localStream.current = null;
    pendingCandidates.current = [];
    if (localVideo.current) localVideo.current.srcObject = null;
    if (remoteVideo.current) remoteVideo.current.srcObject = null;
    setInCall(false);
    setSharingScreen(false);
    setRemoteReady(false);
    setStatus("Call ended");
  }

  async function startCall(mode) {
    setError("");
    if (!ROOM_PATTERN.test(room)) {
      setError("Enter a room code using 4–32 letters, numbers, or hyphens.");
      return;
    }

    try {
      setStatus(mode === "screen" ? "Requesting screen access…" : "Requesting camera access…");
      const stream =
        mode === "screen"
          ? await navigator.mediaDevices.getDisplayMedia({ video: true, audio: true })
          : await navigator.mediaDevices.getUserMedia({ video: true, audio: true });

      localStream.current = stream;
      setSharingScreen(mode === "screen");
      setInCall(true);
      const protocol = window.location.protocol === "https:" ? "wss:" : "ws:";
      const connection = new WebSocket(
        `${protocol}//${window.location.host}/signal?room=${encodeURIComponent(room)}`,
      );
      socket.current = connection;
      setStatus("Joining room…");

      connection.onopen = () => {
        createPeerConnection();
      };
      connection.onmessage = async (event) => {
        try {
          await handleSignal(JSON.parse(event.data));
        } catch {
          setError("Could not negotiate the WebRTC connection. Please leave and try again.");
          setStatus("Connection setup failed");
        }
      };
      connection.onerror = () => setError("Could not reach the signaling server.");
      connection.onclose = (event) => {
        if (socket.current !== connection) return;
        if (event.code === 1013) {
          setError("This room already has two participants.");
          leaveCall();
        } else if (event.code !== 1000) {
          setError("The signaling connection was closed.");
          setStatus("Disconnected");
        }
      };
    } catch (captureError) {
      localStream.current?.getTracks().forEach((track) => track.stop());
      localStream.current = null;
      setInCall(false);
      setError(
        captureError.name === "NotAllowedError"
          ? "Access was not granted. Allow capture in your browser and try again."
          : `Could not start capture: ${captureError.message}`,
      );
      setStatus("Ready when you are");
    }
  }

  async function copyInvite() {
    if (!ROOM_PATTERN.test(room)) {
      setError("Create or enter a valid room code first.");
      return;
    }
    const invite = new URL(window.location.href);
    invite.searchParams.set("room", room);
    try {
      await navigator.clipboard.writeText(invite.toString());
      setStatus("Invite link copied");
      setError("");
    } catch {
      setError("Clipboard access is unavailable. Copy the room code from the field instead.");
    }
  }

  return (
    <main className="shell">
      <header className="topbar">
        <a className="brand" href="/" aria-label="Teamviewer home">
          <span className="brand-mark" aria-hidden="true">
            T
          </span>
          <span>teamviewer</span>
          <span className="brand-tag">WEBRTC DEMO</span>
        </a>
        <span className="topbar-note">Peer-to-peer media. Simple signaling.</span>
      </header>

      <section className="intro">
        <div className="eyebrow"><span /> LIVE COMMUNICATION, MADE SIMPLE</div>
        <h1>Meet face to face.<br /><span>Share what matters.</span></h1>
        <p>Start a video call or bring a screen into the conversation. No account needed.</p>
      </section>

      <section className={`call-layout${inCall ? " active" : ""}`} aria-label="WebRTC call">
        <div className="stage">
          <div className={`video-tile remote-tile${remoteReady ? " has-video" : ""}`}>
            <video ref={remoteVideo} autoPlay playsInline />
            {!remoteReady && (
              <div className="video-placeholder">
                <div className="avatar remote-avatar">G</div>
                <strong>Guest</strong>
                <span>{inCall ? "Waiting for your guest" : "Your guest will appear here"}</span>
              </div>
            )}
            <span className="video-label"><span className="label-dot" /> GUEST</span>
          </div>
          <div className={`video-tile local-tile${inCall ? " has-video" : ""}`}>
            <video ref={localVideo} autoPlay playsInline muted />
            {!inCall && (
              <div className="video-placeholder">
                <div className="avatar local-avatar">Y</div>
                <strong>You</strong>
                <span>Your camera preview appears here</span>
              </div>
            )}
            <span className="video-label"><span className="label-dot" /> YOU</span>
          </div>
          <div className="stage-status" aria-live="polite">
            <span className={inCall ? "status-pulse" : "status-dot"} />
            {status}
          </div>
        </div>

        <aside className="control-panel">
          <div className="panel-heading">
            <div className="eyebrow">YOUR SESSION</div>
            <h2>{inCall ? (sharingScreen ? "Screen share" : "Video call") : "Ready to connect?"}</h2>
            <p>{inCall ? "Share this room with one other person." : "Choose a room, then pick how you want to meet."}</p>
          </div>

          <label className="field-label" htmlFor="room-code">ROOM CODE</label>
          <div className="room-input">
            <input
              id="room-code"
              value={room}
              onChange={(event) => updateRoom(event.target.value.trim())}
              placeholder="e.g. blue-sky-42"
              disabled={inCall}
              maxLength={32}
              autoComplete="off"
              spellCheck="false"
            />
            <button className="icon-button" type="button" onClick={() => updateRoom(makeRoomCode())} disabled={inCall} aria-label="Create a room code">
              ↻
            </button>
          </div>
          <button className="invite-button" type="button" onClick={copyInvite} disabled={inCall}>
            <span aria-hidden="true">↗</span> Copy invite link
          </button>

          <div className="panel-divider" />
          {inCall ? (
            <button className="leave-button" type="button" onClick={leaveCall}>
              <span aria-hidden="true">■</span> Leave call
            </button>
          ) : (
            <div className="start-actions">
              <button className="primary-button" type="button" onClick={() => startCall("camera")}>
                <span aria-hidden="true">◉</span> Start video
              </button>
              <button className="secondary-button" type="button" onClick={() => startCall("screen")}>
                <span aria-hidden="true">▣</span> Share screen
              </button>
            </div>
          )}
          {error && <p className="error-message" role="alert">{error}</p>}
          <p className="privacy-note"><span aria-hidden="true">◇</span> Your media is sent directly between browsers.</p>
        </aside>
      </section>

      <footer className="footer">
        <span>Built on WebRTC</span>
        <span className="footer-separator">·</span>
        <span>No recording. No accounts. Just a demo.</span>
      </footer>
    </main>
  );
}
