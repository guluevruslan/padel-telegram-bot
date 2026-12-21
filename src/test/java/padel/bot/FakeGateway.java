package padel.bot;

import java.util.ArrayList;
import java.util.List;

public final class FakeGateway implements BotGateway {
    public record Sent(long chatId, Screen screen) {
    }

    public record Edited(long chatId, int messageId, Screen screen) {
    }

    public record Answered(String callbackId, String text) {
    }

    public record Photo(long chatId, byte[] png, Screen caption) {
    }

    private final List<Sent> sent = new ArrayList<>();
    private final List<Edited> edited = new ArrayList<>();
    private final List<Answered> answered = new ArrayList<>();
    private final List<Photo> photos = new ArrayList<>();
    private final List<Screen> shown = new ArrayList<>();
    private boolean photoResult;

    @Override
    public void send(long chatId, Screen screen) {
        sent.add(new Sent(chatId, screen));
        shown.add(screen);
    }

    @Override
    public void edit(long chatId, int messageId, Screen screen) {
        if (screen.forceReply()) {
            throw new IllegalArgumentException("forceReply screen must not edit a message");
        }
        edited.add(new Edited(chatId, messageId, screen));
        shown.add(screen);
    }

    @Override
    public void answer(String callbackId, String text) {
        answered.add(new Answered(callbackId, text));
    }

    @Override
    public boolean sendPhoto(long chatId, byte[] png, Screen caption) {
        photos.add(new Photo(chatId, png, caption));
        if (photoResult) {
            shown.add(caption);
        }
        return photoResult;
    }

    public void photoSucceeds() {
        photoResult = true;
    }

    public List<Sent> sent() {
        return List.copyOf(sent);
    }

    public List<Edited> edited() {
        return List.copyOf(edited);
    }

    public List<Answered> answered() {
        return List.copyOf(answered);
    }

    public List<Photo> photos() {
        return List.copyOf(photos);
    }

    public Screen lastScreen() {
        return shown.get(shown.size() - 1);
    }

    public List<String> answers() {
        return answered.stream().map(Answered::text).toList();
    }
}
