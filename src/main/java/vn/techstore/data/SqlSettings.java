package vn.techstore.data;

import vn.techstore.service.Validation;
import java.nio.file.Path;
import java.util.Locale;

/** Connection details shown as ordinary fields, instead of making users edit JDBC URLs. */
public record SqlSettings(String server, String database, String user, boolean trustLocalCertificate) {
    public SqlSettings {
        server = server == null ? "" : server.strip();
        database = database == null ? "" : database.strip();
        user = user == null ? "" : user.strip();
    }

    public void validate() {
        Validation.require(server.matches("[A-Za-z0-9_.\\\\:-]{1,200}"),
                "Tên máy chủ không hợp lệ. Ví dụ: localhost:1433 hoặc TENMAY\\SQLEXPRESS.");
        Validation.require(database.matches("[A-Za-z][A-Za-z0-9_]{0,127}"), "Tên cơ sở dữ liệu không hợp lệ.");
        Validation.require(!user.isBlank(), "Nhập tài khoản SQL Server bạn đã tạo, ví dụ sa.");
        Validation.require(!trustLocalCertificate || isLocal(server),
                "Chỉ dùng chứng chỉ tự ký cho SQL Server trên máy này. Máy chủ từ xa cần chứng chỉ tin cậy.");
    }

    public AppConfig config(String password, Path demoFile) {
        validate();
        return new AppConfig(url(database), user, password, demoFile);
    }

    public String url(String databaseName) {
        String host = server;
        String instance = "";
        int split = host.indexOf('\\');
        if (split >= 0) {
            instance = host.substring(split + 1);
            host = host.substring(0, split);
            Validation.require(!instance.isBlank(), "Tên instance SQL Server đang để trống.");
        }
        return "jdbc:sqlserver://" + host + (instance.isEmpty() ? "" : ";instanceName=" + instance)
                + ";databaseName=" + databaseName + ";encrypt=true;trustServerCertificate="
                + trustLocalCertificate + ";loginTimeout=8;socketTimeout=30000";
    }

    public static SqlSettings from(AppConfig config) {
        String url = config.url();
        String server = "localhost:1433", database = "TechStoreDB", instance = "";
        boolean trust = false;
        if (url.startsWith("jdbc:sqlserver://")) {
            String[] parts = url.substring("jdbc:sqlserver://".length()).split(";");
            if (!parts[0].isBlank()) server = parts[0];
            for (int i = 1; i < parts.length; i++) {
                String[] pair = parts[i].split("=", 2);
                if (pair.length != 2) continue;
                switch (pair[0].toLowerCase(Locale.ROOT)) {
                    case "databasename" -> database = pair[1];
                    case "instancename" -> instance = pair[1];
                    case "trustservercertificate" -> trust = Boolean.parseBoolean(pair[1]);
                    default -> { }
                }
            }
        }
        if (!instance.isEmpty() && server.indexOf('\\') < 0) server += "\\" + instance;
        String user = config.user().equals("techstore_app") ? "" : config.user();
        return new SqlSettings(server, database, user, trust && isLocal(server));
    }

    public static boolean isLocal(String server) {
        String host = server.strip().split("[\\\\:]", 2)[0];
        return host.equals(".") || host.equalsIgnoreCase("localhost") || host.equals("127.0.0.1")
                || host.equalsIgnoreCase(System.getenv("COMPUTERNAME"));
    }
}
