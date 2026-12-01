package vn.techstore.data;

import vn.techstore.service.StoreException;
import java.sql.*;
import java.util.*;
import java.util.function.Consumer;

/** First-run SQL Server setup. Existing or partially configured databases are never reset. */
public final class SqlSetup {
    private SqlSetup() { }

    private static final Map<String, Set<String>> COLUMNS = Map.of(
            "LoaiSanPham", Set.of("MaLoai", "TenLoai", "MoTa"),
            "SanPham", Set.of("MaSP", "MaLoai", "TenSP", "DonViTinh", "GiaBan", "SoLuongTon", "BaoHanhThang", "DangKinhDoanh"),
            "KhachHang", Set.of("MaKH", "TenKH", "SoDienThoai", "DiaChi", "NgayTao"),
            "HoaDon", Set.of("MaHD", "MaKH", "NgayLap", "GhiChu"),
            "ChiTietHoaDon", Set.of("MaHD", "MaSP", "SoLuong", "DonGia", "ThanhTien"));

    @FunctionalInterface interface Connections { Connection open(String url) throws SQLException; }

    public static void prepare(AppConfig config, Consumer<String> progress) {
        SqlSettings settings = SqlSettings.from(config);
        settings.validate();
        JdbcDriverLoader.ensure(progress);
        var properties = new Properties();
        properties.setProperty("user", config.user());
        properties.setProperty("password", config.password());
        initialize(settings, url -> DriverManager.getConnection(url, properties), SqlScript.bundled(), progress);
    }

    static void initialize(SqlSettings settings, Connections connections, String script, Consumer<String> progress) {
        settings.validate();
        progress.accept("Đang kiểm tra SQL Server và cơ sở dữ liệu...");
        try (Connection target = openTarget(settings, connections, progress)) {
            lock(target);
            Set<String> tables = new HashSet<>();
            try (var ps = target.prepareStatement("SELECT name FROM sys.tables WHERE schema_id=SCHEMA_ID(N'dbo')");
                 var rows = ps.executeQuery()) {
                while (rows.next()) tables.add(rows.getString(1));
            }
            if (tables.containsAll(COLUMNS.keySet())) {
                verifyColumns(target);
                progress.accept("CSDL đã có sẵn. Đang mở dữ liệu của bạn...");
                return;
            }
            int objects;
            try (var ps = target.prepareStatement("SELECT COUNT(*) FROM sys.objects WHERE is_ms_shipped=0 AND type IN ('U','V','P','FN','IF','TF')");
                 var rows = ps.executeQuery()) {
                if (!rows.next()) throw new SQLException("No schema count returned");
                objects = rows.getInt(1);
            }
            if (objects > 0) throw new StoreException("CSDL " + settings.database()
                    + " đã có dữ liệu hoặc bảng chưa đúng cấu trúc. Phần mềm giữ nguyên và không chạy đè script."
                    + " Hãy chọn CSDL TechStore hoàn chỉnh hoặc đổi tên CSDL để tạo bản mới.");
            progress.accept("Đang tạo 5 bảng, ràng buộc và dữ liệu ban đầu từ file SQL...");
            try (var statement = target.createStatement()) {
                statement.setQueryTimeout(30);
                statement.execute("SET ANSI_NULLS ON; SET QUOTED_IDENTIFIER ON; SET XACT_ABORT ON;");
            }
            List<String> batches = SqlScript.bootstrapBatches(script);
            target.setAutoCommit(false);
            try {
                for (String batch : batches) {
                    try (var statement = target.createStatement()) {
                        statement.setQueryTimeout(30);
                        executeAll(statement, batch);
                    }
                }
                verifyColumns(target);
                target.commit();
            } catch (SQLException | RuntimeException ex) {
                try { target.rollback(); } catch (SQLException rollback) { ex.addSuppressed(rollback); }
                throw ex;
            }
            progress.accept("Đã chuẩn bị CSDL. Đang mở TechStore...");
        } catch (SQLException ex) {
            throw failure(ex, settings);
        }
    }

    private static void executeAll(Statement statement, String batch) throws SQLException {
        boolean result = statement.execute(batch);
        while (true) {
            if (result) {
                try (var rows = statement.getResultSet()) {
                    // Close each result before advancing; errors may follow earlier update counts.
                }
            } else if (statement.getUpdateCount() == -1) return;
            result = statement.getMoreResults(Statement.CLOSE_CURRENT_RESULT);
        }
    }

