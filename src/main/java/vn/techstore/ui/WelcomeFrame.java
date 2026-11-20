package vn.techstore.ui;

import vn.techstore.data.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.function.Supplier;

public final class WelcomeFrame extends JFrame {

    public WelcomeFrame(AppConfig config) {
        super("TechStore — Mở cửa hàng");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(900,545);
        setLocationRelativeTo(null);
        setResizable(false);
        var root=new JPanel(new BorderLayout());
        var intro=Theme.vertical();
        intro.setOpaque(true);
        intro.setBackground(Theme.NAV);
        intro.setBorder(new EmptyBorder(54,30,30,30));
        intro.setPreferredSize(new Dimension(265,100));
        var name=Theme.label("TechStore",29,true);
        name.setForeground(Color.WHITE);
        intro.add(name);
        intro.add(Box.createVerticalStrut(16));
        var description=Theme.label("<html>Quản lý cửa hàng<br>phụ kiện máy tính.</html>",16,false);
        description.setForeground(new Color(187,209,217));
        intro.add(description);
        intro.add(Box.createVerticalStrut(32));
        for(var line:new String[] {
            "Sản phẩm và tồn kho","Khách hàng","Bán hàng và hóa đơn","Báo cáo doanh thu"
        }) {
            var l=Theme.label(line,13,false);
            l.setForeground(new Color(187,209,217));
            intro.add(l);
            intro.add(Box.createVerticalStrut(14));
        }
        root.add(intro,BorderLayout.WEST);
        var content=new JPanel(new BorderLayout(0,15));
        content.setBorder(new EmptyBorder(29,28,25,28));
        var top=Theme.vertical();
        top.add(Theme.label("Mở cửa hàng",24,true));
        top.add(Box.createVerticalStrut(7));
        top.add(Theme.muted("Kết nối dữ liệu để bắt đầu phiên làm việc."));
        content.add(top,BorderLayout.NORTH);
        var fields=Theme.vertical();
        var url=Theme.field(config.url(),28);
        var user=Theme.field(config.user(),28);
        var password=new JPasswordField(config.password());
        password.setPreferredSize(new Dimension(280,37));
        password.setMaximumSize(new Dimension(600,37));
        password.setBorder(url.getBorder());
        fields.add(Theme.muted("JDBC URL của SQL Server"));
        fields.add(Box.createVerticalStrut(6));
        fields.add(url);
        fields.add(Box.createVerticalStrut(12));
        fields.add(Theme.muted("Tên đăng nhập"));
        fields.add(Box.createVerticalStrut(6));
        fields.add(user);
        fields.add(Box.createVerticalStrut(12));
        fields.add(Theme.muted("Mật khẩu"));
        fields.add(Box.createVerticalStrut(6));
        fields.add(password);
        content.add(fields);
        var bottom=Theme.vertical();
        bottom.add(Theme.button("Kết nối SQL Server",true,()-> {
            char[] chars=password.getPassword();
            String secret=new String(chars);
            java.util.Arrays.fill(chars,'\0');
            connect(()->new JdbcStore(new AppConfig(url.getText().strip(),user.getText().strip(),secret,config.demoFile())));
        }));
        bottom.add(Box.createVerticalStrut(12));
        bottom.add(Theme.button("Mở dữ liệu mẫu trên máy",false,()->connect(()->new DemoStore(config.demoFile()))));
        bottom.add(Box.createVerticalStrut(10));
        bottom.add(Theme.muted("Mật khẩu chỉ dùng trong phiên, không tự lưu ra tệp."));
        content.add(bottom,BorderLayout.SOUTH);
        root.add(content);
        setContentPane(root);
    }

    private void connect(Supplier<Store> factory) {
        UiTask.run(this,"Đang mở cửa hàng",()-> {
            Store store=factory.get();
            try {
                return new Opened(store,store.load());
            } catch(RuntimeException ex) {
                store.close();
                throw ex;
            }
        },opened-> {
            dispose();
            new AppFrame(opened.store(),opened.snapshot()).setVisible(true);
        });
    }

    private record Opened(Store store,vn.techstore.model.Models.Snapshot snapshot) {
    }
}
