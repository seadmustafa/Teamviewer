package com.seadmustafa.teamviewer.signaling;

import java.util.Map;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

public class RoomHandshakeInterceptor implements HandshakeInterceptor {
    private static final String ROOM_ATTRIBUTE = "room";
    private static final Pattern ROOM_CODE = Pattern.compile("[A-Za-z0-9-]{4,32}");

    @Override
    public boolean beforeHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler handler,
            Map<String, Object> attributes) {
        String room = UriComponentsBuilder.fromUri(request.getURI())
                .build()
                .getQueryParams()
                .getFirst(ROOM_ATTRIBUTE);
        if (room == null || !ROOM_CODE.matcher(room).matches()) {
            response.setStatusCode(HttpStatus.BAD_REQUEST);
            return false;
        }
        attributes.put(ROOM_ATTRIBUTE, room);
        return true;
    }

    @Override
    public void afterHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler handler,
            Exception exception) {
    }
}
