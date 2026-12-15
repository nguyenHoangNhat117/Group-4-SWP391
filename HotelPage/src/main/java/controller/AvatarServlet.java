package controller;

import dao.ProfileDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.*;
import java.sql.SQLException;
import java.util.Iterator;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import model.Customer;
import model.User;
import util.AuthSupport;

@WebServlet("/avatar")
@MultipartConfig(maxFileSize = 5 * 1024 * 1024, maxRequestSize = 6 * 1024 * 1024)
public class AvatarServlet extends HttpServlet {
    private final ProfileDAO profiles = new ProfileDAO();

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        HttpSession session = request.getSession(false);
        Object account = session == null ? null : session.getAttribute("loggedUser");
        if (!(account instanceof User)) {
            response.sendError(401);
            return;
        }
        User user = (User) account;
        if (user.getId() <= 0 || !"customer".equalsIgnoreCase(user.getRole())) {
            response.sendError(403);
            return;
        }

        Part file;
        try {
            file = request.getPart("img");
            if (!AuthSupport.checkCsrf(request, response)) return;
        } catch (IllegalStateException ex) {
            response.sendError(413);
            return;
        } catch (ServletException | IOException ex) {
            response.sendError(400);
            return;
        }
        if (file == null || file.getSize() == 0) {
            response.sendError(400);
            return;
        }
        String format = "image/jpeg".equals(file.getContentType()) ? "jpg"
                : "image/png".equals(file.getContentType()) ? "png" : null;
        if (format == null) {
            response.sendError(415);
            return;
        }
        BufferedImage image;
        try (InputStream input = file.getInputStream()) {
            image = decode(input, format);
        } catch (IOException | IllegalArgumentException ex) {
            response.sendError(415);
            return;
        }
        if (image == null) {
            response.sendError(415);
            return;
        }
        String storage = request.getServletContext().getInitParameter("avatarStoragePath");
        if (storage == null || storage.isBlank()) {
            response.sendError(503);
            return;
        }
        Path target = null;
        try {
            Customer owner = profiles.findProfile(user.getId(), user.getRole()).orElse(null);
            if (owner == null) {
                response.sendError(404);
                return;
            }
            Path folder = Files.createDirectories(Paths.get(storage));
            String filename = UUID.randomUUID() + "." + format;
            Path path = folder.resolve(filename);
            try (OutputStream out = Files.newOutputStream(path, StandardOpenOption.CREATE_NEW)) {
                target = path;
                if (!ImageIO.write(image, format, out)) throw new IOException("Image encoder unavailable");
            }
            if (!profiles.replaceAvatar(user.getId(), owner.getAvatar(), filename)) {
                cleanup(target);
                response.sendError(409);
                return;
            }
            response.setStatus(204);
            String old = owner.getAvatar();
            if (old != null && old.matches("[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}\\.(jpg|png)")) {
                cleanup(folder.resolve(old));
            }
        } catch (SQLException | IOException | InvalidPathException | SecurityException ex) {
            getServletContext().log("Avatar update failed", ex);
            if (target != null) cleanup(target);
            response.sendError(503);
        }
    }

    // Only remove files confirmed unreferenced, including after an uncertain commit.
    private void cleanup(Path path) {
        try {
            if (!profiles.avatarInUse(path.getFileName().toString())) Files.deleteIfExists(path);
        } catch (SQLException | IOException | SecurityException ex) {
            getServletContext().log("Avatar cleanup deferred", ex);
        }
    }

    static BufferedImage decode(InputStream input, String format) throws IOException {
        try (ImageInputStream stream = ImageIO.createImageInputStream(input)) {
            if (stream == null) return null;
            Iterator<ImageReader> readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) return null;
            ImageReader reader = readers.next();
            try {
                if (!reader.getFormatName().equalsIgnoreCase("jpg".equals(format) ? "JPEG" : "PNG")) return null;
                reader.setInput(stream);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width > 8192 || height > 8192 || (long) width * height > 16_000_000) return null;
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        }
    }
}
