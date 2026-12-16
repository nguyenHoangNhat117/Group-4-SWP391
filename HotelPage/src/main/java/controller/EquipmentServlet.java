package controller;

import dao.EquipmentDAO;
import dao.RoomEquipmentDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Part;
import java.awt.Color;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import model.Equipment;
import model.User;
import util.AuthSupport;

@WebServlet("/equipment")
@MultipartConfig(maxFileSize = 5 * 1024 * 1024, maxRequestSize = 6 * 1024 * 1024)
public class EquipmentServlet extends HttpServlet {
    private static final String VIEW = "/WEB-INF/equipment/catalog.jsp";
    private static final int RELATED_LIMIT = 3;
    private static final int NAME_LIMIT = 40;
    private static final int DESCRIPTION_LIMIT = 150;
    private static final BigDecimal MAX_COMPENSATION = BigDecimal.valueOf(100_000_000L);

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        boolean admin = hasRole(request, "admin");
        if (!admin && !hasRole(request, "staff")) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        String view = AuthSupport.text(request.getParameter("view"));
        int id = integer(request.getParameter("id"));
        EquipmentDAO dao = new EquipmentDAO();
        try {
            if (("setup".equals(view) || "damage".equals(view)) && !admin) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }
            switch (view) {
                case "setup":
                    int type = Math.max(0, integer(request.getParameter("type")));
                    request.setAttribute("equipmentType", type);
                    request.setAttribute("equipmentSetup", new RoomEquipmentDAO().setup(type));
                    render(request, response, "setup");
                    break;
                case "damage":
                    response.sendRedirect(request.getContextPath() + "/stay-charges#sc-review-title");
                    break;
                case "create":
                case "edit":
                    if (!admin) {
                        response.sendError(HttpServletResponse.SC_FORBIDDEN);
                    } else if ("create".equals(view)) {
                        editor(request, response, dao, null);
                    } else {
                        Equipment item = dao.find(id);
                        if (item == null) {
                            response.sendError(HttpServletResponse.SC_NOT_FOUND);
                        } else {
                            editor(request, response, dao, item);
                        }
                    }
                    break;
                case "detail":
                    Equipment item = dao.find(id);
                    if (item == null) {
                        response.sendError(HttpServletResponse.SC_NOT_FOUND);
                        return;
                    }
                    request.setAttribute("equipmentItem", item);
                    var caps = new RoomEquipmentDAO().compensations();
                    request.setAttribute("equipmentCaps", caps);
                    request.setAttribute("equipmentCompensation", caps.get(id));
                    var related = dao.findRelated(item.getCategoryId(), id, RELATED_LIMIT);
                    request.setAttribute("relatedEquipment", related);
                    request.setAttribute("showRelatedCategory", related.size() == RELATED_LIMIT);
                    request.setAttribute("equipmentNameLimit", NAME_LIMIT);
                    render(request, response, "detail");
                    break;
                default:
                    String query = AuthSupport.text(request.getParameter("q"));
                    if (query.length() > 150) {
                        query = query.substring(0, 150);
                    }
                    int categoryId = integer(request.getParameter("category"));
                    var categories = dao.catalogCategories(false);
                    EquipmentDAO.Category selected = categories.stream().filter(category -> category.getId() == categoryId)
                            .findFirst().orElse(null);
                    request.setAttribute("equipmentGroups", categories);
                    request.setAttribute("equipmentCategory", selected);
                    request.setAttribute("equipmentQuery", query);
                    if (selected != null || !query.isEmpty()) {
                        request.setAttribute("equipmentItems", dao.search(query, selected == null ? null : categoryId, false));
                        request.setAttribute("equipmentCaps", new RoomEquipmentDAO().compensations());
                    }
                    render(request, response, "list");
            }
        } catch (IllegalArgumentException ex) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, ex.getMessage());
        } catch (SQLException ex) {
            throw new ServletException("Could not load equipment catalog", ex);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        if (!hasRole(request, "admin")) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        try {
            if (!AuthSupport.checkCsrf(request, response)) {
                return;
            }
        } catch (IllegalStateException uploadTooLarge) {
            message(request, "Ảnh vượt quá giới hạn 5 MB. Hãy chọn ảnh nhỏ hơn rồi thử lại.", true);
            redirectTo(request, response, "");
            return;
        }
        String action = AuthSupport.text(request.getParameter("action"));
        int id = integer(request.getParameter("id"));
        EquipmentDAO dao = new EquipmentDAO();
        if ("setup".equals(action)) {
            saveSetup(request, response);
            return;
        }
        Equipment existing = null;
        try {
            if ("delete".equals(action) && id > 0) {
                EquipmentDAO.Result result = dao.delete(id);
                if (result == EquipmentDAO.Result.MISSING) {
                    response.sendError(HttpServletResponse.SC_NOT_FOUND);
                } else if (result == EquipmentDAO.Result.CONFIGURED) {
                    message(request, "Gỡ thiết bị khỏi cấu hình hạng phòng trước khi xóa.", true);
                    redirectTo(request, response, "?view=detail&id=" + id);
                } else {
                    redirect(request, response, result == EquipmentDAO.Result.DEACTIVATED ? "deactivated" : "deleted");
                }
                return;
            }
            if (!"save".equals(action) || id < 0) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                return;
            }
            if (id > 0) {
                existing = dao.find(id);
                if (existing == null) {
                    response.sendError(HttpServletResponse.SC_NOT_FOUND);
                    return;
                }
            }
            Equipment item;
            BigDecimal cap;
            try {
                item = form(request, id);
                cap = compensation(request);
            } catch (IllegalArgumentException ex) {
                submittedEditor(request, response, dao, id, existing, ex.getMessage());
                return;
            }
            byte[] photo;
            try {
                String contentType = request.getContentType();
                photo = contentType != null && contentType.startsWith("multipart/form-data")
                        ? readPhoto(request.getPart("photo")) : null;
            } catch (IOException | ServletException | IllegalStateException | IllegalArgumentException ex) {
                submittedEditor(request, response, dao, id, existing, "Ảnh không hợp lệ. Hãy chọn ảnh JPEG hoặc PNG tối đa 5 MB.");
                return;
            }
            if (photo == null && (existing == null || (!existing.isUploadedPhoto() && existing.getPhotoSlot() < 0))) {
                submittedEditor(request, response, dao, id, existing, "Vui lòng chọn ảnh thiết bị.");
                return;
            }
            EquipmentDAO.Result result = dao.save(item, photo, cap);
            if (result == EquipmentDAO.Result.SAVED) {
                int setupType = integer(request.getParameter("setupType"));
                if (setupType > 0) {
                    message(request, "Đã lưu thiết bị. Bạn có thể gán vào hạng phòng.", false);
                    redirectTo(request, response, "?view=setup&type=" + setupType);
                } else {
                    redirect(request, response, "saved");
                }
            } else if (result == EquipmentDAO.Result.MISSING) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
            } else {
                submittedEditor(request, response, dao, id, existing, equipmentErrorMessage(result));
            }
        } catch (SQLException ex) {
            log("Could not update equipment catalog", ex);
            if ("save".equals(action)) {
                try {
                    submittedEditor(request, response, dao, id, existing, "Chưa lưu được thiết bị. Vui lòng tải lại và thử lại.");
                    return;
                } catch (SQLException reloadFailure) {
                    log("Could not reload equipment editor", reloadFailure);
                }
            }
            message(request, "Chưa cập nhật được danh mục. Vui lòng thử lại.", true);
            redirectTo(request, response, "");
        }
    }

    private void saveSetup(HttpServletRequest request, HttpServletResponse response) throws IOException {
        int type = Math.max(0, integer(request.getParameter("type")));
        try {
            if (type <= 0) throw new IllegalArgumentException("Chọn hạng phòng.");
            new RoomEquipmentDAO().saveSetup(type, quantities(request, "quantity-"), quantities(request, "previous-"));
            message(request, "Đã lưu thiết bị mặc định của hạng phòng.", false);
        } catch (NumberFormatException ex) {
            message(request, "Số lượng phải là số nguyên từ 0 đến 1.000.", true);
        } catch (IllegalArgumentException ex) {
            message(request, ex.getMessage(), true);
        } catch (SQLException ex) {
            log("Could not save default room equipment", ex);
            message(request, "Chưa lưu được cấu hình. Tải lại trang rồi thử lại.", true);
        }
        redirectTo(request, response, "?view=setup&type=" + type);
    }

    private static Map<Integer, Integer> quantities(HttpServletRequest request, String prefix) {
        Map<Integer, Integer> result = new TreeMap<>();
        request.getParameterMap().forEach((name, values) -> {
            if (!name.startsWith(prefix)) return;
            int equipment = Integer.parseInt(name.substring(prefix.length()));
            if (equipment <= 0 || values.length != 1 || !values[0].matches("[0-9]{1,4}")) {
                throw new IllegalArgumentException("Số lượng thiết bị không hợp lệ.");
            }
            int quantity = Integer.parseInt(values[0]);
            if (quantity > 0) result.put(equipment, quantity);
        });
        return result;
    }

    private static void message(HttpServletRequest request, String text, boolean error) {
        request.getSession(false).setAttribute("equipmentFlash", Map.of("text", text, "error", error));
    }

    private static void redirectTo(HttpServletRequest request, HttpServletResponse response, String query) {
        response.setStatus(HttpServletResponse.SC_SEE_OTHER);
        response.setHeader("Location", request.getContextPath() + "/equipment" + query);
    }

    private static byte[] readPhoto(Part file) throws IOException {
        if (file == null || file.getSize() == 0) {
            return null;
        }
        try (var input = file.getInputStream(); var image = ImageIO.createImageInputStream(input)) {
            var readers = ImageIO.getImageReaders(image);
            if (!readers.hasNext()) {
                throw new IOException("Unrecognized image format");
            }
            ImageReader reader = readers.next();
            try {
                String format = reader.getFormatName();
                if (!"PNG".equalsIgnoreCase(format) && !"JPEG".equalsIgnoreCase(format)) {
                    throw new IOException("Unsupported image format");
                }
                reader.setInput(image, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || (long) width * height > 24_000_000L) {
                    throw new IOException("Equipment photo dimensions are too large");
                }
                var params = reader.getDefaultReadParam();
                int sample = Math.max(1, (int) Math.ceil(Math.max(width, height) / 1800.0));
                params.setSourceSubsampling(sample, sample, 0, 0);
                BufferedImage source = reader.read(0, params);
                double scale = Math.min(1.0, 1200.0 / Math.max(source.getWidth(), source.getHeight()));
                BufferedImage normalized = new BufferedImage(Math.max(1, (int) (source.getWidth() * scale)),
                        Math.max(1, (int) (source.getHeight() * scale)), BufferedImage.TYPE_INT_RGB);
                var graphics = normalized.createGraphics();
                try {
                    graphics.setColor(new Color(248, 243, 235));
                    graphics.fillRect(0, 0, normalized.getWidth(), normalized.getHeight());
                    graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    graphics.drawImage(source, 0, 0, normalized.getWidth(), normalized.getHeight(), null);
                } finally {
                    graphics.dispose();
                }
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                if (!ImageIO.write(normalized, "JPEG", bytes)) {
                    throw new IOException("Unable to encode the equipment photo");
                }
                return bytes.toByteArray();
            } finally {
                reader.dispose();
            }
        }
    }

    private static void submittedEditor(HttpServletRequest request, HttpServletResponse response, EquipmentDAO dao,
            int id, Equipment item, String error) throws SQLException, ServletException, IOException {
        request.setAttribute("equipmentError", error);
        request.setAttribute("equipmentSubmitted", true);
        request.setAttribute("equipmentEditId", id);
        editor(request, response, dao, item);
    }

    private static Equipment form(HttpServletRequest request, int id) {
        String name = Objects.toString(request.getParameter("name"), "")
                .replace("\r\n", " ").replace('\r', ' ').replace('\n', ' ');
        String description = Objects.toString(request.getParameter("description"), "")
                .replace("\r\n", "\n").replace('\r', '\n');
        int category = integer(request.getParameter("category"));
        int brand = integer(request.getParameter("brand"));
        if (name.isBlank() || name.length() > NAME_LIMIT) {
            throw new IllegalArgumentException("Nhập tên thiết bị, tối đa " + NAME_LIMIT + " ký tự kể cả dấu cách.");
        }
        if (category < 1 || brand < 1) {
            throw new IllegalArgumentException("Chọn loại thiết bị và thương hiệu.");
        }
        if (description.isBlank() || description.length() > DESCRIPTION_LIMIT) {
            throw new IllegalArgumentException("Nhập mô tả thiết bị, tối đa " + DESCRIPTION_LIMIT + " ký tự.");
        }
        return new Equipment(id, category, brand, "", "", name.strip(), description.strip(), 0, BigDecimal.ZERO, false);
    }

    private static BigDecimal compensation(HttpServletRequest request) {
        String value = AuthSupport.text(request.getParameter("compensation"));
        if (!value.matches("[0-9]{1,10}|[0-9]{1,3}(?:\\.[0-9]{3}){1,3}")) {
            throw new IllegalArgumentException("Nhập mức bồi thường tối đa là số nguyên không âm, ví dụ 1.000 ₫.");
        }
        BigDecimal amount = new BigDecimal(value.replace(".", ""));
        if (amount.compareTo(MAX_COMPENSATION) > 0) {
            throw new IllegalArgumentException("Mức bồi thường tối đa không được vượt quá 100.000.000 ₫.");
        }
        return amount;
    }

    private static String equipmentErrorMessage(EquipmentDAO.Result result) {
        if (result == EquipmentDAO.Result.DUPLICATE) {
            return "Tên thiết bị này đã tồn tại trong cùng loại và thương hiệu.";
        }
        if (result == EquipmentDAO.Result.INVALID_REFERENCE) {
            return "Loại thiết bị hoặc thương hiệu đã thay đổi. Vui lòng chọn lại.";
        }
        return "Chưa lưu được thiết bị. Vui lòng thử lại.";
    }

    private static int integer(String value) {
        try {
            return Integer.parseInt(AuthSupport.text(value));
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    private static boolean hasRole(HttpServletRequest request, String role) {
        Object user = request.getSession(false) == null ? null : request.getSession(false).getAttribute("loggedUser");
        return user instanceof User && role.equals(((User) user).getRole());
    }

    private static void editor(HttpServletRequest request, HttpServletResponse response, EquipmentDAO dao, Equipment item)
            throws SQLException, ServletException, IOException {
        Map<Integer, String> categories = dao.categories();
        Map<Integer, String> brands = dao.brands();
        boolean submitted = Boolean.TRUE.equals(request.getAttribute("equipmentSubmitted"));
        int category = submitted ? integer(request.getParameter("category")) : (item == null ? 0 : item.getCategoryId());
        int brand = submitted ? integer(request.getParameter("brand")) : (item == null ? 0 : item.getBrandId());
        request.setAttribute("equipmentCategories", categories);
        request.setAttribute("equipmentBrands", brands);
        request.setAttribute("selectedCategory", categories.containsKey(category) ? category : null);
        request.setAttribute("selectedBrand", brands.containsKey(brand) ? brand : null);
        request.setAttribute("equipmentNameLimit", NAME_LIMIT);
        request.setAttribute("equipmentDescriptionLimit", DESCRIPTION_LIMIT);
        request.setAttribute("equipmentCompensationLimit", MAX_COMPENSATION);
        request.setAttribute("equipmentItem", item);
        if (item != null && item.getId() > 0) request.setAttribute("equipmentCompensation", new RoomEquipmentDAO().compensation(item.getId()));
        render(request, response, "editor");
    }

    private static void render(HttpServletRequest request, HttpServletResponse response, String view)
            throws ServletException, IOException {
        request.setAttribute("equipmentView", view);
        var session = request.getSession(false);
        synchronized (session) {
            request.setAttribute("equipmentFlash", session.getAttribute("equipmentFlash"));
            session.removeAttribute("equipmentFlash");
        }
        request.setAttribute("equipmentAdmin", hasRole(request, "admin"));
        request.setAttribute("equipmentCsrf", AuthSupport.token(request.getSession(false)));
        request.getRequestDispatcher(VIEW).forward(request, response);
    }

    private static void redirect(HttpServletRequest request, HttpServletResponse response, String result) {
        response.setStatus(HttpServletResponse.SC_SEE_OTHER);
        response.setHeader("Location", request.getContextPath() + "/equipment?result=" + result);
    }
}
