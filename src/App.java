package com.dnu.eventhub;

import com.dnu.eventhub.model.Event;
import com.dnu.eventhub.model.Role;
import com.dnu.eventhub.model.User;
import com.dnu.eventhub.service.*;
import com.dnu.eventhub.store.DataStore;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;
import javafx.stage.DirectoryChooser;
import javafx.stage.Stage;

import java.io.File;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class App extends Application {

    private DataStore store;
    private EventService eventService;
    private FeedbackService feedbackService;
    private ReportService reportService;
    private ReminderService reminderService;

    private User currentUser;

    private TableView<Event> eventTable;
    private ObservableList<Event> eventData;

    private TextField tfName;
    private ChoiceBox<Role> cbRole;
    private Label lbHello;

    private ListView<String> notifyList;

    private DatePicker dpDate;
    private TextField tfTime;
    private TextField tfTitle;
    private TextField tfLocation;
    private TextField tfSpeaker;
    private TextArea taDesc;

    private final DateTimeFormatter dtf = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    @Override
    public void init() {
        store = StorageService.load();
        store.seedIfEmpty();

        eventService = new EventService(store);
        feedbackService = new FeedbackService(store);
        reportService = new ReportService(store);
        reminderService = new ReminderService(store, this::pushNotify);

        eventData = FXCollections.observableArrayList(store.getEvents());
    }

    @Override
    public void start(Stage stage) {
        BorderPane root = new BorderPane();
        root.setTop(buildLoginBar());
        root.setCenter(buildMainTabs());

        Scene scene = new Scene(root, 1100, 700);
        stage.setTitle("DNU Event Hub - JavaFX (Simple OOP)");
        stage.setScene(scene);
        stage.show();

        reminderService.start();
    }

    @Override
    public void stop() {
        reminderService.stop();
        StorageService.save(store);
    }

    private Node buildLoginBar() {
        HBox box = new HBox(10);
        box.setPadding(new Insets(10));
        box.setAlignment(Pos.CENTER_LEFT);

        tfName = new TextField();
        tfName.setPromptText("Nhập tên của bạn");
        cbRole = new ChoiceBox<>();
        cbRole.getItems().addAll(Role.ATTENDEE, Role.ORGANIZER);
        cbRole.setValue(Role.ATTENDEE);

        Button btLogin = new Button("Đăng nhập");
        btLogin.setOnAction(e -> doLogin());

        Button btLogout = new Button("Đăng xuất");
        btLogout.setOnAction(e -> doLogout());

        lbHello = new Label("Chưa đăng nhập");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        box.getChildren().addAll(new Label("Tên:"), tfName, new Label("Vai trò:"), cbRole, btLogin, btLogout, spacer, lbHello);
        return box;
    }

    private TabPane buildMainTabs() {
        TabPane tabs = new TabPane();

        Tab tabEvents = new Tab("Sự kiện");
        tabEvents.setClosable(false);
        tabEvents.setContent(buildEventTab());

        Tab tabAttendance = new Tab("Điểm danh");
        tabAttendance.setClosable(false);
        tabAttendance.setContent(buildAttendanceTab());

        Tab tabOrganizer = new Tab("Tổ chức");
        tabOrganizer.setClosable(false);
        tabOrganizer.setContent(buildOrganizerTab());

        Tab tabNotify = new Tab("Thông báo");
        tabNotify.setClosable(false);
        notifyList = new ListView<>();
        tabNotify.setContent(notifyList);

        tabs.getTabs().addAll(tabEvents, tabAttendance, tabOrganizer, tabNotify);
        return tabs;
    }

    private Node buildEventTab() {
        BorderPane pane = new BorderPane();

        eventTable = new TableView<>();
        eventTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        eventTable.setItems(eventData);

        TableColumn<Event, String> c1 = new TableColumn<>("Tiêu đề");
        c1.setCellValueFactory(new PropertyValueFactory<>("title"));

        TableColumn<Event, String> c2 = new TableColumn<>("Thời gian");
        c2.setCellValueFactory(param -> {
            Event ev = param.getValue();
            return javafx.beans.binding.Bindings.createStringBinding(() -> ev.getStartTime().format(dtf));
        });

        TableColumn<Event, String> c3 = new TableColumn<>("Địa điểm");
        c3.setCellValueFactory(new PropertyValueFactory<>("location"));

        TableColumn<Event, String> c4 = new TableColumn<>("Diễn giả");
        c4.setCellValueFactory(new PropertyValueFactory<>("speaker"));

        TableColumn<Event, String> c5 = new TableColumn<>("Trạng thái");
        c5.setCellValueFactory(param ->
                javafx.beans.binding.Bindings.createStringBinding(() -> param.getValue().getStatusText())
        );

        TableColumn<Event, Integer> c6 = new TableColumn<>("Đăng ký");
        c6.setCellValueFactory(param ->
                javafx.beans.binding.Bindings.createObjectBinding(() -> param.getValue().getParticipants().size())
        );

        eventTable.getColumns().addAll(c1, c2, c3, c4, c5, c6);

        VBox right = new VBox(10);
        right.setPadding(new Insets(10));
        right.setPrefWidth(380);

        Label lbDetail = new Label("Chi tiết sự kiện");
        lbDetail.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");

        TextArea taDetail = new TextArea();
        taDetail.setEditable(false);
        taDetail.setWrapText(true);
        taDetail.setPrefRowCount(15);

        eventTable.getSelectionModel().selectedItemProperty().addListener((obs, o, n) -> {
            if (n != null) {
                String s = "Tiêu đề: " + n.getTitle() +
                        "\nThời gian: " + n.getStartTime().format(dtf) +
                        "\nĐịa điểm: " + n.getLocation() +
                        "\nDiễn giả: " + n.getSpeaker() +
                        "\nMô tả: " + n.getDescription() +
                        "\nTrạng thái: " + n.getStatusText() +
                        "\nSố đăng ký: " + n.getParticipants().size() +
                        "\nĐã điểm danh: " + n.getAttendance().size() +
                        "\nMã QR (mã chữ): " + n.getQrCode();
                taDetail.setText(s);
            } else {
                taDetail.clear();
            }
        });

        Button btRegister = new Button("Đăng ký");
        btRegister.setOnAction(e -> doRegister());

        Button btUnregister = new Button("Hủy đăng ký");
        btUnregister.setOnAction(e -> doUnregister());

        Button btFeedback = new Button("Gửi phản hồi");
        btFeedback.setOnAction(e -> doFeedback());

        right.getChildren().addAll(lbDetail, taDetail, new Separator(Orientation.HORIZONTAL), btRegister, btUnregister, btFeedback);

        pane.setCenter(eventTable);
        pane.setRight(right);
        pane.setPadding(new Insets(10));

        return pane;
    }

    private Node buildAttendanceTab() {
        VBox box = new VBox(10);
        box.setPadding(new Insets(16));

        Label lb = new Label("Điểm danh bằng mã QR (mã chữ)");
        TextField tfCode = new TextField();
        tfCode.setPromptText("Nhập mã ví dụ: EVT-AB12CD34");
        Button btCheckin = new Button("Điểm danh");

        btCheckin.setOnAction(e -> {
            if (!checkLoginAttendee()) return;
            String code = tfCode.getText().trim();
            if (code.isEmpty()) {
                alert("Lỗi", "Mã QR không được trống");
                return;
            }
            String msg = eventService.markAttendanceByCode(code, currentUser);
            alert("Điểm danh", msg);
            refreshEvents();
        });

        Label hint = new Label("Gợi ý: Chọn sự kiện ở tab 'Sự kiện' và xem mã QR để nhập tại đây.");

        box.getChildren().addAll(lb, tfCode, btCheckin, new Separator(), hint);
        return box;
    }

    private Node buildOrganizerTab() {
        BorderPane pane = new BorderPane();
        pane.setPadding(new Insets(10));

        // Bảng sự kiện (tái sử dụng data)
        TableView<Event> table = new TableView<>();
        table.setItems(eventData);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        TableColumn<Event, String> c1 = new TableColumn<>("Tiêu đề");
        c1.setCellValueFactory(new PropertyValueFactory<>("title"));
        TableColumn<Event, String> c2 = new TableColumn<>("Thời gian");
        c2.setCellValueFactory(param -> javafx.beans.binding.Bindings.createStringBinding(
                () -> param.getValue().getStartTime().format(dtf)
        ));
        TableColumn<Event, String> c3 = new TableColumn<>("Trạng thái");
        c3.setCellValueFactory(param -> javafx.beans.binding.Bindings.createStringBinding(() -> param.getValue().getStatusText()));
        TableColumn<Event, Integer> c4 = new TableColumn<>("Đăng ký");
        c4.setCellValueFactory(param -> javafx.beans.binding.Bindings.createObjectBinding(() -> param.getValue().getParticipants().size()));
        TableColumn<Event, Integer> c5 = new TableColumn<>("Điểm danh");
        c5.setCellValueFactory(param -> javafx.beans.binding.Bindings.createObjectBinding(() -> param.getValue().getAttendance().size()));

        table.getColumns().addAll(c1, c2, c3, c4, c5);

        // Form tạo/sửa
        VBox form = new VBox(8);
        form.setPadding(new Insets(10));
        form.setPrefWidth(380);
        form.setStyle("-fx-background-color: #fafafa; -fx-border-color: #ddd; -fx-border-radius: 4; -fx-background-radius: 4;");

        Label lbForm = new Label("Tạo/Sửa sự kiện");
        lbForm.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");

        tfTitle = new TextField(); tfTitle.setPromptText("Tiêu đề");
        tfLocation = new TextField(); tfLocation.setPromptText("Địa điểm");
        tfSpeaker = new TextField(); tfSpeaker.setPromptText("Diễn giả");
        dpDate = new DatePicker(LocalDate.now().plusDays(1));
        tfTime = new TextField(); tfTime.setPromptText("Giờ (HH:mm), ví dụ 09:00");
        taDesc = new TextArea(); taDesc.setPromptText("Mô tả"); taDesc.setPrefRowCount(5);

        HBox rowDateTime = new HBox(8, new Label("Ngày:"), dpDate, new Label("Giờ:"), tfTime);

        Button btAdd = new Button("Thêm mới");
        btAdd.setOnAction(e -> doAddEvent());
        Button btEdit = new Button("Sửa (lấy từ dòng chọn)");
        btEdit.setOnAction(e -> doEditEvent(table.getSelectionModel().getSelectedItem()));
        Button btCancel = new Button("Hủy sự kiện");
        btCancel.setOnAction(e -> doCancelEvent(table.getSelectionModel().getSelectedItem()));
        Button btFinish = new Button("Kết thúc");
        btFinish.setOnAction(e -> doFinishEvent(table.getSelectionModel().getSelectedItem()));

        Button btShowQR = new Button("Xem mã QR");
        btShowQR.setOnAction(e -> {
            Event sel = table.getSelectionModel().getSelectedItem();
            if (!checkLoginOrganizer()) return;
            if (sel == null) { alert("Lỗi", "Chọn sự kiện!"); return; }
            alert("Mã QR", "Mã QR (mã chữ):\n\n" + sel.getQrCode());
        });

        Button btReportMonth = new Button("Xuất báo cáo (tháng)");
        btReportMonth.setOnAction(e -> {
            if (!checkLoginOrganizer()) return;
            DirectoryChooser ch = new DirectoryChooser();
            ch.setTitle("Chọn thư mục lưu báo cáo");
            File dir = ch.showDialog(tfTitle.getScene().getWindow());
            if (dir != null) {
                File out = reportService.exportMonthlyReport(dir);
                alert("Báo cáo", "Đã xuất: " + out.getAbsolutePath());
            }
        });

        Button btReportSemester = new Button("Xuất báo cáo (học kỳ)");
        btReportSemester.setOnAction(e -> {
            if (!checkLoginOrganizer()) return;
            DirectoryChooser ch = new DirectoryChooser();
            ch.setTitle("Chọn thư mục lưu báo cáo");
            File dir = ch.showDialog(tfTitle.getScene().getWindow());
            if (dir != null) {
                File out = reportService.exportSemesterReport(dir);
                alert("Báo cáo", "Đã xuất: " + out.getAbsolutePath());
            }
        });

        Button btSave = new Button("Lưu dữ liệu ngay");
        btSave.setOnAction(e -> {
            StorageService.save(store);
            alert("Lưu", "Đã lưu dữ liệu.");
        });

        form.getChildren().addAll(lbForm, tfTitle, tfLocation, tfSpeaker, rowDateTime, taDesc,
                new Separator(),
                new HBox(8, btAdd, btEdit),
                new HBox(8, btCancel, btFinish, btShowQR),
                new Separator(),
                new HBox(8, btReportMonth, btReportSemester),
                btSave
        );

        pane.setCenter(table);
        pane.setRight(form);
        return pane;
    }

    // ==== Actions ====

    private void doLogin() {
        String name = tfName.getText().trim();
        Role role = cbRole.getValue();
        if (name.isEmpty()) {
            alert("Lỗi", "Vui lòng nhập tên.");
            return;
        }
        currentUser = new User(name, role);
        lbHello.setText("Xin chào, " + currentUser.getName() + " (" + currentUser.getRole() + ")");
        reminderService.setCurrentUser(currentUser);
        pushNotify("Đăng nhập thành công với vai trò: " + currentUser.getRole());
    }

    private void doLogout() {
        currentUser = null;
        lbHello.setText("Chưa đăng nhập");
        reminderService.setCurrentUser(null);
        pushNotify("Bạn đã đăng xuất.");
    }

    private boolean checkLoginAttendee() {
        if (currentUser == null) { alert("Lỗi", "Bạn cần đăng nhập."); return false; }
        if (currentUser.getRole() != Role.ATTENDEE) { alert("Lỗi", "Chức năng này dành cho người tham dự."); return false; }
        return true;
    }

    private boolean checkLoginOrganizer() {
        if (currentUser == null) { alert("Lỗi", "Bạn cần đăng nhập."); return false; }
        if (currentUser.getRole() != Role.ORGANIZER) { alert("Lỗi", "Chức năng này dành cho ban tổ chức."); return false; }
        return true;
    }

    private void doRegister() {
        if (!checkLoginAttendee()) return;
        Event sel = eventTable.getSelectionModel().getSelectedItem();
        if (sel == null) { alert("Lỗi", "Hãy chọn sự kiện."); return; }
        String msg = eventService.register(sel.getId(), currentUser);
        alert("Đăng ký", msg);
        refreshEvents();
    }

    private void doUnregister() {
        if (!checkLoginAttendee()) return;
        Event sel = eventTable.getSelectionModel().getSelectedItem();
        if (sel == null) { alert("Lỗi", "Hãy chọn sự kiện."); return; }
        String msg = eventService.unregister(sel.getId(), currentUser);
        alert("Hủy đăng ký", msg);
        refreshEvents();
    }

    private void doFeedback() {
        if (!checkLoginAttendee()) return;
        Event sel = eventTable.getSelectionModel().getSelectedItem();
        if (sel == null) { alert("Lỗi", "Chọn sự kiện!"); return; }

        TextInputDialog ratingDlg = new TextInputDialog("5");
        ratingDlg.setTitle("Phản hồi");
        ratingDlg.setHeaderText("Đánh giá 1-5");
        ratingDlg.setContentText("Điểm (1-5):");
        var ratingOpt = ratingDlg.showAndWait();
        if (ratingOpt.isEmpty()) return;

        int rating;
        try {
            rating = Integer.parseInt(ratingOpt.get().trim());
        } catch (Exception ex) {
            alert("Lỗi", "Điểm không hợp lệ.");
            return;
        }
        TextInputDialog cmtDlg = new TextInputDialog("");
        cmtDlg.setTitle("Phản hồi");
        cmtDlg.setHeaderText("Ý kiến của bạn");
        cmtDlg.setContentText("Nội dung:");
        var cmtOpt = cmtDlg.showAndWait();
        if (cmtOpt.isEmpty()) return;

        String msg = feedbackService.addFeedback(sel.getId(), currentUser.getName(), rating, cmtOpt.get().trim());
        alert("Phản hồi", msg);
    }

    private void doAddEvent() {
        if (!checkLoginOrganizer()) return;
        String title = tfTitle.getText().trim();
        String loc = tfLocation.getText().trim();
        String spk = tfSpeaker.getText().trim();
        String time = tfTime.getText().trim();
        LocalDate date = dpDate.getValue();
        String desc = taDesc.getText().trim();

        if (title.isEmpty() || loc.isEmpty() || spk.isEmpty() || time.isEmpty() || date == null) {
            alert("Lỗi", "Vui lòng nhập đủ thông tin.");
            return;
        }
        LocalDateTime dt;
        try {
            dt = LocalDateTime.of(date.getYear(), date.getMonth(), date.getDayOfMonth(),
                    Integer.parseInt(time.substring(0,2)), Integer.parseInt(time.substring(3,5)));
        } catch (Exception e) {
            alert("Lỗi", "Thời gian không đúng định dạng HH:mm");
            return;
        }

        eventService.addEvent(title, desc, spk, loc, dt, currentUser.getName());
        refreshEvents();
        clearForm();
        alert("Thành công", "Đã thêm sự kiện.");
    }

    private void doEditEvent(Event selected) {
        if (!checkLoginOrganizer()) return;
        if (selected == null) { alert("Lỗi", "Chọn sự kiện cần sửa từ bảng."); return; }

        String title = tfTitle.getText().trim();
        String loc = tfLocation.getText().trim();
        String spk = tfSpeaker.getText().trim();
        String time = tfTime.getText().trim();
        LocalDate date = dpDate.getValue();
        String desc = taDesc.getText().trim();

        if (title.isEmpty() || loc.isEmpty() || spk.isEmpty() || time.isEmpty() || date == null) {
            alert("Lỗi", "Vui lòng nhập đủ thông tin.");
            return;
        }
        LocalDateTime dt;
        try {
            dt = LocalDateTime.of(date.getYear(), date.getMonth(), date.getDayOfMonth(),
                    Integer.parseInt(time.substring(0,2)), Integer.parseInt(time.substring(3,5)));
        } catch (Exception e) {
            alert("Lỗi", "Thời gian không đúng định dạng HH:mm");
            return;
        }

        String msg = eventService.updateEvent(selected.getId(), title, desc, spk, loc, dt);
        alert("Sửa sự kiện", msg);
        refreshEvents();
    }

    private void doCancelEvent(Event selected) {
        if (!checkLoginOrganizer()) return;
        if (selected == null) { alert("Lỗi", "Chọn sự kiện."); return; }
        String msg = eventService.cancelEvent(selected.getId());
        alert("Hủy sự kiện", msg);
        refreshEvents();
    }

    private void doFinishEvent(Event selected) {
        if (!checkLoginOrganizer()) return;
        if (selected == null) { alert("Lỗi", "Chọn sự kiện."); return; }
        String msg = eventService.finishEvent(selected.getId());
        alert("Kết thúc", msg);
        refreshEvents();
    }

    private void refreshEvents() {
        eventData.setAll(store.getEvents());
        eventTable.refresh();
    }

    private void clearForm() {
        tfTitle.clear(); tfLocation.clear(); tfSpeaker.clear(); taDesc.clear(); tfTime.clear();
        dpDate.setValue(LocalDate.now().plusDays(1));
    }

    private void alert(String title, String content) {
        Platform.runLater(() -> {
            Alert al = new Alert(Alert.AlertType.INFORMATION);
            al.setTitle(title);
            al.setHeaderText(null);
            al.setContentText(content);
            al.showAndWait();
        });
    }

    private void pushNotify(String text) {
        Platform.runLater(() -> notifyList.getItems().add(text));
    }

    public static void main(String[] args) {
        launch();
    }
}