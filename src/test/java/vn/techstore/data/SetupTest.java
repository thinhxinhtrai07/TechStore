package vn.techstore.data;

import vn.techstore.service.StoreException;
import java.io.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import java.util.jar.*;

/** Setup-flow contract tests. Fake JDBC connections do not replace live SQL Server integration tests. */
public final class SetupTest {
    private static int passed;
    private static final SqlSettings SETTINGS = new SqlSettings("localhost:1433", "TechStoreDB", "test_login", true);
    private static final String SCRIPT = SqlScript.bundled();
    private static final Map<String, List<String>> COLUMNS = Map.of(
            "LoaiSanPham", List.of("MaLoai", "TenLoai", "MoTa"),
            "SanPham", List.of("MaSP", "MaLoai", "TenSP", "DonViTinh", "GiaBan", "SoLuongTon", "BaoHanhThang", "DangKinhDoanh"),
            "KhachHang", List.of("MaKH", "TenKH", "SoDienThoai", "DiaChi", "NgayTao"),
            "HoaDon", List.of("MaHD", "MaKH", "NgayLap", "GhiChu"),
            "ChiTietHoaDon", List.of("MaHD", "MaSP", "SoLuong", "DonGia", "ThanhTien"));

    public static void main(String[] args) throws Exception {
        test("Tách GO đúng trong chuỗi, chú thích và tên cột", SetupTest::batchParsing);
        test("Chỉ lấy cấu trúc và dữ liệu mẫu, không chạy guard cũ", SetupTest::bootstrapBody);
        test("CSDL chưa có được tạo và khởi tạo một lần", SetupTest::newDatabase);
        test("CSDL trống được khởi tạo", SetupTest::emptyDatabase);
        test("CSDL đủ bảng không bị nạp mẫu hay sửa lại", SetupTest::existingDatabase);
        test("Khởi động lần hai không nhân đôi dữ liệu", SetupTest::repeat);
        test("Từ chối CSDL dở dang và giữ nguyên", SetupTest::partialDatabase);
        test("Lỗi một batch hủy toàn bộ tạo bảng", SetupTest::rollback);
        test("Lỗi sau update count cũng hủy thiết lập", SetupTest::lateFailure);
        test("Không cố tạo CSDL khi sai mật khẩu", SetupTest::badLogin);
        test("Chặn tạo lại DB khi chỉ thiếu quyền truy cập", SetupTest::noDatabaseAccess);
        test("Không chạy script khi cửa sổ khác giữ khóa", SetupTest::busy);
        test("Kiểm tra cột trước khi mở DB sẵn có", SetupTest::missingColumn);
        test("Nhận dạng instance và giới hạn chứng chỉ cục bộ", SetupTest::settings);
        test("Đọc kết quả phát hiện SQL Server đúng định dạng", SetupTest::discovery);
        test("JAR tải lỗi không thay thế driver đang có", SetupTest::driverInstall);
        test("Lưu kết nối không lưu mật khẩu", SetupTest::remember);
        System.out.println("PASS: " + passed + " nhóm kiểm thử thiết lập SQL (JDBC giả lập).");
    }

    @FunctionalInterface private interface Check { void run() throws Exception; }
    private static void test(String name, Check task) throws Exception { task.run(); passed++; System.out.println("  OK  " + name); }
    private static void equal(Object a, Object b) { if (!Objects.equals(a, b)) throw new AssertionError(a + " != " + b); }
    private static void rejects(Runnable task) { try { task.run(); throw new AssertionError("Expected rejection"); } catch (StoreException expected) { } }
    private static void run(Fake fake) { SqlSetup.initialize(SETTINGS, fake::open, SCRIPT, message -> { }); }

