package com.revibe.backend.application.service.chat;

import com.revibe.backend.application.ports.input.chat.ChatMessagePage;
import com.revibe.backend.application.ports.input.chat.GetChatMessagesQuery;
import com.revibe.backend.application.ports.input.chat.GetChatMessagesUseCase;
import com.revibe.backend.application.ports.output.chat.ChatMessageRepositoryPort;
import com.revibe.backend.domain.exception.InvalidChatMessageException;
import com.revibe.backend.domain.model.ChatMessage;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GetChatMessagesService implements GetChatMessagesUseCase {

    private final ChatAccessChecker accessChecker;
    private final ChatMessageRepositoryPort messageRepository;
    private final int defaultPageSize;
    private final int maxPageSize;

    public GetChatMessagesService(ChatAccessChecker accessChecker, ChatMessageRepositoryPort messageRepository,
            @Value("${revibe.chat.page-size-default}")
            int defaultPageSize,
            @Value("${revibe.chat.page-size-max}")
            int maxPageSize) {
        this.accessChecker = accessChecker;
        this.messageRepository = messageRepository;
        this.defaultPageSize = defaultPageSize;
        this.maxPageSize = maxPageSize;
    }

    @Override
    @Transactional(readOnly = true)
    public ChatMessagePage getMessages(GetChatMessagesQuery query) {
        if (query.before() != null && query.after() != null) {
            throw new InvalidChatMessageException("before", "No se puede usar before y after a la vez");
        }
        int limit = resolveLimit(query.limit());

        accessChecker.check(query.eventId(), query.userId());

        // Se pide uno de más: si llega, hay más páginas y se quita
        List<ChatMessage> rows;
        if (query.before() != null) {
            rows = messageRepository.findBefore(query.eventId(), query.before(), limit + 1);
        } else if (query.after() != null) {
            rows = messageRepository.findAfter(query.eventId(), query.after(), limit + 1);
        } else {
            rows = messageRepository.findLatest(query.eventId(), limit + 1);
        }

        boolean hasMore = rows.size() > limit;
        List<ChatMessage> messages = hasMore ? rows.subList(0, limit) : rows;
        return new ChatMessagePage(List.copyOf(messages), hasMore);
    }

    /** Sin limit, el tamaño por defecto; por encima del máximo, el máximo. */
    private int resolveLimit(Integer limit) {
        if (limit == null) {
            return defaultPageSize;
        }
        if (limit < 1) {
            throw new InvalidChatMessageException("limit", "Mínimo 1");
        }
        return Math.min(limit, maxPageSize);
    }
}
