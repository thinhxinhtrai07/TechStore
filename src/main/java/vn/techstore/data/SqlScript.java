package vn.techstore.data;

import vn.techstore.service.StoreException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;

/** GO is a client batch delimiter, not a SQL statement that JDBC can execute. */
public final class SqlScript {
    private SqlScript() { }

    public static String bundled() {
        try (var in = SqlScript.class.getResourceAsStream("/database/TechStoreDB.sql")) {
            if (in != null) return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\uFEFF", "");
            return Files.readString(Path.of("database", "TechStoreDB.sql"), StandardCharsets.UTF_8).replace("\uFEFF", "");
        } catch (IOException ex) {
            throw new StoreException("Thiếu database/TechStoreDB.sql. Hãy giải nén đầy đủ thư mục TechStore.", ex);
        }
    }

    public static List<String> bootstrapBatches(String script) {
        List<String> all = batches(script);
        var result = new ArrayList<String>();
        boolean schema = false;
        for (String batch : all) {
            if (batch.contains("CREATE TABLE dbo.LoaiSanPham")) schema = true;
            if (!schema) continue;
            if (batch.contains("-- 1. Danh sach san pham va loai.")) break;
            result.add(batch);
        }
        if (result.isEmpty()) throw new StoreException("Script SQL không có phần tạo bảng TechStore hợp lệ.");
        return List.copyOf(result);
    }

    public static List<String> batches(String script) {
        var result = new ArrayList<String>();
        var current = new StringBuilder();
        boolean string = false, quoted = false, bracket = false;
        int comment = 0;
        Pattern go = Pattern.compile("(?i)^\\s*GO\\s*(?:--.*)?$");
        for (String line : script.replace("\uFEFF", "").split("\\R", -1)) {
            if (!string && !quoted && !bracket && comment == 0 && go.matcher(line).matches()) {
                add(result, current);
                continue;
            }
            if (!string && !quoted && !bracket && comment == 0 && line.stripLeading().startsWith(":")) {
                if (line.strip().equalsIgnoreCase(":ON ERROR EXIT")) continue;
                throw new StoreException("Script chứa lệnh SQLCMD không được hỗ trợ: " + line.strip());
            }
            current.append(line).append('\n');
            for (int i = 0; i < line.length(); i++) {
                char c = line.charAt(i), next = i + 1 < line.length() ? line.charAt(i + 1) : '\0';
                if (comment > 0) {
                    if (c == '/' && next == '*') { comment++; i++; }
                    else if (c == '*' && next == '/') { comment--; i++; }
                } else if (string) {
                    if (c == '\'' && next == '\'') i++;
                    else if (c == '\'') string = false;
                } else if (quoted) {
                    if (c == '"' && next == '"') i++;
                    else if (c == '"') quoted = false;
                } else if (bracket) {
                    if (c == ']' && next == ']') i++;
                    else if (c == ']') bracket = false;
                } else if (c == '-' && next == '-') break;
                else if (c == '/' && next == '*') { comment++; i++; }
                else if (c == '\'') string = true;
                else if (c == '"') quoted = true;
                else if (c == '[') bracket = true;
            }
        }
        if (string || quoted || bracket || comment > 0) throw new StoreException("Script SQL có chuỗi hoặc chú thích chưa đóng.");
        add(result, current);
        return List.copyOf(result);
    }

    private static void add(List<String> result, StringBuilder current) {
        if (!current.toString().isBlank()) result.add(current.toString().strip());
        current.setLength(0);
    }
}
