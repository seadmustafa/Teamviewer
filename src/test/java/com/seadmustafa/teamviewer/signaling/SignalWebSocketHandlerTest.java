package com.seadmustafa.teamviewer.signaling;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.json.JsonMapper;

class SignalWebSocketHandlerTest {
    private final SignalWebSocketHandler handler = new SignalWebSocketHandler(JsonMapper.builder().build());

    @Test
    void relaysSignalsOnlyToTheOtherParticipantInTheSameRoom() throws Exception {
        WebSocketSession first = session("first", "room-a");
        WebSocketSession second = session("second", "room-a");
        WebSocketSession unrelated = session("unrelated", "room-b");
        handler.afterConnectionEstablished(first);
        handler.afterConnectionEstablished(second);
        handler.afterConnectionEstablished(unrelated);
        clearInvocations(first, second, unrelated);

        handler.handleMessage(first, new TextMessage("{\"type\":\"offer\",\"data\":{\"sdp\":\"test\"}}"));

        verify(second).sendMessage(any(TextMessage.class));
        verify(unrelated, never()).sendMessage(any(TextMessage.class));
    }

    @Test
    void refusesAThirdParticipantInARoom() throws Exception {
        WebSocketSession first = session("first", "room-c");
        WebSocketSession second = session("second", "room-c");
        WebSocketSession third = session("third", "room-c");
        handler.afterConnectionEstablished(first);
        handler.afterConnectionEstablished(second);
        clearInvocations(first, second);

        handler.afterConnectionEstablished(third);
        handler.afterConnectionClosed(third, CloseStatus.NORMAL);

        verify(third).close(argThat(status -> status.getCode() == 1013));
        verify(first, never()).sendMessage(any(TextMessage.class));
        verify(second, never()).sendMessage(any(TextMessage.class));
    }

    private WebSocketSession session(String id, String room) {
        WebSocketSession session = mock(WebSocketSession.class);
        when(session.getId()).thenReturn(id);
        when(session.getAttributes()).thenReturn(Map.of("room", room));
        when(session.isOpen()).thenReturn(true);
        return session;
    }
}
