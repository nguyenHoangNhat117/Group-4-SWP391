package controller;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import util.FileUploadUtil;

@WebServlet(name = "RoomTypeImageServlet", urlPatterns = {"/assets/img/roomType/*"})
public class RoomTypeImageServlet extends HttpServlet {

    private static final String ASSET_DIRECTORY = "/assets/img/roomType/";
    // Existing HotelDB installations still request the filenames in the SQL snapshots.
    private static final Map<String, String> SEED_IMAGES = Map.of(
            "room-type-13213634256802690560.jpeg", "room-type-9908644761877892853.jpg", // Deluxe
            "room-type-16325585763120483565.jpeg", "room-type-9642366532378582367.jpg", // Premier
            "room-type-15610501408038158889.jpeg", "room-type-12318579282992532771.jpg", // Executive
            "room-type-1646596292133863093.jpeg", "room-type-4005084604540436904.jpg", // Grand Family
            "room-type-1312400881820342728.jpeg", "room-type-1312400881820342728.jpeg", // Presidential
            "room-type-6623793268496453823.jpeg", "room-type-1860201856034769028.jpg", // Standard
            "standard-room.jpeg", "room-type-1860201856034769028.jpg");

    static boolean isSeedImage(String filename) {
        return SEED_IMAGES.containsValue(filename);
    }

    private static final Path PROJECT_IMAGES = Path.of(
            "D:/Github/Group-4-SWP391/HotelPage/src/main/webapp/assets/img/roomType");

    static Path uploadDirectory() {
        String configured = System.getProperty("hotel.roomTypeImageDirectory");
        if (configured != null && !configured.isBlank()) {
            return Path.of(configured).toAbsolutePath();
        }
        return Files.isDirectory(PROJECT_IMAGES.getParent()) ? PROJECT_IMAGES : homeImages();
    }

    private static Path homeImages() {
        return Path.of(System.getProperty("user.home"), ".hotel", "room-type-images");
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String path = request.getPathInfo();
        String filename = path == null ? "" : path.substring(1);
        filename = SEED_IMAGES.getOrDefault(filename.toLowerCase(Locale.ROOT), filename);
        String contentType = imageContentType(filename);
        if (contentType == null || filename.startsWith(".") || filename.contains("/")
                || filename.contains("\\") || filename.contains(":")
                || filename.chars().anyMatch(Character::isISOControl)) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        try (InputStream image = openImage(filename)) {
            if (image != null) {
                response.setContentType(contentType);
                response.setHeader("X-Content-Type-Options", "nosniff");
                image.transferTo(response.getOutputStream());
                return;
            }
        }

        String fallback = ASSET_DIRECTORY + "standard-room.jpeg";
        try (InputStream placeholder = getServletContext().getResourceAsStream(fallback)) {
            if (placeholder == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            response.setContentType("image/jpeg");
            response.setHeader("X-Content-Type-Options", "nosniff");
            response.setHeader("Cache-Control", "no-store");
            placeholder.transferTo(response.getOutputStream());
        }
    }

    private InputStream openImage(String filename) throws IOException {
        Path directory = uploadDirectory();
        Path uploaded = directory.resolve(filename);
        if (Files.isRegularFile(uploaded, LinkOption.NOFOLLOW_LINKS)) {
            return Files.newInputStream(uploaded, LinkOption.NOFOLLOW_LINKS);
        }
        if (directory.equals(PROJECT_IMAGES)) {
            Path previous = homeImages().resolve(filename);
            if (Files.isRegularFile(previous, LinkOption.NOFOLLOW_LINKS)) {
                return Files.newInputStream(previous, LinkOption.NOFOLLOW_LINKS);
            }
        }

        InputStream bundled = getServletContext().getResourceAsStream(ASSET_DIRECTORY + filename);
        if (bundled != null) {
            return bundled;
        }

        // Older deployments wrote uploads to this source directory instead of the running webapp.
        Path legacy = Path.of(FileUploadUtil.UPLOAD_LOCATION, "roomType", filename);
        return Files.isRegularFile(legacy, LinkOption.NOFOLLOW_LINKS)
                ? Files.newInputStream(legacy, LinkOption.NOFOLLOW_LINKS) : null;
    }

    static String imageContentType(String filename) {
        String lower = filename.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
            return "image/jpeg";
        }
        return lower.endsWith(".png") ? "image/png" : null;
    }
}
