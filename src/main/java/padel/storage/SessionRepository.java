package padel.storage;

import padel.session.ChatSession;

import java.util.Optional;

public interface SessionRepository {
    Optional<ChatSession> find(long chatId);

    void save(ChatSession session);

    void delete(long chatId);
}
