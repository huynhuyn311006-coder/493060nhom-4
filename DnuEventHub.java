import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;

// --- PHẦN 1: MODEL ---

class SuKien {
    public String id, ten, thoiGian, diaDiem, moTa, dienGia;
    public List<String> dsDangKy = new ArrayList<>(); 
    public List<String> dsDiemDanh = new ArrayList<>();
    public List<String> dsPhanHoi = new ArrayList<>();

    public SuKien(String id, String ten, String thoiGian, String diaDiem, String moTa, String dienGia) {
        this.id = id; this.ten = ten; this.thoiGian = thoiGian; 
        this.diaDiem = diaDiem; this.moTa = moTa; this.dienGia = dienGia;
    }
}

class NguoiDung {
    public String username, password, role, hoTen;
    public NguoiDung(String u, String p, String r, String h) {
        this.username = u; this.password = p; this.role = r; this.hoTen = h;
    }
}

// --- PHẦN 2: SERVER ---

public class DnuEventHub {
    static List<SuKien> dbSuKien = new ArrayList<>();
    static List<NguoiDung> dbUser = new ArrayList<>();
    
    static String currentUser = ""; 
    static String currentRole = "";
    static String currentUsername = "";

    public static void main(String[] args) throws IOException {
        fakeData(); 
        HttpServer server = HttpServer.create(new InetSocketAddress(8500), 0);
        
        server.createContext("/", new LoginHandler());
        server.createContext("/dashboard", new DashboardHandler());
        server.createContext("/detail", new DetailHandler());
        server.createContext("/report", new ReportHandler());
        server.createContext("/action", new ActionHandler());

        server.setExecutor(null);
        System.out.println(">>> Server chạy tại: http://localhost:8500");
        server.start();
    }

    static void fakeData() {
        dbUser.add(new NguoiDung("admin", "123", "ADMIN", "Thầy Quản Lý"));
        dbUser.add(new NguoiDung("sinhvien", "123", "STUDENT", "Nguyễn Văn A"));
        
        SuKien sk1 = new SuKien("SK01", "Talkshow AI & ChatGPT", "2025-11-25", "Hội trường A", "Tìm hiểu công nghệ AI mới", "Tiến sĩ X");
        sk1.dsDangKy.add("sinhvien"); 
        dbSuKien.add(sk1);
        
        dbSuKien.add(new SuKien("SK02", "Giao lưu Âm nhạc", "2025-12-20", "Sân trường", "Đêm nhạc hội sinh viên", "CLB Guitar"));
    }

    // --- PHẦN 3: HANDLERS ---

    static class LoginHandler implements HttpHandler {
        public void handle(HttpExchange t) throws IOException {
            if (t.getRequestMethod().equalsIgnoreCase("POST")) {
                Map<String, String> params = queryToMap(getRequestBody(t));
                String u = params.getOrDefault("username", "").trim();
                String p = params.getOrDefault("password", "").trim();

                for (NguoiDung user : dbUser) {
                    if (user.username.equals(u) && user.password.equals(p)) {
                        currentUser = user.hoTen; currentRole = user.role; currentUsername = user.username;
                        redirect(t, "/dashboard"); return;
                    }
                }
            }
            String html = getHeader("Đăng nhập") +
                   "<div class='container d-flex justify-content-center align-items-center' style='height:100vh'>" +
                   "<div class='card p-4 shadow' style='width:400px'><h3 class='text-center'>DNU Event Hub</h3>" +
                   "<form method='post'><div class='mb-3'><label>User</label><input name='username' class='form-control' required></div>" +
                   "<div class='mb-3'><label>Pass</label><input type='password' name='password' class='form-control' required></div>" +
                   "<button class='btn btn-primary w-100'>Đăng nhập</button><p class='text-center mt-2 text-muted'>admin/123 hoặc sinhvien/123</p></form></div></div>" + getFooter();
            sendResponse(t, html);
        }
    }