    private static Connection openTarget(SqlSettings settings, Connections connections, Consumer<String> progress) throws SQLException {
        try { return connections.open(settings.url(settings.database())); }
        catch (SQLException initial) {
            if (initial.getErrorCode() != 4060) throw initial;
            try (Connection master = connections.open(settings.url("master"))) {
                boolean exists;
                try (var ps = master.prepareStatement("SELECT database_id FROM sys.databases WHERE name=?")) {
                    ps.setString(1, settings.database());
                    try (var rows = ps.executeQuery()) { exists = rows.next(); }
                }
                if (exists) throw new StoreException("CSDL " + settings.database()
                        + " đã tồn tại nhưng tài khoản này chưa mở được. Cần quyền truy cập CSDL, không tạo lại hoặc xóa dữ liệu.");
                progress.accept("Đang tạo cơ sở dữ liệu " + settings.database() + "...");
                try (var statement = master.createStatement()) {
                    statement.setQueryTimeout(30);
                    // The identifier has already been restricted to letters, digits and underscores.
                    statement.executeUpdate("CREATE DATABASE [" + settings.database() + "]");
                } catch (SQLException create) {
                    // Another first-run window may have created the same DB in the meantime.
                    if (create.getErrorCode() != 1801) throw create;
                }
            }
            return connections.open(settings.url(settings.database()));
        }
    }

    private static void lock(Connection connection) throws SQLException {
        String sql = "DECLARE @r int; EXEC @r=sys.sp_getapplock @Resource=N'TechStore.Schema.v1',"
                + "@LockMode=N'Exclusive',@LockOwner=N'Session',@LockTimeout=15000; SELECT @r;";
        try (var ps = connection.prepareStatement(sql)) {
            ps.setQueryTimeout(20);
            try (var rows = ps.executeQuery()) {
                if (!rows.next() || rows.getInt(1) < 0)
                    throw new StoreException("Một cửa sổ khác đang chuẩn bị CSDL. Đợi cửa sổ đó hoàn tất rồi kết nối lại.");
            }
        }
        // The session-owned application lock is released when the connection is closed.
    }

    private static void verifyColumns(Connection connection) throws SQLException {
        for (var table : COLUMNS.entrySet()) {
            Set<String> columns = new HashSet<>();
            try (var ps = connection.prepareStatement("SELECT COLUMN_NAME FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA='dbo' AND TABLE_NAME=?")) {
                ps.setString(1, table.getKey());
                try (var rows = ps.executeQuery()) { while (rows.next()) columns.add(rows.getString(1)); }
            }
            if (!columns.containsAll(table.getValue())) throw new StoreException("Bảng " + table.getKey()
                    + " thiếu cột cần thiết. Dữ liệu hiện có được giữ nguyên; phần mềm không tự sửa bảng của bạn.");
        }
    }

    static StoreException failure(SQLException ex, SqlSettings settings) {
        String text;
        switch (ex.getErrorCode()) {
            case 18456 -> text = "Tên tài khoản hoặc mật khẩu SQL Server chưa đúng. Nhập tài khoản bạn đã tạo, không dùng techstore_app nếu chưa tạo login đó.";
            case 262, 15247, 229 -> text = "Tài khoản chưa đủ quyền truy cập hoặc tạo CSDL và bảng. Lần thiết lập đầu cần tài khoản có quyền tạo database; dữ liệu cũ không bị xóa.";
            case 4060 -> text = "Không mở được CSDL " + settings.database() + ". Kiểm tra quyền truy cập của tài khoản SQL Server.";
            default -> {
                String detail = Objects.toString(ex.getMessage(), "").toLowerCase(Locale.ROOT);
                if (detail.contains("certificate") || detail.contains("pkix"))
                    text = "SQL Server dùng chứng chỉ chưa được tin cậy. Nếu đây là SQL trên máy này, chọn Tin cậy chứng chỉ cục bộ rồi kết nối lại.";
                else if (detail.contains("tcp/ip") || detail.contains("connection refused") || detail.contains("timed out") || detail.contains("socket"))
                    text = "Chưa liên lạc được SQL Server tại " + settings.server()
                            + ". Bấm Tìm SQL trên máy để chọn đúng instance. Nếu SQL đã cài, kiểm tra dịch vụ đang chạy và TCP/IP đã bật.";
                else text = "Chưa hoàn tất thiết lập SQL Server (mã " + ex.getErrorCode() + ", SQLState "
                        + Objects.toString(ex.getSQLState(), "không có") + "). Không xóa CSDL hoặc chạy lại script bằng tay. Kiểm tra tài khoản và kết nối rồi thử lại.";
            }
        }
        return new StoreException(text, ex);
    }
}
