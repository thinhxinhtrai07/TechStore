package vn.techstore.ui;

import vn.techstore.data.*;
import vn.techstore.model.Models.Snapshot;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.Arrays;

/** First-run connection setup. No employee account or default SQL password is implied. */
public final class WelcomeFrame extends JFrame {
    private final AppConfig initial;
    private final JComboBox<String> server = new JComboBox<>();
    private final JTextField database;
    private final JTextField user;
    private final JPasswordField password;
    private final JCheckBox trust;
    private final JLabel discovery = Theme.muted("Chọn máy chủ đã tìm thấy hoặc nhập tên máy chủ của bạn.");

    public WelcomeFrame(AppConfig config) {
        super("TechStore — Mở cửa hàng");
        initial = config;
        SqlSettings settings = SqlSettings.from(config);
        server.setEditable(true);
        server.addItem(settings.server());
        server.setSelectedItem(settings.server());
        database = Theme.field(settings.database(), 22);
        user = Theme.field(settings.user(), 22);
        password = new JPasswordField(config.password());
        password.setBorder(user.getBorder());
        trust = new JCheckBox("Tin cậy chứng chỉ tự ký của SQL Server trên máy này", settings.trustLocalCertificate());
        trust.setOpaque(false);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1040, 710);
        setMinimumSize(new Dimension(980, 690));
        setLocationRelativeTo(null);
        var root = new JPanel(new BorderLayout());
        var intro = Theme.vertical();
        intro.setOpaque(true);
        intro.setBackground(Theme.NAV);
        intro.setBorder(new EmptyBorder(44, 28, 28, 25));
        intro.setPreferredSize(new Dimension(260, 100));
        var title = Theme.label("TechStore", 29, true);
        title.setForeground(Color.WHITE);
        intro.add(title);
        intro.add(Box.createVerticalStrut(16));
        var description = Theme.label("<html>Quản lý cửa hàng<br>phụ kiện máy tính.</html>", 16, false);
        description.setForeground(new Color(187, 209, 217));
        intro.add(description);
        intro.add(Box.createVerticalStrut(32));
        for (String text : new String[] {"Sản phẩm và tồn kho", "Khách hàng", "Bán hàng và hóa đơn", "Báo cáo doanh thu"}) {
            var line = Theme.label(text, 13, false);
            line.setForeground(new Color(187, 209, 217));
            intro.add(line);
            intro.add(Box.createVerticalStrut(14));
        }
        root.add(intro, BorderLayout.WEST);
        var content = new JPanel(new BorderLayout(0, 16));
        content.setBorder(new EmptyBorder(28, 28, 24, 28));
        var heading = Theme.vertical();
        heading.add(Theme.label("Thiết lập SQL Server", 24, true));
        heading.add(Box.createVerticalStrut(8));
        heading.add(Theme.muted("Lần đầu, TechStore tự tạo CSDL và 5 bảng từ file SQL."));
        heading.add(Box.createVerticalStrut(4));
        heading.add(Theme.muted("Nếu CSDL đã có, phần mềm mở dữ liệu hiện tại."));
        content.add(heading, BorderLayout.NORTH);
        var fields = new JPanel(new GridBagLayout());
        fields.setOpaque(false);
        var serverRow = Theme.panel(new BorderLayout(8, 0));
        serverRow.add(server);
        serverRow.add(Theme.button("Tìm SQL trên máy", false, this::findServers), BorderLayout.EAST);
        field(fields, 0, "Máy chủ SQL Server", serverRow);
        field(fields, 1, "Cơ sở dữ liệu", database);
        field(fields, 2, "Tài khoản SQL Server", user);
        field(fields, 3, "Mật khẩu SQL Server", password);
        var note = Theme.vertical();
        note.add(Theme.muted("Dùng tài khoản SQL đã có, ví dụ sa nếu bạn đã tạo và biết mật khẩu."));
        note.add(Box.createVerticalStrut(6));
        note.add(trust);
        note.add(Box.createVerticalStrut(6));
        note.add(discovery);
        note.add(Box.createVerticalStrut(9));
        note.add(Theme.button("Chuẩn bị kết nối SQL trên máy này", false, this::prepareLocal));
        var center = Theme.panel(new BorderLayout(0, 12));
        center.add(fields, BorderLayout.NORTH);
        center.add(note, BorderLayout.CENTER);
        content.add(center);
        var bottom = Theme.vertical();
        bottom.add(Theme.button("Thiết lập và mở cửa hàng", true, this::connectSql));
        bottom.add(Box.createVerticalStrut(12));
        bottom.add(Theme.button("Chạy thử bằng dữ liệu mẫu trên máy", false, this::openDemo));
        bottom.add(Box.createVerticalStrut(10));
        bottom.add(Theme.muted("Cần SQL Server đã cài. Lần đầu tự tải JDBC, không lưu mật khẩu."));
        content.add(bottom, BorderLayout.SOUTH);
        root.add(content);
        setContentPane(root);
        Theme.onChange((JTextField) server.getEditor().getEditorComponent(), this::updateTrust);
        updateTrust();
        getRootPane().setDefaultButton(findPrimary(bottom));
        // Discovery only reads the registry and does not alter local SQL Server services.
        new SwingWorker<java.util.List<String>, Void>() {
            @Override protected java.util.List<String> doInBackground() { return SqlServerDiscovery.find(); }
            @Override protected void done() {
                try {
                    var found = get();
                    if (!found.isEmpty()) {
                        for (String address : found) if (!address.equals(settings.server())) server.addItem(address);
                        if (settings.server().equals("localhost:1433")) server.setSelectedItem(found.get(0));
                        discovery.setText("Đã tìm thấy " + found.size() + " địa chỉ SQL Server trên máy.");
                    }
                } catch (Exception ignored) { }
            }
        }.execute();
    }

    private JButton findPrimary(JPanel panel) {
        for (Component child : panel.getComponents()) if (child instanceof JButton button) return button;
        return null;
    }

    private static void field(JPanel form, int row, String name, JComponent component) {
        var c = new GridBagConstraints();
        c.gridx = 0; c.gridy = row; c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(7, 0, 7, 16);
        form.add(Theme.label(name, 13, false), c);
        c.gridx = 1; c.weightx = 1; c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(7, 0, 7, 0);
        component.setPreferredSize(new Dimension(430, 39));
        form.add(component, c);
    }

    private String address() { return String.valueOf(server.getEditor().getItem()).strip(); }

    private void updateTrust() {
        boolean local = SqlSettings.isLocal(address());
        trust.setEnabled(local);
        if (!local) trust.setSelected(false);
    }

    private void findServers() {
        UiTask.run(this, "Đang tìm SQL Server trên máy", SqlServerDiscovery::find, found -> {
            if (found.isEmpty()) {
                discovery.setText("Chưa tìm thấy SQL Server cục bộ. Có thể nhập tên máy chủ bằng tay.");
                return;
            }
            server.removeAllItems();
            for (String address : found) server.addItem(address);
            server.setSelectedItem(found.get(0));
            discovery.setText("Đã tìm thấy " + found.size() + " địa chỉ SQL Server trên máy.");
        });
    }

    private void prepareLocal() {
        String selected=address();
        if (!SqlSettings.isLocal(selected)) {
            Theme.error(this,new vn.techstore.service.StoreException("Chỉ chuẩn bị SQL trên chính máy này."));return;
        }
        int answer=JOptionPane.showConfirmDialog(this,
                "Công cụ sẽ khởi động dịch vụ SQL nếu đang dừng. Nếu TCP đang tắt, công cụ sẽ bật TCP chỉ cho máy này và khởi động lại dịch vụ.\n"
                + "Việc khởi động lại có thể ngắt các kết nối SQL đang mở. Không đổi tài khoản, mật khẩu hoặc dữ liệu.\n\n"
                + "Tiếp tục chuẩn bị SQL cục bộ? Windows có thể hỏi quyền Administrator.",
                "Chuẩn bị SQL trên máy này",JOptionPane.YES_NO_OPTION,JOptionPane.QUESTION_MESSAGE);
        if (answer!=JOptionPane.YES_OPTION)return;
        UiTask.runProgress(this,"Đang chuẩn bị SQL cục bộ",progress -> {
            progress.accept("Hoàn tất yêu cầu quyền Administrator nếu Windows hiển thị...");
            return LocalSqlPreparation.prepare(selected);
        },result -> {
            server.addItem(result);server.setSelectedItem(result);trust.setSelected(true);
            discovery.setText("Đã chuẩn bị kết nối cục bộ tại "+result+". Nhập tài khoản SQL rồi mở cửa hàng.");
        });
    }

    private void connectSql() {
        final AppConfig selected;
        char[] secret = password.getPassword();
        try {
            SqlSettings settings = new SqlSettings(address(), database.getText(), user.getText(), trust.isSelected());
            selected = settings.config(new String(secret), initial.demoFile());
        } catch (RuntimeException ex) {
            Theme.error(this, ex);
            return;
        } finally { Arrays.fill(secret, '\0'); }
        UiTask.runProgress(this, "Đang thiết lập SQL Server", progress -> {
            SqlSetup.prepare(selected, progress);
            Store store = new JdbcStore(selected);
            try { return new Opened(store, store.load(), selected.remember()); }
            catch (RuntimeException ex) { store.close(); throw ex; }
        }, opened -> {
            dispose();
            var frame = new AppFrame(opened.store(), opened.snapshot());
            frame.setVisible(true);
            if (!opened.remembered()) JOptionPane.showMessageDialog(frame,
                    "Đã mở cửa hàng. Chưa lưu được tên máy chủ vào hồ sơ; lần sau bạn có thể cần nhập lại.");
        });
    }

    private void openDemo() {
        UiTask.run(this, "Đang mở dữ liệu mẫu", () -> {
            Store store = new DemoStore(initial.demoFile());
            try { return new Opened(store, store.load(), true); }
            catch (RuntimeException ex) { store.close(); throw ex; }
        }, opened -> {
            dispose();
            new AppFrame(opened.store(), opened.snapshot()).setVisible(true);
        });
    }

    private record Opened(Store store, Snapshot snapshot, boolean remembered) { }
}