    static class DashboardHandler implements HttpHandler {
        public void handle(HttpExchange t) throws IOException {
            if (currentUser.isEmpty()) { redirect(t, "/"); return; }
            StringBuilder sb = new StringBuilder(getHeader("Trang chủ"));
            sb.append(getNavbar());
            sb.append("<div class='container mt-4'>");

            // --- KHU VỰC ADMIN: NÚT THÊM & BÁO CÁO ---
            if (currentRole.equals("ADMIN")) {
                sb.append("<div class='mb-3'>");
                sb.append("<button onclick='document.getElementById(\"formAdd\").style.display=\"block\"' class='btn btn-success'>+ Thêm sự kiện mới</button> ");
                sb.append("<a href='/report' class='btn btn-info'>📊 Xem Báo Cáo</a>");
                sb.append("</div>");

                // Form Thêm sự kiện (Ẩn, hiện khi bấm nút)
                sb.append("<div id='formAdd' style='display:none' class='card p-3 mb-3 bg-light border-success'>");
                sb.append("<h5 class='text-success'>Nhập thông tin sự kiện mới:</h5>");
                sb.append("<form action='/action' method='post'>");
                sb.append("<input type='hidden' name='type' value='add'>");
                sb.append("<div class='row g-2'>");
                sb.append("<div class='col-md-2'><input name='id' class='form-control' placeholder='Mã SK (VD: SK05)' required></div>");
                sb.append("<div class='col-md-4'><input name='ten' class='form-control' placeholder='Tên sự kiện' required></div>");
                sb.append("<div class='col-md-3'><input name='time' class='form-control' placeholder='Thời gian (yyyy-mm-dd)'></div>");
                sb.append("<div class='col-md-3'><input name='loc' class='form-control' placeholder='Địa điểm'></div>");
                sb.append("<div class='col-md-6'><input name='diengia' class='form-control' placeholder='Diễn giả'></div>");
                sb.append("<div class='col-md-6'><input name='mota' class='form-control' placeholder='Mô tả ngắn'></div>");
                sb.append("<div class='col-12 mt-2'><button class='btn btn-primary w-100'>Lưu sự kiện</button></div>");
                sb.append("</div></form></div>");
            }

            // Danh sách sự kiện
            sb.append("<h3>Danh sách sự kiện</h3><div class='row'>");
            for (SuKien sk : dbSuKien) {
                sb.append("<div class='col-md-6 mb-3'><div class='card h-100 shadow-sm'><div class='card-body'>");
                sb.append("<h5 class='card-title'>" + sk.ten + "</h5>");
                sb.append("<p class='text-muted'>📅 " + sk.thoiGian + " | 📍 " + sk.diaDiem + "</p>");
                sb.append("<a href='/detail?id=" + sk.id + "' class='btn btn-outline-primary'>Xem chi tiết</a>");
                if(currentRole.equals("ADMIN")) sb.append(" <a href='/action?type=delete&id="+sk.id+"' class='btn btn-danger'>Xóa</a>");
                sb.append("</div></div></div>");
            }
            sb.append("</div></div>" + getFooter());
            sendResponse(t, sb.toString());
        }
    }

    static class DetailHandler implements HttpHandler {
        public void handle(HttpExchange t) throws IOException {
            String id = queryToMap(t.getRequestURI().getQuery()).get("id");
            SuKien sk = dbSuKien.stream().filter(s -> s.id.equals(id)).findFirst().orElse(null);
            if (sk == null) { redirect(t, "/dashboard"); return; }

            StringBuilder sb = new StringBuilder(getHeader("Chi tiết: " + sk.ten));
            sb.append(getNavbar()).append("<div class='container mt-4'><div class='card'><div class='card-body'>");
            
            sb.append("<h2>" + sk.ten + "</h2><hr>");
            sb.append("<p><b>Mô tả:</b> " + sk.moTa + "</p>");
            sb.append("<p><b>Diễn giả:</b> " + sk.dienGia + "</p>");
            sb.append("<p><b>Thời gian:</b> " + sk.thoiGian + " | <b>Địa điểm:</b> " + sk.diaDiem + "</p>");

            // --- KHU VỰC SINH VIÊN (HIỆN QR CODE) ---
            if (currentRole.equals("STUDENT")) {
                if (sk.dsDangKy.contains(currentUsername)) {
                    String dataQR = "DNU-TICKET-" + sk.id + "-" + currentUsername;
                    String urlQR = "https://api.qrserver.com/v1/create-qr-code/?size=150x150&color=0056b3&data=" + dataQR;

                    sb.append("<div class='alert alert-success text-center'>");
                    sb.append("<h4>✅ Đăng ký thành công!</h4>");
                    sb.append("<p>Dưới đây là vé tham dự (Mã QR) của bạn:</p>");
                    sb.append("<img src='" + urlQR + "' alt='QR Code' class='border p-2 bg-white mb-2'>");
                    sb.append("</div>");
                    
                    sb.append("<form action='/action' method='post'><input type='hidden' name='type' value='feedback'><input type='hidden' name='id' value='" + sk.id + "'>");
                    sb.append("<input name='content' class='form-control mb-2' placeholder='Nhập phản hồi...'><button class='btn btn-sm btn-warning'>Gửi phản hồi</button></form>");
                } else {
                    sb.append("<a href='/action?type=join&id=" + sk.id + "' class='btn btn-primary btn-lg'>Đăng ký tham gia ngay</a>");
                }
            }

            // --- KHU VỰC ADMIN (QUÉT MÃ) ---
            if (currentRole.equals("ADMIN")) {
                sb.append("<h4 class='mt-4'>Quản lý tham gia (Admin)</h4>");
                sb.append("<ul class='list-group'>");
                for (String sv : sk.dsDangKy) {
                    boolean checkin = sk.dsDiemDanh.contains(sv);
                    sb.append("<li class='list-group-item d-flex justify-content-between align-items-center'>" + sv);
                    if (checkin) {
                        sb.append("<span class='badge bg-success'>Đã có mặt</span>");
                    } else {
                        sb.append("<a href='/action?type=checkin&id=" + sk.id + "&u=" + sv + "' class='btn btn-sm btn-outline-dark'>📷 Quét QR</a>");
                    }
                    sb.append("</li>");
                }
                sb.append("</ul>");
                sb.append("<h5 class='mt-3'>Phản hồi:</h5>");
                for (String fb : sk.dsPhanHoi) sb.append("<div class='alert alert-secondary p-2'>" + fb + "</div>");
            }

            sb.append("</div></div><a href='/dashboard' class='btn btn-link mt-3'>Quay lại</a></div>" + getFooter());
            sendResponse(t, sb.toString());
        }
    }

