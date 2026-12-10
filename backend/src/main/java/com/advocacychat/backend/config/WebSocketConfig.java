package com.advocacychat.backend.config;

import com.advocacychat.backend.response.JWTUserData;
import com.advocacychat.backend.service.AccessControlService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@RequiredArgsConstructor
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final TokenConfig tokenConfig;
    private final AccessControlService accessControlService;

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/build-chat")
                .addInterceptors(new JwtHandshakeInterceptor(tokenConfig))
                .setAllowedOriginPatterns("*")
                .withSockJS();
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topics");
        registry.setApplicationDestinationPrefixes("/advocacy-chat");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new ChannelInterceptor() {
            @Override
            public Message<?> preSend(Message<?> message, MessageChannel channel) {
                StompHeaderAccessor accessor =
                        MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
                if (accessor == null || accessor.getCommand() != StompCommand.SUBSCRIBE) {
                    return message;
                }

                Long chatId = extrairChatId(accessor.getDestination());
                if (chatId == null) {
                    return message;
                }

                JWTUserData usuario = accessor.getSessionAttributes() == null
                        ? null
                        : (JWTUserData) accessor.getSessionAttributes().get("user");
                accessControlService.requireChatAccess(usuario, chatId);
                return message;
            }
        });
    }

    private Long extrairChatId(String destination) {
        if (destination == null || !destination.startsWith("/topics/chat/")) {
            return null;
        }

        try {
            return Long.parseLong(destination.substring("/topics/chat/".length()));
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
