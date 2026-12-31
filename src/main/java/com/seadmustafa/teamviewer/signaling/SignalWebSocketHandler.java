package com.seadmustafa.teamviewer.signaling;

import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

@Component
public class SignalWebSocketHandler extends TextWebSocketHandler {
    private static final int ROOM_CAPACITY = 2;
    private static final int MAX_SIGNAL_LENGTH = 64 * 1024;
    private static final Set<String> SIGNAL_TYPES = Set.of("offer", "answer", "candidate");

    private final Map<String, Set<WebSocketSession>> rooms = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper;

    public SignalWebSocketHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws IOException {
        Object roomAttribute = session.getAttributes().get("room");
        if (!(roomAttribute instanceof String room)) {
            session.close(CloseStatus.BAD_DATA);
            return;
        }

        AtomicBoolean accepted = new AtomicBoolean(false);
        Set<WebSocketSession> participants = rooms.compute(room, (key, current) -> {
            Set<WebSocketSession> roomParticipants = current == null ? new HashSet<>() : current;
            synchronized (roomParticipants) {
                if (roomParticipants.size() < ROOM_CAPACITY) {
                    accepted.set(roomParticipants.add(session));
                }
            }
            return roomParticipants;
        });

        if (!accepted.get()) {
            session.close(new CloseStatus(1013, "Room is full"));
            return;
        }

        List<WebSocketSession> others;
        int participantCount;
        synchronized (participants) {
            participantCount = participants.size();
            others = participants.stream().filter(peer -> peer != session).toList();
        }
        sendJson(session, Map.of("type", "room-ready", "peerCount", participantCount));
        if (participantCount == ROOM_CAPACITY) {
            for (WebSocketSession participant : others) {
                sendJson(participant, Map.of("type", "peer-joined"));
            }
        }
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws IOException {
        if (message.getPayloadLength() > MAX_SIGNAL_LENGTH) {
            session.close(CloseStatus.TOO_BIG_TO_PROCESS);
            return;
        }
        JsonNode signal;
        try {
            signal = objectMapper.readTree(message.getPayload());
        } catch (JacksonException exception) {
            session.close(CloseStatus.BAD_DATA);
            return;
        }
        if (signal == null
                || !signal.path("type").isTextual()
                || !SIGNAL_TYPES.contains(signal.path("type").asText())
                || !signal.path("data").isObject()) {
            session.close(CloseStatus.BAD_DATA);
            return;
        }

        Object roomAttribute = session.getAttributes().get("room");
        if (!(roomAttribute instanceof String room)) {
            session.close(CloseStatus.BAD_DATA);
            return;
        }
        Set<WebSocketSession> participants = rooms.get(room);
        if (participants == null) return;

        List<WebSocketSession> recipients;
        synchronized (participants) {
            recipients = participants.stream().filter(peer -> peer != session).toList();
        }
        for (WebSocketSession recipient : recipients) {
            sendText(recipient, message);
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        Object roomAttribute = session.getAttributes().get("room");
        if (!(roomAttribute instanceof String room)) return;

        AtomicReference<List<WebSocketSession>> remaining = new AtomicReference<>(List.of());
        rooms.computeIfPresent(room, (key, participants) -> {
            synchronized (participants) {
                if (participants.remove(session)) {
                    remaining.set(List.copyOf(participants));
                }
                return participants.isEmpty() ? null : participants;
            }
        });
        for (WebSocketSession participant : remaining.get()) {
            sendJson(participant, Map.of("type", "peer-left"));
        }
    }

    private void sendJson(WebSocketSession session, Object message) {
        try {
            sendText(session, new TextMessage(objectMapper.writeValueAsString(message)));
        } catch (JacksonException exception) {
            closeQuietly(session);
        }
    }

    private void sendText(WebSocketSession session, TextMessage message) {
        try {
            synchronized (session) {
                if (session.isOpen()) session.sendMessage(message);
            }
        } catch (IOException exception) {
            closeQuietly(session);
        }
    }

    private void closeQuietly(WebSocketSession session) {
        try {
            if (session.isOpen()) session.close(CloseStatus.SERVER_ERROR);
        } catch (IOException ignored) {
            // The transport is already unavailable.
        }
    }
}
