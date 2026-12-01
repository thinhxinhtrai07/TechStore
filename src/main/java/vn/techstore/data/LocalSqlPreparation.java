package vn.techstore.data;

import vn.techstore.service.StoreException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/** Explicit user-initiated preparation; never changes credentials or enables network-wide SQL access. */
public final class LocalSqlPreparation {
    private LocalSqlPreparation() { }

    public static String prepare(String selectedServer) {
        if (!System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win"))
            throw new StoreException("Chức năng chuẩn bị SQL cục bộ này dành cho Windows.");
        if (!SqlSettings.isLocal(selectedServer)) throw new StoreException("Chỉ chuẩn bị SQL Server trên chính máy này.");
        String instance;
        if (selectedServer.contains("\\")) instance=selectedServer.substring(selectedServer.indexOf('\\')+1);
        else instance=SqlServerDiscovery.details().entrySet().stream()
                .filter(e -> e.getValue().equalsIgnoreCase(selectedServer)).map(java.util.Map.Entry::getKey)
                .findFirst().orElse("MSSQLSERVER");
        if (!instance.matches("[A-Za-z0-9_-]+")) throw new StoreException("Tên instance SQL Server không hợp lệ.");
        Path script=Path.of("scripts","prepare-local-sql.ps1").toAbsolutePath();
        if (!Files.isRegularFile(script)) throw new StoreException("Thiếu scripts/prepare-local-sql.ps1. Hãy giải nén đầy đủ bản cập nhật.");
        String quotedPath=script.toString().replace("'","''");
        String command="$ErrorActionPreference='Stop';try{$p=Start-Process -FilePath 'powershell.exe' -Verb RunAs -Wait -PassThru "
                + "-ArgumentList @('-NoProfile','-ExecutionPolicy','Bypass','-File','\""+quotedPath+"\"','-InstanceName','"+instance+"');exit $p.ExitCode}catch{exit 1223}";
        Process process=null;
        try {
            process=new ProcessBuilder("powershell.exe","-NoProfile","-NonInteractive","-Command",command)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start();
            if (!process.waitFor(120,TimeUnit.SECONDS)) {
                throw new StoreException("Windows vẫn đang chuẩn bị dịch vụ SQL. Hoàn tất hộp thoại Windows rồi bấm Tìm SQL trên máy để kiểm tra lại; không chạy thêm lần nữa khi tác vụ còn mở.");
            }
            if (process.exitValue()!=0) throw new StoreException("Chưa hoàn tất chuẩn bị SQL Server. Nếu Windows hỏi quyền Administrator, cần chấp thuận để bật TCP cục bộ. Tài khoản và dữ liệu SQL không bị thay đổi.");
            String result=SqlServerDiscovery.details().get(instance);
            if (result==null) throw new StoreException("Dịch vụ đã được xử lý. Bấm Tìm SQL trên máy để chọn lại địa chỉ kết nối.");
            return result;
        } catch (IOException ex) {
            throw new StoreException("Không mở được công cụ chuẩn bị SQL Server của Windows.",ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();throw new StoreException("Đã dừng chờ chuẩn bị SQL Server.",ex);
        } finally { if (process!=null&&process.isAlive()) process.destroyForcibly(); }
    }
}
