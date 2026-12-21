package controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import dao.RoomTypeDAO;
import dao.RoomTypeDAO.SaveResult;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.Part;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import model.RoomType;
import model.User;
import util.AuthSupport;
import util.RoomTypeValidator;

@WebServlet(name = "RoomTypeServlet", urlPatterns = {"/room-type"})
// Allow field recovery when an image exceeds the application limit but the request still parses.
@MultipartConfig(fileSizeThreshold = 2 * 1024 * 1024, maxRequestSize = 50 * 1024 * 1024)
public class RoomTypeServlet extends HttpServlet {

    private static final Logger LOGGER = Logger.getLogger(RoomTypeServlet.class.getName());
    private static final List<String> FIELDS = List.of("name", "description", "pricePerNight", "beds", "capacity", "maxChildren", "maxInfants");
    private static final long MAX_IMAGE_BYTES = 10L * 1024 * 1024;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (!requireAdmin(request, response)) {
            return;
        }
        AuthSupport.token(request.getSession(false));
        RoomTypeDAO dao = new RoomTypeDAO();
        String view = AuthSupport.text(request.getParameter("view"));
        try {
            if (view.isEmpty()) {
                redirectToList(request, response, "", HttpServletResponse.SC_FOUND);
            } else if ("create".equals(view)) {
                showForm(request, response, null, Map.of("capacity", "2", "maxChildren", "0", "maxInfants", "0"));
            } else if ("capacity".equals(view)) {
                RoomType current = findType(request, response, dao);
                if (current == null) return;
                RoomType proposed;
                try {
                    Map<String, String> values = new java.util.HashMap<>(formValues(current));
                    for (String key : List.of("capacity", "maxChildren", "maxInfants")) {
                        values.put(key, request.getParameter(key));
                    }
                    proposed = RoomTypeValidator.validate(current.getId(), values);
                } catch (IllegalArgumentException ex) {
                    response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                    return;
                }
                response.setHeader("Cache-Control", "no-store");
                response.setContentType("application/json");
                response.getWriter().print(dao.capacityConflicts(current, proposed));
            } else if ("update".equals(view)) {
                RoomType type = findType(request, response, dao);
                if (type == null) {
                    return;
                }
                showForm(request, response, type, formValues(type));
            } else {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
            }
        } catch (SQLException ex) {
            throw new ServletException("Could not load room type management", ex);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        if (!requireAdmin(request, response)) {
            return;
        }
        String contentType = request.getContentType();
        if (contentType != null && contentType.regionMatches(true, 0, "multipart/form-data", 0, 19)) {
            try {
                request.getParts();
            } catch (IllegalStateException ex) {
                response.sendError(HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE,
                        "Dung lượng biểu mẫu vượt giới hạn. Hãy chọn lại ảnh JPG hoặc PNG tối đa 10 MB.");
                return;
            }
        }
        if (!AuthSupport.checkCsrf(request, response)) {
            return;
        }
        RoomTypeDAO dao = new RoomTypeDAO();
        String action = AuthSupport.text(request.getParameter("action"));
        try {
            switch (action) {
                case "create":
                    save(request, response, dao, null);
                    return;
                case "update": {
                    RoomType type = findType(request, response, dao);
                    if (type != null) {
                        save(request, response, dao, type);
                    }
                    return;
                }
                case "sale": {
                    int id = positiveInt(request.getParameter("id"));
                    String active = request.getParameter("active");
                    if (id == 0 || !("true".equals(active) || "false".equals(active))) {
                        response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                    } else {
                        switch (dao.setActive(id, Boolean.parseBoolean(active))) {
                            case UPDATED:
                                listResult(request, response, "&sale-updated=1", 200,
                                        Boolean.parseBoolean(active) ? "Đã mở bán hạng phòng." : "Đã ngừng bán hạng phòng.");
                                break;
                            case MISSING_BOTH:
                                listResult(request, response, "&error=missing-sale-requirements", 409,
                                        "Cần ít nhất một phòng đang khai thác và cấu hình ít nhất một loại thiết bị để mở bán.");
                                break;
                            case NO_EQUIPMENT:
                                listResult(request, response, "&error=no-equipment", 409,
                                        "Cần cấu hình ít nhất một loại thiết bị để mở bán.");
                                break;
                            case NO_ROOMS:
                                listResult(request, response, "&error=no-operating-room", 409,
                                        "Cần ít nhất một phòng đang khai thác để mở bán.");
                                break;
                            default:
                                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                        }
                    }
                    return;
                }
                case "delete": {
                    int id = positiveInt(request.getParameter("id"));
                    if (id == 0) {
                        response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                        return;
                    }
                    RoomTypeDAO.DeleteResult result = dao.deleteRoomType(id, picture -> removeUpload(dao, picture));
                    switch (result) {
                        case DELETED:
                            listResult(request, response, "&deleted=1", 200, "Đã xóa hạng phòng.");
                            break;
                        case LINKED_DISCOUNT:
                            listResult(request, response, "&error=linked-discount", 409,
                                    "Không thể xóa vì hạng phòng còn liên kết với khuyến mãi.");
                            break;
                        case IN_USE:
                            listResult(request, response, "&error=in-use", 409,
                                    "Hạng phòng này đang được sử dụng nên không thể xóa.");
                            break;
                        default:
                            listResult(request, response, "&error=type-delete-failed", 409,
                                    "Không thể xóa hạng phòng. Hãy cập nhật danh sách rồi thử lại.");
                    }
                    return;
                }
                default:
                    response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            }
        } catch (SQLException ex) {
            throw new ServletException("Could not manage room type", ex);
        }
    }

