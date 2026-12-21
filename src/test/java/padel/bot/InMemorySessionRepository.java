package padel.bot;

import padel.session.ChatSession;
import padel.storage.SessionRepository;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public final class InMemorySessionRepository implements SessionRepository {
    private final Map<Long, ChatSession> sessions = new HashMap<>();
    private int saves;

    @Override
    public Optional<ChatSession> find(long chatId) {
        return Optional.ofNullable(sessions.get(chatId));
    }

    @Override
    public void save(ChatSession session) {
        sessions.put(session.chatId(), session);
        saves++;
    }

    @Override
    public void delete(long chatId) {
        sessions.remove(chatId);
    }

    public int saves() {
        return saves;
    }
}