    private static void batchParsing() {
        String source = ":ON ERROR EXIT\nSELECT N'a\nGO\nb';\nGO\n/* outer\n/* inner */\nGO\n*/\nSELECT 2;\nGO -- end\n";
        var parts = SqlScript.batches(source);
        equal(parts.size(), 2);
        if (!parts.get(0).contains("\nGO\n")) throw new AssertionError("String content lost");
        rejects(() -> SqlScript.batches("SELECT 'unterminated\nGO\n"));
        rejects(() -> SqlScript.batches(":r external.sql\n"));
    }
    private static void bootstrapBody() {
        var body = SqlScript.bootstrapBatches(SCRIPT);
        String text = String.join("\n", body);
        if (text.contains("USE master") || text.contains("CREATE DATABASE") || text.contains("TechStoreDB da ton tai")) throw new AssertionError("Old startup commands executed");
        if (!text.contains("CREATE VIEW") || !text.contains("INSERT dbo.HoaDon") || !text.contains("COMMIT TRANSACTION")) throw new AssertionError("Incomplete bootstrap");
        if (text.contains("-- 1. Danh sach")) throw new AssertionError("Report query should not execute at startup");
    }
    private static void newDatabase() {
        var fake = new Fake(false); run(fake);
        equal(fake.creates, 1); equal(fake.commits, 1); equal(fake.tables, COLUMNS.keySet());
        if (fake.closed < 2) throw new AssertionError("Connections not closed");
    }
    private static void emptyDatabase() { var fake = new Fake(true); run(fake); equal(fake.creates, 0); equal(fake.commits, 1); }
    private static void existingDatabase() { var fake = new Fake(true); fake.tables.addAll(COLUMNS.keySet()); run(fake); equal(fake.creates, 0); equal(fake.executions, 0); equal(fake.commits, 0); }
    private static void repeat() { var fake = new Fake(false); run(fake); int executed = fake.executions; run(fake); equal(fake.creates, 1); equal(fake.executions, executed); }
    private static void partialDatabase() { var fake = new Fake(true); fake.tables.add("SanPham"); rejects(() -> run(fake)); equal(fake.tables, Set.of("SanPham")); equal(fake.executions, 0); }
    private static void rollback() { var fake = new Fake(false); fake.failAt = "CREATE TABLE dbo.HoaDon"; rejects(() -> run(fake)); equal(fake.rollbacks, 1); equal(fake.commits, 0); equal(fake.tables, Set.of()); }
    private static void lateFailure() { var fake = new Fake(true); fake.lateFailure = true; rejects(() -> run(fake)); equal(fake.rollbacks, 1); equal(fake.commits, 0); equal(fake.tables, Set.of()); }
    private static void badLogin() { var fake = new Fake(true); fake.loginError = true; rejects(() -> run(fake)); equal(fake.creates, 0); equal(fake.executions, 0); }
    private static void noDatabaseAccess() { var fake = new Fake(true); fake.noAccess = true; rejects(() -> run(fake)); equal(fake.creates, 0); }
    private static void busy() { var fake = new Fake(true); fake.lockResult = -1; rejects(() -> run(fake)); equal(fake.executions, 0); }
    private static void missingColumn() { var fake = new Fake(true); fake.tables.addAll(COLUMNS.keySet()); fake.missingColumn = true; rejects(() -> run(fake)); equal(fake.executions, 0); }
    private static void settings() {
        var local = new SqlSettings("localhost\\SQLEXPRESS", "TechStoreDB", "sa", true);
        local.validate();
        if (!local.url("master").contains("instanceName=SQLEXPRESS;databaseName=master")) throw new AssertionError("Instance missing");
        rejects(() -> new SqlSettings("remote.example", "TechStoreDB", "sa", true).validate());
        rejects(() -> new SqlSettings("localhost;user=bad", "TechStoreDB", "sa", false).validate());
        rejects(() -> new SqlSettings("localhost", "x];DROP_DATABASE", "sa", true).validate());
        var config = local.config("secret-value", Path.of("demo.tsdb"));
        equal(SqlSettings.from(config).server(), local.server());
        if (config.url().contains("secret-value")) throw new AssertionError("Password leaked in URL");
    }
    private static void discovery() { equal(SqlServerDiscovery.parse("warning\n127.0.0.1:1450\nlocalhost\\SQLEXPRESS\n127.0.0.1:1450\n"), List.of("127.0.0.1:1450", "localhost\\SQLEXPRESS")); }
    private static void driverInstall() throws Exception {
        Path folder = Files.createTempDirectory("techstore-jdbc-test-");
        Path target = folder.resolve("driver.jar"); Files.writeString(target, "original");
        try { JdbcDriverLoader.install(new ByteArrayInputStream("not a jar".getBytes()), target); throw new AssertionError("Accepted invalid download"); } catch (IOException expected) { }
        equal(Files.readString(target), "original");
        try (var files = Files.list(folder)) { equal(files.count(), 1L); }
        var bytes = new ByteArrayOutputStream();
        try (var jar = new JarOutputStream(bytes)) { jar.putNextEntry(new JarEntry("com/microsoft/sqlserver/jdbc/SQLServerDriver.class")); jar.write(new byte[] {0, 1, 2}); jar.closeEntry(); }
        JdbcDriverLoader.install(new ByteArrayInputStream(bytes.toByteArray()), target);
        try (var jar = new JarFile(target.toFile())) { if (jar.getEntry("com/microsoft/sqlserver/jdbc/SQLServerDriver.class") == null) throw new AssertionError("Driver entry missing"); }
    }
    private static void remember() throws Exception {
        String previous = System.getProperty("user.home");
        Path home = Files.createTempDirectory("techstore-settings-test-");
        try {
            System.setProperty("user.home", home.toString());
            var config = SETTINGS.config("DO_NOT_SAVE_THIS_PASSWORD", home.resolve("demo.tsdb"));
            if (!config.remember()) throw new AssertionError("Could not save connection");
            String saved = Files.readString(home.resolve(".techstore/connection.properties"));
            if (saved.contains("DO_NOT_SAVE_THIS_PASSWORD") || saved.contains("db.password")) throw new AssertionError("Password persisted");
            equal(AppConfig.load().user(), "test_login");
        } finally { System.setProperty("user.home", previous); }
    }

