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
        Path remembered = rememberedFile();
        if (Files.isRegularFile(remembered)) try (var reader=Files.newBufferedReader(remembered)) {
            var saved = new Properties();
            saved.load(reader);
            for (String key : new String[] {"db.url", "db.user"}) {
                if (saved.containsKey(key)) p.setProperty(key,saved.getProperty(key));
            }
        } catch (IOException | IllegalArgumentException ignored) { }
        return new AppConfig(value(p,"TECHSTORE_DB_URL","db.url","jdbc:sqlserver://localhost:1433;databaseName=TechStoreDB;encrypt=true;trustServerCertificate=true;loginTimeout=8"), value(p,"TECHSTORE_DB_USER","db.user",""),value(p,"TECHSTORE_DB_PASSWORD","db.password",""), Path.of(value(p,"TECHSTORE_DATA_DIR","demo.directory",Path.of(System.getProperty("user.home"),".techstore").toString())).resolve("demo.tsdb"));
    }

    private static String value(Properties p,String env,String key,String fallback) {
        String value=System.getenv(env);
        return value==null?p.getProperty(key,fallback):value;
    }

    /** Stores only the last successful endpoint and login name; never the password. */
    public boolean remember() {
        Path file=rememberedFile();
        Path temp=null;
        try {
            Files.createDirectories(file.getParent());
            temp=Files.createTempFile(file.getParent(),"connection-",".tmp");
            var properties=new Properties();
            SqlSettings settings=SqlSettings.from(this);
            properties.setProperty("db.url",settings.url(settings.database()));
            properties.setProperty("db.user",user);
            try (var writer=Files.newBufferedWriter(temp)) { properties.store(writer,"TechStore connection; no password stored"); }
            try { Files.move(temp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException ex) { Files.move(temp,file,StandardCopyOption.REPLACE_EXISTING); }
            return true;
        } catch (IOException | RuntimeException ex) {
            return false;
        } finally { if (temp!=null) try { Files.deleteIfExists(temp); } catch (IOException ignored) { } }
    }

    private static Path rememberedFile() {
        return Path.of(System.getProperty("user.home"),".techstore","connection.properties");
    }
}
