package controller;

import dao.EquipmentDAO;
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
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import model.Equipment;
import model.User;
import util.AuthSupport;

@WebServlet("/equipment")
@MultipartConfig(maxFileSize = 5 * 1024 * 1024, maxRequestSize = 6 * 1024 * 1024)
public class EquipmentServlet extends HttpServlet {
    private static final String VIEW = "/WEB-INF/equipment/catalog.jsp";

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
            switch (view) {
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
                    }
                    render(request, response, "list");
            }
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
            response.sendError(HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE);
            return;
        }
        String action = AuthSupport.text(request.getParameter("action"));
        int id = integer(request.getParameter("id"));
        EquipmentDAO dao = new EquipmentDAO();
        try {
            if ("delete".equals(action) && id > 0) {
                EquipmentDAO.Result result = dao.delete(id);
                if (result == EquipmentDAO.Result.MISSING) {
                    response.sendError(HttpServletResponse.SC_NOT_FOUND);
                } else {
                    redirect(request, response, result == EquipmentDAO.Result.DEACTIVATED ? "deactivated" : "deleted");
                }
                return;
            }
            if (!"save".equals(action) || id < 0) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                return;
            }
            Equipment item = form(request, id);
            byte[] photo;
            try {
                String contentType = request.getContentType();
                photo = contentType != null && contentType.startsWith("multipart/form-data")
                        ? readPhoto(request.getPart("photo")) : null;
            } catch (IOException | IllegalArgumentException ex) {
                submittedEditor(request, response, dao, id, item, "Ảnh không hợp lệ. Hãy chọn ảnh JPEG hoặc PNG dưới 5 MB.");
                return;
            }
            EquipmentDAO.Result result = item == null ? null : dao.save(item, photo);
            if (result == EquipmentDAO.Result.SAVED) {
                    redirect(request, response, "saved");
            } else if (result == EquipmentDAO.Result.MISSING) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
            } else {
                submittedEditor(request, response, dao, id, item, equipmentErrorMessage(result));
            }
        } catch (SQLException ex) {
            throw new ServletException("Could not update equipment catalog", ex);
        }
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
        String name = AuthSupport.text(request.getParameter("name"));
        String description = AuthSupport.text(request.getParameter("description"));
        int category = integer(request.getParameter("category"));
        int brand = integer(request.getParameter("brand"));
        int stock = integer(request.getParameter("stock"));
        String priceText = AuthSupport.text(request.getParameter("price"));
        if (name.isEmpty() || name.length() > 150 || description.length() > 500
                || category < 1 || brand < 1 || stock < 0 || !priceText.matches("[0-9]{1,16}")) {
            return null;
        }
        return new Equipment(id, category, brand, "", "", name, description, stock,
                new BigDecimal(priceText), "yes".equals(request.getParameter("active")));
    }

    private static String equipmentErrorMessage(EquipmentDAO.Result result) {
        if (result == EquipmentDAO.Result.DUPLICATE) {
            return "Tên thiết bị này đã tồn tại trong cùng loại và thương hiệu.";
        }
        if (result == EquipmentDAO.Result.RESERVED_STOCK) {
            return "Số lượng mới thấp hơn số thiết bị đã được giữ trong các kỳ thuê hiện tại hoặc sắp tới.";
        }
        if (result == EquipmentDAO.Result.INVALID_REFERENCE) {
            return "Loại thiết bị hoặc thương hiệu đã thay đổi. Vui lòng chọn lại.";
        }
        return "Vui lòng kiểm tra tên, loại thiết bị, thương hiệu, số lượng và giá thuê nguyên đồng.";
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
        request.setAttribute("equipmentCategories", dao.categories());
        request.setAttribute("equipmentBrands", dao.brands());
        request.setAttribute("equipmentItem", item);
        render(request, response, "editor");
    }

    private static void render(HttpServletRequest request, HttpServletResponse response, String view)
            throws ServletException, IOException {
        request.setAttribute("equipmentView", view);
        request.setAttribute("equipmentAdmin", hasRole(request, "admin"));
        request.setAttribute("equipmentCsrf", AuthSupport.token(request.getSession(false)));
        request.getRequestDispatcher(VIEW).forward(request, response);
    }

    private static void redirect(HttpServletRequest request, HttpServletResponse response, String result) {
        response.setStatus(HttpServletResponse.SC_SEE_OTHER);
        response.setHeader("Location", request.getContextPath() + "/equipment?result=" + result);
    }
}