    static class ReportHandler implements HttpHandler {
        public void handle(HttpExchange t) throws IOException {
            StringBuilder sb = new StringBuilder(getHeader("Báo cáo"));
            sb.append(getNavbar()).append("<div class='container mt-4'><h3>📊 Báo cáo thống kê</h3>");
            sb.append("<table class='table table-bordered mt-3'><thead class='table-dark'><tr><th>Sự kiện</th><th>Đăng ký</th><th>Tham gia</th><th>Tỉ lệ</th></tr></thead><tbody>");
            for (SuKien sk : dbSuKien) {
                int dk = sk.dsDangKy.size(); int dd = sk.dsDiemDanh.size();
                sb.append("<tr><td>" + sk.ten + "</td><td>" + dk + "</td><td>" + dd + "</td><td>" + (dk==0?0:(dd*100/dk)) + "%</td></tr>");
            }
            sb.append("</tbody></table></div>" + getFooter());
            sendResponse(t, sb.toString());
        }
    }

    static class ActionHandler implements HttpHandler {
        public void handle(HttpExchange t) throws IOException {
            Map<String, String> p;
            if (t.getRequestMethod().equalsIgnoreCase("POST")) p = queryToMap(getRequestBody(t));
            else p = queryToMap(t.getRequestURI().getQuery());

            String type = p.get("type"); 
            
            // --- LOGIC THÊM MỚI SỰ KIỆN ---
            if ("add".equals(type) && currentRole.equals("ADMIN")) {
                String newId = p.get("id");
                String newTen = p.get("ten");
                String newTime = p.get("time");
                String newLoc = p.get("loc");
                String newDienGia = p.getOrDefault("diengia", "Chưa rõ");
                String newMoTa = p.getOrDefault("mota", "Không có mô tả");
                
                dbSuKien.add(new SuKien(newId, newTen, newTime, newLoc, newMoTa, newDienGia));
                redirect(t, "/dashboard");
                return;
            }
            
            // --- LOGIC CÁC CHỨC NĂNG KHÁC ---
            String id = p.get("id");
            SuKien sk = dbSuKien.stream().filter(s -> s.id.equals(id)).findFirst().orElse(null);

            if (sk != null) {
                if (type.equals("join")) sk.dsDangKy.add(currentUsername);
                if (type.equals("checkin")) sk.dsDiemDanh.add(p.get("u"));
                if (type.equals("feedback")) sk.dsPhanHoi.add(currentUsername + ": " + p.get("content"));
                if (type.equals("delete")) dbSuKien.remove(sk);
                redirect(t, "/detail?id=" + id);
            } else {
                redirect(t, "/dashboard");
            }
        }
    }

    // --- UTILS ---
    static String getRequestBody(HttpExchange t) throws IOException { return new String(t.getRequestBody().readAllBytes(), StandardCharsets.UTF_8); }
    static void redirect(HttpExchange t, String l) throws IOException { t.getResponseHeaders().set("Location", l); t.sendResponseHeaders(302, -1); t.close(); }
    static void sendResponse(HttpExchange t, String r) throws IOException { byte[] b = r.getBytes(StandardCharsets.UTF_8); t.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8"); t.sendResponseHeaders(200, b.length); try (OutputStream os = t.getResponseBody()) { os.write(b); } }
    static Map<String, String> queryToMap(String q) { Map<String, String> r = new HashMap<>(); if (q == null) return r; for (String s : q.split("&")) { String[] p = s.split("="); if (p.length > 1) r.put(p[0], URLDecoder.decode(p[1], StandardCharsets.UTF_8)); } return r; }
    static String getHeader(String t) { return "<html><head><title>" + t + "</title><link href='https://cdn.jsdelivr.net/npm/bootstrap@5.3.0/dist/css/bootstrap.min.css' rel='stylesheet'></head><body class='bg-light'>"; }
    static String getNavbar() { return "<nav class='navbar navbar-dark bg-primary mb-3'><div class='container'><a class='navbar-brand' href='/dashboard'>DNU Event Hub</a><span class='text-white'>" + currentUser + " | <a href='/' class='text-white'>Thoát</a></span></div></nav>"; }
    static String getFooter() { return "</body></html>"; }
}