    private static void listResult(HttpServletRequest request, HttpServletResponse response,
            String redirectQuery, int status, String message) throws IOException {
        if (!"application/json".equalsIgnoreCase(request.getHeader("Accept"))) {
            redirectToList(request, response, redirectQuery);
            return;
        }
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        new ObjectMapper().writeValue(response.getOutputStream(), Map.of("message", message));
    }

    private static boolean requireAdmin(HttpServletRequest request, HttpServletResponse response) throws IOException {
        HttpSession session = request.getSession(false);
        Object user = session == null ? null : session.getAttribute("loggedUser");
        if (user instanceof User && "admin".equalsIgnoreCase(((User) user).getRole())) {
            return true;
        }
        response.sendError(HttpServletResponse.SC_FORBIDDEN);
        return false;
    }

    private static RoomType findType(HttpServletRequest request, HttpServletResponse response, RoomTypeDAO dao)
            throws IOException, SQLException {
        int id = positiveInt(request.getParameter("id"));
        if (id == 0) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return null;
        }
        RoomType type = dao.getAdminRoomType(id);
        if (type == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
        return type;
    }

    private static void showForm(HttpServletRequest request, HttpServletResponse response, RoomType existing,
            Map<String, String> values)
            throws ServletException, IOException, SQLException {
        request.setAttribute("roomType", existing);
        if (existing != null) request.setAttribute("originalValues", formValues(existing));
        request.setAttribute("formValues", values);
        request.getRequestDispatcher("/WEB-INF/roomType/form.jsp").forward(request, response);
    }

    private static void save(HttpServletRequest request, HttpServletResponse response, RoomTypeDAO dao, RoomType existing)
            throws IOException, ServletException, SQLException {
        Map<String, String> values = new LinkedHashMap<>();
        for (String field : FIELDS) {
            values.put(field, Objects.toString(request.getParameter(field), ""));
        }
        Part image = request.getPart("img");
        boolean hasImage = image != null && (image.getSize() > 0
                || !Objects.toString(image.getSubmittedFileName(), "").isEmpty());
        RoomType type;
        try {
            type = RoomTypeValidator.validate(existing == null ? 0 : existing.getId(), values);
        } catch (IllegalArgumentException ex) {
            showError(request, response, existing, values, hasImage, ex.getMessage());
            return;
        }

        if (existing == null && !hasImage) {
            showError(request, response, existing, values, false, "Ảnh Hạng Phòng là bắt buộc khi tạo hạng phòng.");
            return;
        }
        if (hasImage && image.getSize() > MAX_IMAGE_BYTES) {
            showError(request, response, existing, values, true, "Ảnh Hạng Phòng phải có dung lượng tối đa 10 MB.");
            return;
        }
        if (hasImage && !isValidImage(image)) {
            showError(request, response, existing, values, true, "Tệp phải là ảnh JPG, JPEG hoặc PNG đọc được và đúng định dạng.");
            return;
        }

        SaveResult result;
        try {
            result = saveWithImage(dao, type, image);
        } catch (RoomTypeDAO.CapacityConflict ex) {
            response.setStatus(HttpServletResponse.SC_CONFLICT);
            request.setAttribute("capacityBookingIds", ex.getBookingIds());
            showError(request, response, existing, values, hasImage, ex.isBedReduction()
                    ? "Không thể giảm số giường khi các đơn đặt phòng bên dưới còn hiệu lực."
                    : "Không thể giảm sức chứa vì các đơn bên dưới còn hiệu lực và có thể vượt giới hạn mới. Hãy kiểm tra, bố trí phòng phù hợp hoặc xử lý với khách trước khi lưu lại.");
            return;
        } catch (IOException | SQLException ex) {
            LOGGER.log(Level.SEVERE, "Could not save room type", ex);
            result = SaveResult.FAILED;
        }
        switch (result) {
            case SAVED:
                redirectToList(request, response, existing == null ? "&saved=1&type-created=1" : "&saved=1");
                return;
            case DUPLICATE_NAME:
                showError(request, response, existing, values, hasImage, "Tên hạng phòng đã tồn tại.");
                return;
            default:
                showError(request, response, existing, values, hasImage, "Không thể lưu hạng phòng. Hãy kiểm tra thông tin rồi thử lại.");
        }
    }

