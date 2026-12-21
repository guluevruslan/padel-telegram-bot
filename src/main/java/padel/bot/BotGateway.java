package padel.bot;

public interface BotGateway {
    void send(long chatId, Screen screen);

    void edit(long chatId, int messageId, Screen screen);

    void answer(String callbackId, String text);

    boolean sendPhoto(long chatId, byte[] png, Screen caption);
}
