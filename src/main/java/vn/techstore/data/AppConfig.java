package vn.techstore.data;

import vn.techstore.service.StoreException;
import java.io.*;
import java.nio.file.*;
import java.util.Properties;

public record AppConfig(String url, String user, String password, Path demoFile) {

    public static AppConfig load() {
        var p=new Properties();
        Path file=Path.of("config","application.properties");
        if(Files.exists(file))try(var reader=Files.newBufferedReader(file)) {
            p.load(reader);
        } catch(IOException ex) {
            throw new StoreException("Không đọc được config/application.properties.",ex);
        }
        return new AppConfig(value(p,"TECHSTORE_DB_URL","db.url","jdbc:sqlserver://localhost:1433;databaseName=TechStoreDB;encrypt=true;trustServerCertificate=false;loginTimeout=8"), value(p,"TECHSTORE_DB_USER","db.user","techstore_app"),value(p,"TECHSTORE_DB_PASSWORD","db.password",""), Path.of(value(p,"TECHSTORE_DATA_DIR","demo.directory",Path.of(System.getProperty("user.home"),".techstore").toString())).resolve("demo.tsdb"));
    }

    private static String value(Properties p,String env,String key,String fallback) {
        String value=System.getenv(env);
        return value==null?p.getProperty(key,fallback):value;
    }
}
