package vn.techstore;

import vn.techstore.data.*;
import vn.techstore.ui.*;
import javax.swing.*;
import java.util.Arrays;

public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        if(java.awt.GraphicsEnvironment.isHeadless()) {
            System.err.println("TechStore requires a desktop display. Run it on Windows, macOS or a Linux desktop.");
            System.exit(2);
            return;
        }
        Thread.setDefaultUncaughtExceptionHandler((thread,error)-> {
            System.err.println("TechStore: "+error.getClass().getSimpleName());
            SwingUtilities.invokeLater(()->Theme.error(null,new IllegalStateException("Có lỗi ngoài dự kiến. Hãy đóng và mở lại phần mềm; các giao dịch chưa lưu sẽ không được xác nhận.")));
        });
        SwingUtilities.invokeLater(()-> {
            Theme.install();
            AppConfig config;
            try {
                config=AppConfig.load();
            } catch(RuntimeException ex) {
                Theme.error(null,ex);
                return;
            }
            boolean demo=Arrays.asList(args).contains("--demo"),sql=Arrays.asList(args).contains("--sqlserver");
            if(!demo&&!sql) {
                new WelcomeFrame(config).setVisible(true);
                return;
            }
            UiTask.runProgress(null,"Đang mở TechStore",progress -> {
                if (!demo) SqlSetup.prepare(config, progress);
                Store store=demo?new DemoStore(config.demoFile()):new JdbcStore(config);
                try {
                    return new Opened(store,store.load());
                } catch(RuntimeException ex) {
                    store.close();
                    throw ex;
                }
            },opened->new AppFrame(opened.store(),opened.snapshot()).setVisible(true));
        });
    }

    private record Opened(Store store,vn.techstore.model.Models.Snapshot snapshot) {
    }
}
