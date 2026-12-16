package util;

import jakarta.servlet.AsyncContext;
import jakarta.servlet.AsyncEvent;
import jakarta.servlet.AsyncListener;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import model.User;

/** Sends inbox change signals. The authenticated summary endpoint supplies the content. */
public final class NotificationStream {
    private static final int MAX_STREAMS_PER_USER = 8;
    private static final Set<Client> clients = new HashSet<>();

    private NotificationStream() { }

    public static void open(HttpServletRequest request, HttpServletResponse response, int userId)
            throws IOException {
        Client client;
        synchronized (clients) {
            if (clients.stream().filter(open -> open.userId == userId).count() >= MAX_STREAMS_PER_USER) {
                response.sendError(429);
                return;
            }
            response.setContentType("text/event-stream;charset=UTF-8");
            response.setHeader("X-Accel-Buffering", "no");
            HttpSession session = request.getSession(false);
            AsyncContext context = request.startAsync(request, response);
            context.setTimeout(5 * 60 * 1000L);
            client = new Client(context, session, userId);
            context.addListener(client);
            clients.add(client);
        }
        client.send(true);
    }

    public static void changed(Set<Integer> userIds) {
        if (userIds.isEmpty()) return;
        for (Client client : snapshot()) {
            if (userIds.contains(client.userId)) client.send(true);
        }
    }

    public static void heartbeat() {
        for (Client client : snapshot()) client.send(false);
    }

    public static void closeAll() {
        for (Client client : snapshot()) client.close();
    }

    private static List<Client> snapshot() {
        synchronized (clients) {
            return List.copyOf(clients);
        }
    }

    private static final class Client implements AsyncListener {
        private final AsyncContext context;
        private final HttpSession session;
        private final int userId;

        private Client(AsyncContext context, HttpSession session, int userId) {
            this.context = context;
            this.session = session;
            this.userId = userId;
        }

        private void send(boolean changed) {
            try {
                context.start(() -> write(changed));
            } catch (IllegalStateException closed) {
                close();
            }
        }

        private synchronized void write(boolean changed) {
            try {
                Object loggedUser = session.getAttribute("loggedUser");
                if (!(loggedUser instanceof User) || ((User) loggedUser).getId() != userId
                        || !"customer".equalsIgnoreCase(((User) loggedUser).getRole())) {
                    close();
                    return;
                }
                PrintWriter writer = context.getResponse().getWriter();
                writer.write(changed ? "event: inbox-changed\ndata: 1\n\n" : ": heartbeat\n\n");
                if (writer.checkError()) close();
            } catch (IOException | IllegalStateException closed) {
                close();
            }
        }

        private void remove() {
            synchronized (clients) {
                clients.remove(this);
            }
        }

        private void close() {
            remove();
            try { context.complete(); }
            catch (IllegalStateException alreadyClosed) { /* The container has closed the stream. */ }
        }

        @Override public void onComplete(AsyncEvent event) { remove(); }
        @Override public void onTimeout(AsyncEvent event) { close(); }
        @Override public void onError(AsyncEvent event) { close(); }
        @Override public void onStartAsync(AsyncEvent event) { }
    }
}
