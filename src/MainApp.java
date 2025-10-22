package dnu.eventhub;

import javafx.application.Application;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.stage.Stage;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class MainApp extends Application {

    // --- PHẦN LOGIC (trước đây là EventHub) ---
    private Map<String, User> users = new HashMap<>();
    private Map<String, Event> events = new HashMap<>();
    private User currentUser;

    // --- PHẦN GIAO DIỆN (Các thành phần UI) ---
    private Stage primaryStage;
    private Scene loginScene, mainScene;

    // Màn hình chính
    private ListView<Event> eventListView = new ListView<>();
    private Label eventDetailsLabel = new Label("Chọn một sự kiện để xem chi tiết");
    private Button registerButton = new Button("Đăng ký");
    private Button createEventButton = new Button("Tạo sự kiện mới"); // Cho BTC

    @Override
    public void start(Stage stage) {
        this.primaryStage = stage;
        primaryStage.setTitle("DNU Event Hub");

        // 1. Chuẩn bị dữ liệu mẫu
        setupSampleData();

        // 2. Chuẩn bị các màn hình
        initLoginScene();
        initMainScene();

        // 3. Hiển thị màn hình đăng nhập đầu tiên
        primaryStage.setScene(loginScene);
        primaryStage.show();
    }

    // === PHƯƠNG THỨC KHỞI TẠO GIAO DIỆN ===

    private void initLoginScene() {
        GridPane grid = new GridPane();
        grid.setAlignment(Pos.CENTER);
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(25, 25, 25, 25));

        Label title = new Label("Đăng nhập DNU Event Hub");
        title.setFont(new Font("Arial", 20));
        grid.add(title, 0, 0, 2, 1);

        grid.add(new Label("Tên đăng nhập:"), 0, 1);
        TextField userTextField = new TextField();
        grid.add(userTextField, 1, 1);

        grid.add(new Label("Mật khẩu:"), 0, 2);
        PasswordField pwBox = new PasswordField();
        grid.add(pwBox, 1, 2);

        Button loginBtn = new Button("Đăng nhập");
        Label messageLabel = new Label();
        grid.add(loginBtn, 1, 3);
        grid.add(messageLabel, 1, 4);

        // Xử lý sự kiện click nút đăng nhập
        loginBtn.setOnAction(e -> {
            if (login(userTextField.getText(), pwBox.getText())) {
                // Chuyển sang màn hình chính
                primaryStage.setScene(mainScene);
                updateMainView(); // Cập nhật giao diện màn hình chính
            } else {
                messageLabel.setText("Tên đăng nhập hoặc mật khẩu sai.");
            }
        });

        loginScene = new Scene(grid, 400, 300);
    }

    private void initMainScene() {
        BorderPane borderPane = new BorderPane();

        // --- TOP: Welcome & Logout ---
        HBox topBox = new HBox(10);
        topBox.setPadding(new Insets(10));
        topBox.setAlignment(Pos.CENTER_RIGHT);
        Label welcomeLabel = new Label();
        Button logoutButton = new Button("Đăng xuất");
        topBox.getChildren().addAll(welcomeLabel, logoutButton);
        borderPane.setTop(topBox);

        // --- LEFT: Danh sách sự kiện ---
        VBox leftBox = new VBox(10);
        leftBox.setPadding(new Insets(10));
        leftBox.getChildren().addAll(new Label("Sự kiện sắp diễn ra"), eventListView);
        borderPane.setLeft(leftBox);

        // --- CENTER: Chi tiết sự kiện và nút bấm ---
        VBox centerBox = new VBox(15);
        centerBox.setPadding(new Insets(10));
        eventDetailsLabel.setWrapText(true);
        centerBox.getChildren().addAll(eventDetailsLabel, registerButton, createEventButton);
        borderPane.setCenter(centerBox);

        // --- XỬ LÝ SỰ KIỆN ---

        // Khi click vào 1 sự kiện trong danh sách
        eventListView.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                showEventDetails(newVal);
            }
        });

        // Khi click nút Đăng ký
        registerButton.setOnAction(e -> {
            Event selectedEvent = eventListView.getSelectionModel().getSelectedItem();
            if (selectedEvent != null) {
                if (registerForEvent(selectedEvent)) {
                    showAlert("Thành công", "Bạn đã đăng ký thành công sự kiện: " + selectedEvent.getName());
                } else {
                    showAlert("Thông báo", "Bạn đã đăng ký sự kiện này rồi!");
                }
            } else {
                showAlert("Lỗi", "Vui lòng chọn một sự kiện để đăng ký.");
            }
        });

        // Khi click nút Logout
        logoutButton.setOnAction(e -> {
            logout();
            primaryStage.setScene(loginScene);
        });

        // (Bạn có thể thêm logic cho nút createEventButton ở đây)

        mainScene = new Scene(borderPane, 800, 500);
    }

    // Cập nhật giao diện màn hình chính sau khi đăng nhập
    private void updateMainView() {
        // Cập nhật danh sách sự kiện
        eventListView.setItems(FXCollections.observableArrayList(getUpcomingEvents()));

        // Ẩn/hiện nút tùy theo vai trò
        if (currentUser.isOrganizer()) {
            registerButton.setVisible(false);
            createEventButton.setVisible(true);
        } else {
            registerButton.setVisible(true);
            createEventButton.setVisible(false);
        }

        // Xóa chi tiết sự kiện cũ
        eventDetailsLabel.setText("Chọn một sự kiện để xem chi tiết");
    }


    // === PHƯƠNG THỨC LOGIC (Bộ não của ứng dụng) ===

    private void setupSampleData() {
        // Tạo người dùng: 1 BTC, 1 sinh viên
        users.put("btc", new User("btc", "123", "Ban Tổ Chức", true));
        users.put("anv", new User("anv", "123", "Nguyễn Văn An", false));

        // Tạo sự kiện mẫu
        events.put("OOP101", new Event("OOP101", "Hội thảo Lập trình OOP",
                "Tìm hiểu các nguyên tắc SOLID và Design Patterns.",
                LocalDateTime.of(2024, 10, 26, 9, 0), "Hội trường A1"));
        events.put("SEC101", new Event("SEC101", "Workshop An toàn thông tin",
                "Các kỹ thuật phòng chống tấn công mạng.",
                LocalDateTime.of(2024, 11, 15, 14, 0), "Phòng Lab 404"));
    }

    private boolean login(String username, String password) {
        User user = users.get(username);
        if (user != null && user.getPassword().equals(password)) {
            this.currentUser = user;
            return true;
        }
        return false;
    }

    private void logout() {
        this.currentUser = null;
    }

    private List<Event> getUpcomingEvents() {
        return events.values().stream()
                .filter(event -> event.getStatus() == EventStatus.UPCOMING)
                .collect(Collectors.toList());
    }

    private boolean registerForEvent(Event event) {
        if (event == null || currentUser == null) {
            return false;
        }
        // Kiểm tra xem đã đăng ký chưa
        if (event.getRegisteredUsers().contains(currentUser)) {
            return false; // Đã đăng ký rồi
        }
        event.addRegisteredUser(currentUser);
        return true;
    }

    // --- CÁC PHƯƠNG THỨC TIỆN ÍCH ---

    private void showEventDetails(Event event) {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("HH:mm ngày dd-MM-yyyy");
        String details = String.format(
                "Tên sự kiện: %s\n\n" +
                        "Thời gian: %s\n" +
                        "Địa điểm: %s\n\n" +
                        "Mô tả: %s\n\n" +
                        "Số người đã đăng ký: %d",
                event.getName(),
                event.getStartTime().format(formatter),
                event.getLocation(),
                event.getDescription(),
                event.getRegisteredUsers().size()
        );
        eventDetailsLabel.setText(details);
    }

    private void showAlert(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    public static void main(String[] args) {
        launch(args);
    }
}