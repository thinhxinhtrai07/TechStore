package vn.techstore.data;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Read-only discovery: does not change services, ports, authentication or the Windows registry. */
public final class SqlServerDiscovery {
    private SqlServerDiscovery() { }

    private static final String SCRIPT = """
        $ErrorActionPreference='SilentlyContinue'
        $roots=@('HKLM:\\SOFTWARE\\Microsoft\\Microsoft SQL Server','HKLM:\\SOFTWARE\\WOW6432Node\\Microsoft\\Microsoft SQL Server')
        foreach($root in $roots){
            $instances=Get-ItemProperty -LiteralPath ($root+'\\Instance Names\\SQL')
            foreach($p in $instances.PSObject.Properties){
                if($p.Name -like 'PS*' -or $p.Value -notlike 'MSSQL*'){continue}
                $tcp=Get-ItemProperty -LiteralPath ($root+'\\'+$p.Value+'\\MSSQLServer\\SuperSocketNetLib\\Tcp')
                $ip=Get-ItemProperty -LiteralPath ($root+'\\'+$p.Value+'\\MSSQLServer\\SuperSocketNetLib\\Tcp\\IPAll')
                if($tcp.ListenOnAllIPs -eq 0){
                    $ip=Get-ChildItem -LiteralPath ($root+'\\'+$p.Value+'\\MSSQLServer\\SuperSocketNetLib\\Tcp') | ForEach-Object {Get-ItemProperty -LiteralPath $_.PSPath} | Where-Object {$_.Enabled -eq 1 -and $_.IpAddress -eq '127.0.0.1'} | Select-Object -First 1
                }
                $port=[string]$ip.TcpPort
                if(-not $port){$port=[string]$ip.TcpDynamicPorts}
                if($tcp.Enabled -eq 1 -and $port -match '^\\d+$' -and [int]$port -gt 0){
                    Write-Output ($p.Name+'=127.0.0.1:'+ $port)
                }elseif($p.Name -eq 'MSSQLSERVER'){
                    Write-Output ($p.Name+'=localhost:1433')
                }else{
                    Write-Output ($p.Name+'=localhost\\'+$p.Name)
                }
            }
        }
        """;

    public static List<String> find() {
        return List.copyOf(new LinkedHashSet<>(details().values()));
    }

    public static Map<String,String> details() {
        if (!System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win")) return Map.of();
        Process process = null;
        try {
            process = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-Command", SCRIPT)
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            if (!process.waitFor(8, TimeUnit.SECONDS)) { process.destroyForcibly(); return Map.of(); }
            String text = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            var result = new LinkedHashMap<String,String>();
            for (String line : text.split("\\R")) {
                String[] parts = line.strip().split("=", 2);
                if (parts.length == 2 && parts[0].matches("[A-Za-z0-9_-]+") && !parse(parts[1]).isEmpty()) result.put(parts[0], parts[1]);
            }
            return result;
        } catch (IOException ex) {
            return Map.of();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return Map.of();
        } finally { if (process != null && process.isAlive()) process.destroyForcibly(); }
    }

    static List<String> parse(String text) {
        var result = new LinkedHashSet<String>();
        for (String line : text.split("\\R")) {
            String address = line.strip();
            if (address.matches("(?:127\\.0\\.0\\.1:\\d{1,5}|localhost:\\d{1,5}|localhost\\\\[A-Za-z0-9_-]+)")) result.add(address);
        }
        return List.copyOf(result);
    }
}
