package controller;

import dao.RoomSupplyDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import model.User;
import util.AuthSupport;
import util.CatalogPhoto;

@WebServlet("/room-supplies")
@MultipartConfig(maxFileSize = 5 * 1024 * 1024, maxRequestSize = 6 * 1024 * 1024)
public class RoomSupplyServlet extends HttpServlet {
    private static final String VIEW = "/WEB-INF/equipment/supplies.jsp";

    private static int number(HttpServletRequest request, String name) {
        String value = request.getParameter(name);
        if (value == null || !value.matches("[0-9]{1,10}")) throw new NumberFormatException();
        return Integer.parseInt(value);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException, ServletException {
        var session = request.getSession(false);
        AuthSupport.token(session);
        try {
            RoomSupplyDAO dao = new RoomSupplyDAO();
            if (request.getParameter("photo") != null) {
                byte[] photo = dao.photo(number(request,"photo"));
                if (photo == null) {
                    response.sendError(HttpServletResponse.SC_NOT_FOUND);
                } else {
                    response.setContentType("image/jpeg");
                    response.setHeader("X-Content-Type-Options", "nosniff");
                    response.setHeader("Cache-Control", "private, no-store");
                    response.setContentLength(photo.length);
                    response.getOutputStream().write(photo);
                }
                return;
            }
            String view = request.getParameter("view");
            request.setAttribute("supplyGroup",group(request.getParameter("group")));
            if ("create".equals(view) || "edit".equals(view)) {
                request.setAttribute("supplyEditor", true);
                if ("edit".equals(view)) {
                    var item = dao.catalogItem(number(request,"id"));
                    if (item == null) {
                        response.sendError(404,"Đồ dùng không tồn tại.");
                        return;
                    }
                    request.setAttribute("supplyItem",item);
                }
                request.setAttribute("supplyDraft",session.getAttribute("supplyDraft"));
            } else {
                boolean setup="setup".equals(view);
                int type=setup && request.getParameter("type")!=null ? number(request,"type") : 0;
                request.setAttribute("supplies",dao.page(type));
                request.setAttribute("roomSetup",setup);
                request.setAttribute("supplyConfig","config".equals(view));
                request.setAttribute("ageSetup","age".equals(view));
            }
            request.setAttribute("notice",session.getAttribute("supplyNotice"));
            session.removeAttribute("supplyNotice");
            session.removeAttribute("supplyDraft");
            request.getRequestDispatcher(VIEW).forward(request,response);
        } catch (NumberFormatException e) {
            response.sendError(400,"Mã đồ dùng hoặc hạng phòng không hợp lệ.");
        } catch (IllegalArgumentException e) {
            response.sendError(400,e.getMessage());
        } catch (SQLException e) {
            log("Cannot load room supplies",e);
            response.sendError(503,"Chưa tải được đồ dùng phòng.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        request.setCharacterEncoding("UTF-8");
        var session = request.getSession(false);
        String target = request.getContextPath()+"/room-supplies";
        String message;
        boolean error = true;
        Map<String,String> draft = null;
        try {
            if (!AuthSupport.checkCsrf(request,response)) return;
            int actor = ((User)session.getAttribute("loggedUser")).getId();
            RoomSupplyDAO dao = new RoomSupplyDAO();
            if ("item".equals(request.getParameter("action"))) {
                String returnGroup = group(request.getParameter("group"));
                int id = number(request,"id");
                target += id > 0 ? "?view=edit&id=" + id : "?view=create";
                if (!returnGroup.isEmpty()) target += "&group=" + returnGroup;
                draft = new HashMap<>(Map.of(
                        "id",Integer.toString(id),
                        "revision",AuthSupport.text(request.getParameter("revision")),
                        "name",AuthSupport.text(request.getParameter("name")),
                        "fee",group(request.getParameter("fee")),
                        "price",AuthSupport.text(request.getParameter("price")),
                        "defaultQty",AuthSupport.text(request.getParameter("defaultQty")),
                        "active",Boolean.toString("yes".equals(request.getParameter("active")))));
                int price = price(request);
                byte[] photo;
                try {
                    photo = CatalogPhoto.readJpeg(request.getPart("photo"));
                } catch (IOException | ServletException | IllegalStateException e) {
                    throw new IllegalArgumentException("Chọn ảnh JPEG hoặc PNG tối đa 5 MB.", e);
                }
                dao.saveItem(actor,id,request.getParameter("revision"),AuthSupport.text(request.getParameter("name")),
                        number(request,"defaultQty"),price,
                        "yes".equals(request.getParameter("active")), photo);
                target = request.getContextPath() + "/room-supplies?group=" + (price == 0 ? "free" : "paid");
                message = "Đã lưu đồ dùng.";
            } else if ("age".equals(request.getParameter("action"))) {
                target += "?view=age";
                Map<Integer,RoomSupplyDAO.Allocation> allocations=new HashMap<>();
                for(String key:request.getParameterMap().keySet()) {
                    if(!key.startsWith("basis-")) continue;
                    int id=Integer.parseInt(key.substring(6));
                    String basis=request.getParameter(key);
                    boolean age="age".equals(basis);
                    allocations.put(id,new RoomSupplyDAO.Allocation(basis,age?number(request,"adult-"+id):0,
                            age?number(request,"child-"+id):0,age?number(request,"infant-"+id):0,request.getParameter("original-"+id)));
                }
                dao.saveAgeSetup(actor,allocations);
                message="Đã lưu cấu hình đồ dùng theo độ tuổi.";
            } else if ("setup".equals(request.getParameter("action"))) {
                int type=number(request,"type");
                target += "?view=setup&type="+type;
                Map<Integer,Integer> quantities=new HashMap<>();
                Map<Integer,String> original=new HashMap<>();
                for(String key:request.getParameterMap().keySet()) {
                    if(!key.startsWith("qty-")) continue;
                    int id=Integer.parseInt(key.substring(4));
                    quantities.put(id,number(request,key));
                    original.put(id,request.getParameter("original-"+id));
                }
                dao.saveSetup(actor,type,number(request,"beds"),quantities,original);
                message="Đã lưu cấu hình đồ dùng của hạng phòng.";
            } else {
                response.sendError(400);
                return;
            }
            error = false;
        } catch (NumberFormatException e) {
            message = "Kiểm tra lại số lượng và đơn giá nguyên đồng.";
        } catch (IllegalStateException e) {
            message = "Chọn ảnh JPEG hoặc PNG tối đa 5 MB.";
        } catch (IllegalArgumentException e) {
            message = e.getMessage();
        } catch (SQLException e) {
            log("Could not save room supplies",e);
            message = "Không thể lưu đồ dùng. Vui lòng tải lại và thử lại.";
        }
        if (error && draft != null) session.setAttribute("supplyDraft",draft);
        session.setAttribute("supplyNotice",Map.of("text",message,"error",error));
        response.setStatus(303);
        response.setHeader("Location",target);
    }

    private static String group(String value) {
        return "free".equals(value) || "paid".equals(value) ? value : "";
    }

    private static int price(HttpServletRequest request) {
        String fee = group(request.getParameter("fee"));
        if ("free".equals(fee)) return 0;
        if (!"paid".equals(fee)) throw new IllegalArgumentException("Chọn nhóm đồ dùng.");
        String value = AuthSupport.text(request.getParameter("price"));
        if (!value.matches("[0-9]{1,10}|[0-9]{1,3}(?:[.][0-9]{3}){1,3}")) {
            throw new IllegalArgumentException("Nhập giá tiền mỗi cái bằng số nguyên đồng.");
        }
        long amount = Long.parseLong(value.replace(".", ""));
        if (amount < 1 || amount > 1_000_000) {
            throw new IllegalArgumentException("Giá tiền phải từ 1 đến 1.000.000 ₫.");
        }
        return (int) amount;
    }
}
