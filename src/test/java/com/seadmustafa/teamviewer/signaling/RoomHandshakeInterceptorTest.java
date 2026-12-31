package com.seadmustafa.teamviewer.signaling;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.util.HashMap;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;

class RoomHandshakeInterceptorTest {
    private final RoomHandshakeInterceptor interceptor = new RoomHandshakeInterceptor();

    @Test
    void acceptsValidRoomCodeAndStoresItForTheSession() throws Exception {
        var request = requestFor("http://localhost/signal?room=blue-sky-42");
        var response = mock(ServerHttpResponse.class);
        var attributes = new HashMap<String, Object>();

        boolean accepted = interceptor.beforeHandshake(request, response, null, attributes);

        assertThat(accepted).isTrue();
        assertThat(attributes).containsEntry("room", "blue-sky-42");
    }

    @Test
    void rejectsMissingOrInvalidRoomCode() throws Exception {
        var response = mock(ServerHttpResponse.class);
        var attributes = new HashMap<String, Object>();

        boolean missingRoomAccepted = interceptor.beforeHandshake(
                requestFor("http://localhost/signal"), response, null, attributes);
        boolean invalidRoomAccepted = interceptor.beforeHandshake(
                requestFor("http://localhost/signal?room=bad%2Froom"),
                response,
                null,
                attributes);

        assertThat(missingRoomAccepted).isFalse();
        assertThat(invalidRoomAccepted).isFalse();
        verify(response, times(2)).setStatusCode(HttpStatus.BAD_REQUEST);
        assertThat(attributes).doesNotContainKey("room");
    }

    private ServerHttpRequest requestFor(String uri) {
        ServerHttpRequest request = mock(ServerHttpRequest.class);
        when(request.getURI()).thenReturn(URI.create(uri));
        return request;
    }
}
