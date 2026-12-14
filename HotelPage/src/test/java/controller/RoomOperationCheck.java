package controller;

import dao.RoomDAO;
import dao.RoomTypeDAO;
import java.nio.file.Files;
import java.nio.file.Path;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;

/** Standalone servlet test following the project's main-based checks. */
public final class RoomOperationCheck {
    public static void main(String[] args) throws Exception {
        RoomDAO failed = new RoomDAO() {
            @Override public boolean doesRoomExist(int number) { return true; }
            @Override public Connection getConnection() throws SQLException {
                throw new SQLException("simulated database failure");
            }
        };
        HttpServletRequest request = (HttpServletRequest) Proxy.newProxyInstance(
                RoomOperationCheck.class.getClassLoader(), new Class<?>[]{HttpServletRequest.class},
                (proxy, method, values) -> "getParameter".equals(method.getName()) ? "101" : null);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ServletOutputStream output = new ServletOutputStream() {
            public boolean isReady() { return true; }
            public void setWriteListener(WriteListener listener) {}
            public void write(int b) { bytes.write(b); }
        };
        int[] status = {0};
        HttpServletResponse response = (HttpServletResponse) Proxy.newProxyInstance(
                RoomOperationCheck.class.getClassLoader(), new Class<?>[]{HttpServletResponse.class},
                (proxy, method, values) -> {
                    if ("setStatus".equals(method.getName())) status[0] = (int) values[0];
                    return "getOutputStream".equals(method.getName()) ? output : null;
                });
        new RoomServlet().handleRoomOperation(request, response, failed, "reopen-room");
        String json = bytes.toString(StandardCharsets.UTF_8);
        if (status[0] != 500 || !json.contains("\"message\"") || json.contains("simulated")) {
            throw new AssertionError(status[0] + " " + json);
        }
        System.out.println("PASS V13 SQL failure returns HTTP 500 JSON");
        checkImages();
    }

    private static void checkImages() throws Exception {
        String property = "hotel.roomTypeImageDirectory";
        String old = System.getProperty(property);
        Path folder = Files.createTempDirectory("room-images-");
        Path uploaded = folder.resolve("room-type-123.png");
        Path bundled = folder.resolve("standard-room.jpeg");
        try {
            System.setProperty(property, folder.toString());
            Files.createFile(uploaded);
            Files.createFile(bundled);
            RoomTypeDAO dao = new RoomTypeDAO() {
                @Override public boolean pictureInUse(String picture) { return false; }
            };
            RoomTypeServlet.removeUpload(dao, "roomType/standard-room.jpeg");
            RoomTypeServlet.removeUpload(dao, "roomType/room-type-123.png");
            if (Files.exists(uploaded) || !Files.exists(bundled)) throw new AssertionError("H15");
            System.out.println("PASS H15 upload cleanup preserves bundled names");
        } finally {
            if (old == null) System.clearProperty(property);
            else System.setProperty(property, old);
            Files.deleteIfExists(uploaded);
            Files.deleteIfExists(bundled);
            Files.deleteIfExists(folder);
        }
    }
}