    private static void showError(HttpServletRequest request, HttpServletResponse response, RoomType existing,
            Map<String, String> values, boolean hasImage, String error)
            throws IOException, ServletException, SQLException {
        request.setAttribute("roomTypeError", hasImage ? error + " Vui lòng chọn lại ảnh trước khi lưu." : error);
        showForm(request, response, existing, values);
    }

    private static boolean isValidImage(Part image) {
        String name = image.getSubmittedFileName();
        String mime = name == null ? null : RoomTypeImageServlet.imageContentType(name);
        if (mime == null || !mime.equalsIgnoreCase(image.getContentType())) {
            return false;
        }
        try (InputStream contents = image.getInputStream();
                ImageInputStream input = ImageIO.createImageInputStream(contents)) {
            if (input == null) {
                return false;
            }
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                return false;
            }
            ImageReader reader = readers.next();
            try {
                String format = "image/jpeg".equals(mime) ? "JPEG" : "PNG";
                if (!format.equalsIgnoreCase(reader.getFormatName())) {
                    return false;
                }
                reader.setInput(input, true, true);
                ImageReadParam parameters = reader.getDefaultReadParam();
                // Decode the image while bounding the size of the validation bitmap.
                int step = 1 + (Math.max(reader.getWidth(0), reader.getHeight(0)) - 1) / 2048;
                parameters.setSourceSubsampling(step, step, 0, 0);
                return reader.read(0, parameters) != null;
            } finally {
                reader.dispose();
            }
        } catch (IOException | IllegalArgumentException ex) {
            return false;
        }
    }

    static void removeUpload(RoomTypeDAO dao, String picture) {
        if (picture == null || !picture.matches("(?i)roomType/room-type-[0-9]+[.](jpe?g|png)")) return;
        try {
            String filename = picture.substring("roomType/".length());
            // Other installations may still rely on the images shipped with the SQL snapshots.
            if (RoomTypeImageServlet.isSeedImage(filename)) return;
            Path file = RoomTypeImageServlet.uploadDirectory().resolve(filename);
            if (Files.isRegularFile(file, java.nio.file.LinkOption.NOFOLLOW_LINKS) && !dao.pictureInUse(picture)) {
                Files.deleteIfExists(file);
            }
        } catch (IOException | SQLException | RuntimeException ex) {
            LOGGER.log(Level.WARNING, "Could not remove previous room type upload", ex);
        }
    }

    private static SaveResult saveWithImage(RoomTypeDAO dao, RoomType type, Part image)
            throws IOException, SQLException {
        if (image == null || image.getSize() == 0) {
            return dao.saveRoomType(type);
        }
        String fileName = image.getSubmittedFileName();
        String extension = fileName.substring(fileName.lastIndexOf('.'));
        Path directory = Files.createDirectories(RoomTypeImageServlet.uploadDirectory());
        Path uploaded = Files.createTempFile(directory, "room-type-", extension);
        SaveResult result = SaveResult.FAILED;
        try {
            try (InputStream contents = image.getInputStream()) {
                Files.copy(contents, uploaded, StandardCopyOption.REPLACE_EXISTING);
            }
            type.setPicture("roomType/" + uploaded.getFileName());
            result = dao.saveRoomType(type, picture -> removeUpload(dao, picture));
            return result;
        } finally {
            if (result != SaveResult.SAVED) {
                try {
                    Files.deleteIfExists(uploaded);
                } catch (IOException ex) {
                    LOGGER.log(Level.WARNING, "Could not remove unused room type image", ex);
                }
            }
        }
    }

    private static Map<String, String> formValues(RoomType type) {
        return Map.of("name", type.getName(), "description", AuthSupport.text(type.getDescription()),
                "pricePerNight", type.getPricePerNight().stripTrailingZeros().toPlainString(),
                "beds", String.valueOf(type.getBeds()), "capacity", String.valueOf(type.getCapacity()),
                "maxChildren", String.valueOf(type.getMaxChildren()),
                "maxInfants", String.valueOf(type.getMaxInfants()));
    }

    private static int positiveInt(String input) {
        try {
            return Math.max(0, Integer.parseInt(input));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private static void redirectToList(HttpServletRequest request, HttpServletResponse response, String result) {
        redirectToList(request, response, result, HttpServletResponse.SC_SEE_OTHER);
    }

    private static void redirectToList(HttpServletRequest request, HttpServletResponse response, String result, int status) {
        int page = Math.max(1, positiveInt(request.getParameter("page-index")));
        response.setStatus(status);
        response.setHeader("Location", request.getContextPath() + "/room?tab=types&page-index=" + page + result);
    }
}