    private static final class Fake {
        boolean exists, loginError, noAccess, missingColumn, lateFailure;
        int creates, commits, rollbacks, closed, executions, lockResult;
        String failAt = "";
        final Set<String> tables = new HashSet<>();
        Set<String> before;
        Fake(boolean exists) { this.exists = exists; }
        Connection open(String url) throws SQLException {
            if (loginError) throw new SQLException("login failed", "28000", 18456);
            boolean master = url.contains("databaseName=master;");
            if (!master && (!exists || noAccess)) throw new SQLException("Cannot open DB", "42000", 4060);
            return proxy(Connection.class, (object, method, args) -> switch (method.getName()) {
                case "prepareStatement" -> prepared((String) args[0]);
                case "createStatement" -> statement();
                case "setAutoCommit" -> { if (Boolean.FALSE.equals(args[0])) before = new HashSet<>(tables); yield null; }
                case "commit" -> { commits++; yield null; }
                case "rollback" -> { rollbacks++; tables.clear(); tables.addAll(before); yield null; }
                case "close" -> { closed++; yield null; }
                default -> primitive(method.getReturnType());
            });
        }
        PreparedStatement prepared(String sql) {
            var params = new HashMap<Integer, Object>();
            return proxy(PreparedStatement.class, (o, m, a) -> {
                if (m.getName().equals("setString")) { params.put((Integer) a[0], a[1]); return null; }
                if (!m.getName().equals("executeQuery")) return primitive(m.getReturnType());
                if (sql.contains("FROM sys.databases")) return rows(exists ? List.of(1) : List.of());
                if (sql.contains("sp_getapplock")) return rows(List.of(lockResult));
                if (sql.contains("FROM sys.tables")) return rows(new ArrayList<>(tables));
                if (sql.contains("FROM sys.objects")) return rows(List.of(tables.size()));
                if (sql.contains("INFORMATION_SCHEMA.COLUMNS")) {
                    var values = new ArrayList<>(COLUMNS.getOrDefault(params.get(1), List.of()));
                    if (missingColumn && !values.isEmpty()) values.remove(0);
                    return rows(values);
                }
                throw new AssertionError("Unexpected query: " + sql);
            });
        }
        Statement statement() {
            boolean[] pending = {false};
            return proxy(Statement.class, (o, m, a) -> {
                if (m.getName().equals("getUpdateCount")) return pending[0] ? 1 : -1;
                if (m.getName().equals("getMoreResults")) {
                    if (pending[0]) throw new SQLException("Failure following first update count", "42000", 50001);
                    return false;
                }
                if (m.getName().equals("execute") || m.getName().equals("executeUpdate")) {
                    String sql = (String) a[0];
                    pending[0] = lateFailure && sql.contains("INSERT dbo.HoaDon");
                    if (sql.startsWith("CREATE DATABASE")) { exists = true; creates++; }
                    else {
                        executions++;
                        if (!failAt.isEmpty() && sql.contains(failAt)) throw new SQLException("Injected script failure", "42000", 50001);
                        var match = java.util.regex.Pattern.compile("CREATE TABLE dbo\\.(\\w+)").matcher(sql);
                        while (match.find()) tables.add(match.group(1));
                    }
                    return m.getName().equals("execute") ? false : 1;
                }
                return primitive(m.getReturnType());
            });
        }
    }
    private static ResultSet rows(List<?> values) {
        int[] index = {-1};
        return proxy(ResultSet.class, (o, m, a) -> switch (m.getName()) {
            case "next" -> ++index[0] < values.size();
            case "getString" -> String.valueOf(values.get(index[0]));
            case "getInt" -> ((Number) values.get(index[0])).intValue();
            default -> primitive(m.getReturnType());
        });
    }
    @SuppressWarnings("unchecked") private static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return (T) Proxy.newProxyInstance(SetupTest.class.getClassLoader(), new Class<?>[] {type}, handler);
    }
    private static Object primitive(Class<?> type) {
        if (type == boolean.class) return false;
        if (type == int.class) return 0;
        if (type == long.class) return 0L;
        return null;
    }
}
