package vn.techstore.data;

import vn.techstore.service.StoreException;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.file.*;
import java.sql.*;
import java.time.Duration;
import java.util.*;
import java.util.function.Consumer;
import java.util.jar.JarFile;
import java.util.logging.Logger;

/** Resolves the official driver once, and loads it even when it was downloaded after app startup. */
public final class JdbcDriverLoader {
    public static final String VERSION = "13.2.1.jre11";
    public static final String FILE = "mssql-jdbc-" + VERSION + ".jar";
    private static final String CLASS = "com.microsoft.sqlserver.jdbc.SQLServerDriver";
    private static final long MAX_BYTES = 20L * 1024 * 1024;
    private static final List<URLClassLoader> LOADERS = new ArrayList<>();
    private JdbcDriverLoader() { }

    public static synchronized void ensure(Consumer<String> progress) {
        try { Class.forName(CLASS); return; }
        catch (ClassNotFoundException ignored) { }
        try {
            DriverManager.getDriver("jdbc:sqlserver://localhost");
            return;
        } catch (SQLException ignored) { }
        Path cache = Path.of(System.getProperty("user.home"), ".techstore", "lib");
        for (Path directory : List.of(Path.of("lib"), Path.of("target", "lib"), cache)) {
            if (!Files.isDirectory(directory)) continue;
            try (var paths = Files.list(directory)) {
                for (Path jar : paths.filter(p -> p.getFileName().toString().matches("mssql-jdbc-.*\\.jar")).sorted().toList()) {
                    if (load(jar)) return;
                }
            } catch (IOException ignored) { }
        }
        progress.accept("Đang tải thư viện SQL Server lần đầu (cần Internet)...");
        try {
            Files.createDirectories(cache);
            Path target = cache.resolve(FILE);
            download(target);
            if (!load(target)) throw new IOException("Driver class could not be loaded");
        } catch (IOException | InterruptedException | RuntimeException ex) {
            if (ex instanceof InterruptedException) Thread.currentThread().interrupt();
            throw new StoreException("Chưa tải được JDBC Driver. Kiểm tra Internet rồi bấm lại. Bạn cũng có thể đặt "
                    + FILE + " vào thư mục lib của TechStore rồi kết nối lại.", ex);
        }
    }

    private static boolean load(Path jar) {
        URLClassLoader loader = null;
        try {
            validate(jar);
            loader = new URLClassLoader(new URL[] {jar.toUri().toURL()}, JdbcDriverLoader.class.getClassLoader());
            var driver = (Driver) Class.forName(CLASS, true, loader).getConstructor().newInstance();
            DriverManager.registerDriver(new Bridge(driver));
            LOADERS.add(loader);
            return true;
        } catch (ReflectiveOperationException | IOException | SQLException | LinkageError ex) {
            if (loader != null) try { loader.close(); } catch (IOException ignored) { }
            return false;
        }
    }

    private static void download(Path target) throws IOException, InterruptedException {
        URI uri = URI.create("https://repo.maven.apache.org/maven2/com/microsoft/sqlserver/mssql-jdbc/" + VERSION + "/" + FILE);
        var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NORMAL).build();
        var request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(30)).GET().build();
        // ofByteArray waits for the complete body, so the request timeout also bounds a stalled download.
        var response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() != 200) throw new IOException("Driver download HTTP " + response.statusCode());
        if (response.body().length > MAX_BYTES) throw new IOException("Driver file exceeds size limit");
        try (var input = new ByteArrayInputStream(response.body())) { install(input, target); }
    }

    static void install(InputStream input, Path target) throws IOException {
        Path temp = Files.createTempFile(target.getParent(), "jdbc-", ".download");
        try {
            try (var output = Files.newOutputStream(temp)) {
                byte[] buffer = new byte[16384];
                long total = 0;
                for (int n; (n = input.read(buffer)) >= 0;) {
                    total += n;
                    if (total > MAX_BYTES) throw new IOException("Driver file exceeds size limit");
                    output.write(buffer, 0, n);
                }
            }
            validate(temp);
            try { Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException ex) { Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temp); }
    }

    private static void validate(Path file) throws IOException {
        if (Files.size(file) > MAX_BYTES) throw new IOException("Invalid JDBC file size");
        try (var jar = new JarFile(file.toFile())) {
            if (jar.getJarEntry("com/microsoft/sqlserver/jdbc/SQLServerDriver.class") == null)
                throw new IOException("Not a Microsoft SQL Server JDBC driver JAR");
        }
    }

    private record Bridge(Driver delegate) implements Driver {
        @Override public Connection connect(String url, Properties properties) throws SQLException { return delegate.connect(url, properties); }
        @Override public boolean acceptsURL(String url) throws SQLException { return delegate.acceptsURL(url); }
        @Override public DriverPropertyInfo[] getPropertyInfo(String url, Properties properties) throws SQLException { return delegate.getPropertyInfo(url, properties); }
        @Override public int getMajorVersion() { return delegate.getMajorVersion(); }
        @Override public int getMinorVersion() { return delegate.getMinorVersion(); }
        @Override public boolean jdbcCompliant() { return delegate.jdbcCompliant(); }
        @Override public Logger getParentLogger() throws SQLFeatureNotSupportedException { return delegate.getParentLogger(); }
    }
}
